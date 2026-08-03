package com.mave.assistant.voice;

import com.mave.assistant.assistant.AssistantService;
import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.dto.AssistantRequest;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.exception.AiRequestException;
import com.mave.assistant.exception.AudioFileTooLargeException;
import com.mave.assistant.exception.InvalidAiResponseException;
import com.mave.assistant.exception.InvalidAudioFileException;
import com.mave.assistant.exception.InvalidProviderException;
import com.mave.assistant.exception.InvalidSpeechRequestException;
import com.mave.assistant.exception.ProviderUnavailableException;
import com.mave.assistant.exception.TextToSpeechFailedException;
import com.mave.assistant.exception.TextToSpeechServiceUnavailableException;
import com.mave.assistant.exception.TextToSpeechTimeoutException;
import com.mave.assistant.exception.TranscriptionFailedException;
import com.mave.assistant.exception.TranscriptionServiceUnavailableException;
import com.mave.assistant.exception.TranscriptionTimeoutException;
import com.mave.assistant.exception.UnsupportedVoiceException;
import com.mave.assistant.exception.VoiceAiStageException;
import com.mave.assistant.exception.VoicePipelineException;
import com.mave.assistant.exception.VoiceSynthesisStageException;
import com.mave.assistant.exception.VoiceTranscriptionStageException;
import com.mave.assistant.speech.SpeechSynthesisRequest;
import com.mave.assistant.speech.SpeechSynthesisResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionResult;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DefaultVoiceAssistantService implements VoiceAssistantService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultVoiceAssistantService.class);

	private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[([^\\]]+)]\\(([^)]+)\\)");

	private final SpeechToTextService speechToTextService;

	private final AssistantService assistantService;

	private final TextToSpeechService textToSpeechService;

	private final GeneratedAudioStore generatedAudioStore;

	private final VoicePipelineProperties properties;

	public DefaultVoiceAssistantService(SpeechToTextService speechToTextService, AssistantService assistantService,
			TextToSpeechService textToSpeechService, GeneratedAudioStore generatedAudioStore,
			VoicePipelineProperties properties) {
		this.speechToTextService = speechToTextService;
		this.assistantService = assistantService;
		this.textToSpeechService = textToSpeechService;
		this.generatedAudioStore = generatedAudioStore;
		this.properties = properties;
	}

	@Override
	public VoiceAssistantResult process(VoiceAssistantCommand command) {
		if (!this.properties.isEnabled()) {
			throw new VoicePipelineException(VoicePipelineStage.VALIDATION, HttpStatus.SERVICE_UNAVAILABLE,
					"Voice pipeline unavailable", "The combined voice assistant pipeline is disabled.");
		}
		validateConversationId(command.conversationId());

		long totalStarted = System.nanoTime();
		long transcriptionStarted = System.nanoTime();
		TranscriptionResult transcription = transcribe(command);
		long transcriptionMs = elapsedMs(transcriptionStarted);

		String transcript = transcription.transcript() == null ? "" : transcription.transcript().trim();
		if (this.properties.isRejectBlankTranscript() && !StringUtils.hasText(transcript)) {
			throw new VoiceTranscriptionStageException(HttpStatus.UNPROCESSABLE_ENTITY, "No recognizable speech",
					"No speech could be recognized in the uploaded audio.");
		}

		long aiStarted = System.nanoTime();
		AssistantResponse assistantResponse = chat(transcript, command.conversationId());
		long aiMs = elapsedMs(aiStarted);

		String response = assistantResponse.response() == null ? "" : assistantResponse.response().trim();
		if (this.properties.isRejectBlankAiResponse() && !StringUtils.hasText(response)) {
			throw new VoiceAiStageException(HttpStatus.BAD_GATEWAY, "AI response invalid",
					"Mave could not generate a usable AI response.");
		}

		long synthesisStarted = System.nanoTime();
		SpeechSynthesisResult synthesis = synthesize(response, command.voice(), command.speed());
		long synthesisMs = elapsedMs(synthesisStarted);

		GeneratedAudio generatedAudio = storeAudio(synthesis);
		long totalMs = elapsedMs(totalStarted);
		logger.info(
				"Voice request completed conversationId={} provider={} requestedLanguage={} detectedLanguage={} transcriptionMs={} aiMs={} synthesisMs={} audioBytes={}",
				assistantResponse.conversationId(), assistantResponse.provider(), transcription.requestedLanguage(),
				transcription.detectedLanguage(), transcriptionMs, aiMs, synthesisMs, generatedAudio.audio().length);

		return new VoiceAssistantResult(transcript, transcription.detectedLanguage(), transcription.requestedLanguage(),
				response, assistantResponse.provider(), assistantResponse.model(), assistantResponse.conversationId(),
				generatedAudio, transcriptionMs, aiMs, synthesisMs, totalMs, assistantResponse.pendingAction());
	}

	public static String normalizeSpeechText(String text) {
		String normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim();
		normalized = MARKDOWN_LINK.matcher(normalized).replaceAll("$1");
		normalized = normalized.replace("`", "");
		normalized = normalized.replace("**", "");
		normalized = normalized.replace("__", "");
		normalized = normalized.replace("*", "");
		normalized = normalized.replace("_", "");
		return normalized.trim();
	}

	private TranscriptionResult transcribe(VoiceAssistantCommand command) {
		try {
			return this.speechToTextService.transcribe(command.audio(), command.language());
		}
		catch (AudioFileTooLargeException ex) {
			throw ex;
		}
		catch (InvalidAudioFileException ex) {
			throw ex;
		}
		catch (TranscriptionServiceUnavailableException ex) {
			throw new VoiceTranscriptionStageException(HttpStatus.SERVICE_UNAVAILABLE, "Voice transcription failed",
					"Voice transcription failed because the local transcription service is unavailable.", ex);
		}
		catch (TranscriptionTimeoutException ex) {
			throw new VoiceTranscriptionStageException(HttpStatus.GATEWAY_TIMEOUT, "Voice transcription timed out",
					"Voice transcription failed because the local transcription service timed out.", ex);
		}
		catch (TranscriptionFailedException ex) {
			throw new VoiceTranscriptionStageException(HttpStatus.BAD_GATEWAY, "Voice transcription failed",
					"Voice transcription failed because the local transcription service returned unusable data.", ex);
		}
	}

	private AssistantResponse chat(String transcript, String conversationId) {
		try {
			return this.assistantService.chat(new AssistantRequest(transcript, conversationId));
		}
		catch (InvalidProviderException ex) {
			throw new VoiceAiStageException(HttpStatus.BAD_REQUEST, "Invalid AI provider",
					"Mave could not generate an AI response because the selected AI provider is invalid.", ex);
		}
		catch (ProviderUnavailableException ex) {
			throw new VoiceAiStageException(HttpStatus.SERVICE_UNAVAILABLE, "AI provider unavailable",
					"Mave could not generate an AI response because the selected AI provider is unavailable.", ex);
		}
		catch (AiRequestException ex) {
			throw new VoiceAiStageException(HttpStatus.GATEWAY_TIMEOUT, "AI provider timed out",
					"Mave could not generate an AI response because the selected AI provider timed out.", ex);
		}
		catch (InvalidAiResponseException ex) {
			throw new VoiceAiStageException(HttpStatus.BAD_GATEWAY, "AI response invalid",
					"Mave could not generate a usable AI response.", ex);
		}
	}

	private SpeechSynthesisResult synthesize(String response, String voice, Double speed) {
		try {
			String speechText = normalizeSpeechText(response);
			return this.textToSpeechService.synthesize(new SpeechSynthesisRequest(speechText, voice, speed));
		}
		catch (InvalidSpeechRequestException | UnsupportedVoiceException ex) {
			throw ex;
		}
		catch (TextToSpeechServiceUnavailableException ex) {
			throw new VoiceSynthesisStageException(HttpStatus.SERVICE_UNAVAILABLE, "Speech synthesis unavailable",
					"Mave generated a text response, but speech synthesis is unavailable.", ex);
		}
		catch (TextToSpeechTimeoutException ex) {
			throw new VoiceSynthesisStageException(HttpStatus.GATEWAY_TIMEOUT, "Speech synthesis timed out",
					"Mave generated a text response, but speech synthesis timed out.", ex);
		}
		catch (TextToSpeechFailedException ex) {
			throw new VoiceSynthesisStageException(HttpStatus.BAD_GATEWAY, "Speech synthesis failed",
					"Mave generated a text response, but speech synthesis returned unusable audio.", ex);
		}
	}

	private GeneratedAudio storeAudio(SpeechSynthesisResult synthesis) {
		try {
			return this.generatedAudioStore.save(synthesis.audio(), synthesis.contentType(), synthesis.voice());
		}
		catch (VoicePipelineException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			throw new VoicePipelineException(VoicePipelineStage.AUDIO_STORAGE, HttpStatus.SERVICE_UNAVAILABLE,
					"Generated audio storage unavailable", "Temporary generated-audio storage is unavailable.", ex);
		}
	}

	private void validateConversationId(String conversationId) {
		if (!StringUtils.hasText(conversationId)) {
			return;
		}
		if (conversationId.length() > 128 || conversationId.chars().anyMatch(Character::isISOControl)) {
			throw new VoicePipelineException(VoicePipelineStage.VALIDATION, HttpStatus.BAD_REQUEST,
					"Invalid voice request", "Conversation ID is invalid.");
		}
	}

	private long elapsedMs(long startedAtNanos) {
		return (System.nanoTime() - startedAtNanos) / 1_000_000;
	}

}

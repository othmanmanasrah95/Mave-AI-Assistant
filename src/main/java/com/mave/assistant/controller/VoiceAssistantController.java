package com.mave.assistant.controller;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.dto.GeneratedAudioMetadataResponse;
import com.mave.assistant.dto.VoiceAssistantResponse;
import com.mave.assistant.dto.VoicePipelineHealthResponse;
import com.mave.assistant.dto.VoiceTimingsResponse;
import com.mave.assistant.provider.AiProvider;
import com.mave.assistant.provider.AiProviderRouter;
import com.mave.assistant.speech.SpeechHealthResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionHealthResult;
import com.mave.assistant.voice.GeneratedAudio;
import com.mave.assistant.voice.VoiceAssistantCommand;
import com.mave.assistant.voice.VoiceAssistantResult;
import com.mave.assistant.voice.VoiceAssistantService;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/assistant")
public class VoiceAssistantController {

	private final VoiceAssistantService voiceAssistantService;

	private final SpeechToTextService speechToTextService;

	private final TextToSpeechService textToSpeechService;

	private final AiProviderRouter providerRouter;

	private final AssistantProperties assistantProperties;

	private final VoicePipelineProperties voicePipelineProperties;

	public VoiceAssistantController(VoiceAssistantService voiceAssistantService, SpeechToTextService speechToTextService,
			TextToSpeechService textToSpeechService, AiProviderRouter providerRouter,
			AssistantProperties assistantProperties, VoicePipelineProperties voicePipelineProperties) {
		this.voiceAssistantService = voiceAssistantService;
		this.speechToTextService = speechToTextService;
		this.textToSpeechService = textToSpeechService;
		this.providerRouter = providerRouter;
		this.assistantProperties = assistantProperties;
		this.voicePipelineProperties = voicePipelineProperties;
	}

	@PostMapping(path = "/voice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<VoiceAssistantResponse> voice(@RequestParam("audio") MultipartFile audio,
			@RequestParam(value = "language", required = false) String language,
			@RequestParam(value = "conversationId", required = false) String conversationId,
			@RequestParam(value = "voice", required = false) String voice,
			@RequestParam(value = "speed", required = false) Double speed) {
		VoiceAssistantResult result = this.voiceAssistantService
			.process(new VoiceAssistantCommand(audio, language, conversationId, voice, speed));
		return ResponseEntity.ok(toResponse(result));
	}

	@GetMapping("/voice/health")
	public VoicePipelineHealthResponse health() {
		TranscriptionHealthResult transcription = safeTranscriptionHealth();
		SpeechHealthResult speech = safeSpeechHealth();
		String selectedProvider = this.providerRouter.selectedProviderName();
		boolean aiAvailable = this.providerRouter.providers()
			.stream()
			.filter(provider -> provider.getName().equals(selectedProvider))
			.findFirst()
			.map(AiProvider::isAvailable)
			.orElse(false);

		boolean ready = this.voicePipelineProperties.isEnabled() && transcription.serverReachable() && aiAvailable
				&& speech.serverReachable();
		String status = ready ? "UP" : (this.voicePipelineProperties.isEnabled() ? "DEGRADED" : "DOWN");
		return new VoicePipelineHealthResponse(status, this.assistantProperties.getName(),
				this.voicePipelineProperties.isEnabled(),
				new VoicePipelineHealthResponse.StageHealth(transcription.provider(), transcription.serverReachable()),
				new VoicePipelineHealthResponse.StageHealth(selectedProvider, aiAvailable),
				new VoicePipelineHealthResponse.StageHealth(speech.provider(), speech.serverReachable()), ready,
				Instant.now());
	}

	private VoiceAssistantResponse toResponse(VoiceAssistantResult result) {
		GeneratedAudio audio = result.generatedAudio();
		return new VoiceAssistantResponse(this.assistantProperties.getName(), result.transcript(),
				result.detectedLanguage(), result.requestedLanguage(), result.response(), result.provider(),
				result.model(), result.conversationId(),
				new GeneratedAudioMetadataResponse(audio.id(), "/api/assistant/audio/" + audio.id(),
						audio.contentType(), audio.expiresAt()),
				new VoiceTimingsResponse(result.transcriptionTimeMs(), result.aiTimeMs(), result.synthesisTimeMs(),
						result.totalTimeMs()),
				Instant.now(), result.pendingAction());
	}

	private TranscriptionHealthResult safeTranscriptionHealth() {
		try {
			return this.speechToTextService.health();
		}
		catch (Exception ex) {
			return new TranscriptionHealthResult("DOWN", this.assistantProperties.getName(),
					this.assistantProperties.getTranscription().getProvider(), false, null, Instant.now());
		}
	}

	private SpeechHealthResult safeSpeechHealth() {
		try {
			return this.textToSpeechService.health();
		}
		catch (Exception ex) {
			return new SpeechHealthResult("DOWN", this.assistantProperties.getName(),
					this.assistantProperties.getSpeech().getProvider(), false, false, Instant.now());
		}
	}

}

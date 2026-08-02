package com.mave.assistant.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mave.assistant.assistant.AssistantService;
import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.dto.AssistantRequest;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.exception.ProviderUnavailableException;
import com.mave.assistant.exception.TextToSpeechServiceUnavailableException;
import com.mave.assistant.exception.TranscriptionServiceUnavailableException;
import com.mave.assistant.exception.VoiceAiStageException;
import com.mave.assistant.exception.VoicePipelineException;
import com.mave.assistant.exception.VoiceSynthesisStageException;
import com.mave.assistant.exception.VoiceTranscriptionStageException;
import com.mave.assistant.speech.SpeechSynthesisRequest;
import com.mave.assistant.speech.SpeechSynthesisResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionResult;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;

class DefaultVoiceAssistantServiceTest {

	private final SpeechToTextService speechToTextService = Mockito.mock(SpeechToTextService.class);

	private final AssistantService assistantService = Mockito.mock(AssistantService.class);

	private final TextToSpeechService textToSpeechService = Mockito.mock(TextToSpeechService.class);

	private final GeneratedAudioStore generatedAudioStore = Mockito.mock(GeneratedAudioStore.class);

	private DefaultVoiceAssistantService service;

	@BeforeEach
	void setUp() {
		this.service = new DefaultVoiceAssistantService(this.speechToTextService, this.assistantService,
				this.textToSpeechService, this.generatedAudioStore, new VoicePipelineProperties());
	}

	@Test
	void validAudioCompletesAllStagesAndReturnsMetadata() {
		GeneratedAudio generatedAudio = generatedAudio();
		stubSuccess(generatedAudio);

		VoiceAssistantResult result = this.service
			.process(new VoiceAssistantCommand(audio(), "auto", "conversation-1", "voice-1", 1.0));

		assertThat(result.transcript()).isEqualTo("Hello Mave");
		assertThat(result.detectedLanguage()).isEqualTo("en");
		assertThat(result.requestedLanguage()).isEqualTo("auto");
		assertThat(result.response()).isEqualTo("Hello back");
		assertThat(result.provider()).isEqualTo("ollama");
		assertThat(result.model()).isEqualTo("qwen3:4b");
		assertThat(result.conversationId()).isEqualTo("conversation-1");
		assertThat(result.generatedAudio()).isEqualTo(generatedAudio);
		assertThat(result.totalTimeMs()).isGreaterThanOrEqualTo(0);

		ArgumentCaptor<AssistantRequest> assistantRequest = ArgumentCaptor.forClass(AssistantRequest.class);
		verify(this.assistantService).chat(assistantRequest.capture());
		assertThat(assistantRequest.getValue().message()).isEqualTo("Hello Mave");
		assertThat(assistantRequest.getValue().conversationId()).isEqualTo("conversation-1");

		ArgumentCaptor<SpeechSynthesisRequest> speechRequest = ArgumentCaptor.forClass(SpeechSynthesisRequest.class);
		verify(this.textToSpeechService).synthesize(speechRequest.capture());
		assertThat(speechRequest.getValue().text()).isEqualTo("Hello back");
		assertThat(speechRequest.getValue().voice()).isEqualTo("voice-1");
		assertThat(speechRequest.getValue().speed()).isEqualTo(1.0);
		verify(this.generatedAudioStore).save(wav(), "audio/wav", "voice-1");

		InOrder order = inOrder(this.speechToTextService, this.assistantService, this.textToSpeechService,
				this.generatedAudioStore);
		order.verify(this.speechToTextService).transcribe(any(), eq("auto"));
		order.verify(this.assistantService).chat(any());
		order.verify(this.textToSpeechService).synthesize(any());
		order.verify(this.generatedAudioStore).save(any(), eq("audio/wav"), eq("voice-1"));
	}

	@Test
	void newConversationIdFromAssistantServiceIsReturnedWhenAbsent() {
		stubSuccess(generatedAudio());
		when(this.assistantService.chat(any()))
			.thenReturn(new AssistantResponse("Hello back", "ollama", "qwen3:4b", "generated-id", Instant.now()));

		VoiceAssistantResult result = this.service.process(new VoiceAssistantCommand(audio(), "en", null, null, null));

		assertThat(result.conversationId()).isEqualTo("generated-id");
	}

	@Test
	void requestedLanguageIsForwarded() {
		stubSuccess(generatedAudio());

		this.service.process(new VoiceAssistantCommand(audio(), "ar", null, null, null));

		verify(this.speechToTextService).transcribe(any(), eq("ar"));
	}

	@Test
	void blankTranscriptPreventsAiAndSynthesis() {
		when(this.speechToTextService.transcribe(any(), any())).thenReturn(
				new TranscriptionResult("   ", null, "auto", null, 1L, "whisper-cpp", "Mave", Instant.now()));

		assertThatThrownBy(() -> this.service.process(new VoiceAssistantCommand(audio(), "auto", null, null, null)))
			.isInstanceOf(VoiceTranscriptionStageException.class);

		verify(this.assistantService, never()).chat(any());
		verify(this.textToSpeechService, never()).synthesize(any());
	}

	@Test
	void transcriptionFailurePreventsLaterStages() {
		when(this.speechToTextService.transcribe(any(), any()))
			.thenThrow(new TranscriptionServiceUnavailableException("offline"));

		assertThatThrownBy(() -> this.service.process(new VoiceAssistantCommand(audio(), "auto", null, null, null)))
			.isInstanceOf(VoiceTranscriptionStageException.class);

		verify(this.assistantService, never()).chat(any());
		verify(this.textToSpeechService, never()).synthesize(any());
	}

	@Test
	void aiFailurePreventsSynthesis() {
		when(this.speechToTextService.transcribe(any(), any())).thenReturn(transcription());
		when(this.assistantService.chat(any())).thenThrow(new ProviderUnavailableException("offline"));

		assertThatThrownBy(() -> this.service.process(new VoiceAssistantCommand(audio(), "auto", null, null, null)))
			.isInstanceOf(VoiceAiStageException.class);

		verify(this.textToSpeechService, never()).synthesize(any());
	}

	@Test
	void blankAiResponsePreventsSynthesis() {
		when(this.speechToTextService.transcribe(any(), any())).thenReturn(transcription());
		when(this.assistantService.chat(any()))
			.thenReturn(new AssistantResponse("   ", "ollama", "qwen3:4b", "conversation-1", Instant.now()));

		assertThatThrownBy(() -> this.service.process(new VoiceAssistantCommand(audio(), "auto", null, null, null)))
			.isInstanceOf(VoiceAiStageException.class);

		verify(this.textToSpeechService, never()).synthesize(any());
	}

	@Test
	void synthesisFailureReturnsSynthesisStageError() {
		when(this.speechToTextService.transcribe(any(), any())).thenReturn(transcription());
		when(this.assistantService.chat(any()))
			.thenReturn(new AssistantResponse("Hello back", "ollama", "qwen3:4b", "conversation-1", Instant.now()));
		when(this.textToSpeechService.synthesize(any())).thenThrow(new TextToSpeechServiceUnavailableException("down"));

		assertThatThrownBy(() -> this.service.process(new VoiceAssistantCommand(audio(), "auto", null, null, null)))
			.isInstanceOf(VoiceSynthesisStageException.class);
	}

	@Test
	void audioStoreFailureIsHandled() {
		when(this.speechToTextService.transcribe(any(), any())).thenReturn(transcription());
		when(this.assistantService.chat(any()))
			.thenReturn(new AssistantResponse("Hello back", "ollama", "qwen3:4b", "conversation-1", Instant.now()));
		when(this.textToSpeechService.synthesize(any()))
			.thenReturn(new SpeechSynthesisResult(wav(), "audio/wav", "voice-1", 1.0, 1L, "piper", "Mave",
					Instant.now()));
		when(this.generatedAudioStore.save(any(), any(), any())).thenThrow(new IllegalStateException("full"));

		assertThatThrownBy(() -> this.service.process(new VoiceAssistantCommand(audio(), "auto", null, null, null)))
			.isInstanceOf(VoicePipelineException.class);
	}

	@Test
	void markdownSpeechTextIsNormalizedConservatively() {
		assertThat(DefaultVoiceAssistantService.normalizeSpeechText("**Hello** `java` [OpenAI](https://openai.com)"))
			.isEqualTo("Hello java OpenAI");
	}

	private void stubSuccess(GeneratedAudio generatedAudio) {
		when(this.speechToTextService.transcribe(any(), any())).thenReturn(transcription());
		when(this.assistantService.chat(any()))
			.thenReturn(new AssistantResponse("Hello back", "ollama", "qwen3:4b", "conversation-1", Instant.now()));
		when(this.textToSpeechService.synthesize(any()))
			.thenReturn(new SpeechSynthesisResult(wav(), "audio/wav", "voice-1", 1.0, 1L, "piper", "Mave",
					Instant.now()));
		when(this.generatedAudioStore.save(any(), any(), any())).thenReturn(generatedAudio);
	}

	private TranscriptionResult transcription() {
		return new TranscriptionResult("Hello Mave", "en", "auto", null, 1L, "whisper-cpp", "Mave", Instant.now());
	}

	private GeneratedAudio generatedAudio() {
		return new GeneratedAudio("audio-id", wav(), "audio/wav", "voice-1", Instant.now(),
				Instant.now().plusSeconds(300));
	}

	private MockMultipartFile audio() {
		return new MockMultipartFile("audio", "sample.wav", "audio/wav", wav());
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' };
	}

}

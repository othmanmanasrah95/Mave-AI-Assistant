package com.mave.assistant.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.exception.InvalidAudioFileException;
import com.mave.assistant.exception.InvalidSpeechRequestException;
import com.mave.assistant.exception.UnsupportedVoiceException;
import com.mave.assistant.exception.VoiceAiStageException;
import com.mave.assistant.exception.VoiceSynthesisStageException;
import com.mave.assistant.exception.VoiceTranscriptionStageException;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class VoiceAssistantControllerTest {

	private MockMvc mockMvc;

	private final VoiceAssistantService voiceAssistantService = Mockito.mock(VoiceAssistantService.class);

	private final SpeechToTextService speechToTextService = Mockito.mock(SpeechToTextService.class);

	private final TextToSpeechService textToSpeechService = Mockito.mock(TextToSpeechService.class);

	private final AiProviderRouter providerRouter = Mockito.mock(AiProviderRouter.class);

	private final AssistantProperties assistantProperties = new AssistantProperties();

	private final VoicePipelineProperties voicePipelineProperties = new VoicePipelineProperties();

	private final AiProvider aiProvider = Mockito.mock(AiProvider.class);

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders
			.standaloneSetup(new VoiceAssistantController(this.voiceAssistantService, this.speechToTextService,
					this.textToSpeechService, this.providerRouter, this.assistantProperties,
					this.voicePipelineProperties))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	void validMultipartVoiceRequestReturnsSuccess() throws Exception {
		when(this.voiceAssistantService.process(any())).thenReturn(result());

		this.mockMvc
			.perform(multipart("/api/assistant/voice").file(wav())
				.param("language", "auto")
				.param("conversationId", "conversation-1")
				.param("voice", "voice-1")
				.param("speed", "1.0"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.assistant").value("Mave"))
			.andExpect(jsonPath("$.transcript").value("Hello Mave"))
			.andExpect(jsonPath("$.response").value("Hello back"))
			.andExpect(jsonPath("$.conversationId").value("conversation-1"))
			.andExpect(jsonPath("$.provider").value("ollama"))
			.andExpect(jsonPath("$.model").value("qwen3:4b"))
			.andExpect(jsonPath("$.audio.url").value("/api/assistant/audio/audio-id"))
			.andExpect(jsonPath("$.timings.totalMs").value(30));

		ArgumentCaptor<VoiceAssistantCommand> captor = ArgumentCaptor.forClass(VoiceAssistantCommand.class);
		verify(this.voiceAssistantService).process(captor.capture());
		org.assertj.core.api.Assertions.assertThat(captor.getValue().language()).isEqualTo("auto");
		org.assertj.core.api.Assertions.assertThat(captor.getValue().conversationId()).isEqualTo("conversation-1");
		org.assertj.core.api.Assertions.assertThat(captor.getValue().voice()).isEqualTo("voice-1");
		org.assertj.core.api.Assertions.assertThat(captor.getValue().speed()).isEqualTo(1.0);
	}

	@Test
	void missingAudioReturnsBadRequest() throws Exception {
		this.mockMvc.perform(multipart("/api/assistant/voice").param("language", "auto"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void invalidAudioReturnsBadRequest() throws Exception {
		when(this.voiceAssistantService.process(any())).thenThrow(new InvalidAudioFileException("Audio is invalid."));

		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error").value("Invalid audio request"));
	}

	@Test
	void invalidSpeechOptionReturnsBadRequest() throws Exception {
		when(this.voiceAssistantService.process(any()))
			.thenThrow(new InvalidSpeechRequestException("Speech speed must be between 0.5 and 2.0."));

		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()).param("speed", "3.0"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void unsupportedVoiceReturnsBadRequest() throws Exception {
		when(this.voiceAssistantService.process(any()))
			.thenThrow(new UnsupportedVoiceException("Requested voice is not configured for Mave."));

		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()).param("voice", "unknown"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void blankTranscriptReturnsUnprocessableEntityWithStage() throws Exception {
		when(this.voiceAssistantService.process(any()))
			.thenThrow(new VoiceTranscriptionStageException(HttpStatus.UNPROCESSABLE_ENTITY, "No recognizable speech",
					"No speech could be recognized in the uploaded audio."));

		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()))
			.andExpect(status().isUnprocessableEntity())
			.andExpect(jsonPath("$.stage").value("TRANSCRIPTION"));
	}

	@Test
	void dependencyFailuresReturnMappedStatusesAndStages() throws Exception {
		doThrow(new VoiceTranscriptionStageException(HttpStatus.SERVICE_UNAVAILABLE, "Voice transcription failed",
				"Voice transcription failed because the local transcription service is unavailable."))
			.when(this.voiceAssistantService)
			.process(any());
		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.stage").value("TRANSCRIPTION"));

		doThrow(new VoiceAiStageException(HttpStatus.SERVICE_UNAVAILABLE, "AI provider unavailable",
				"Mave could not generate an AI response because the selected AI provider is unavailable."))
			.when(this.voiceAssistantService)
			.process(any());
		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.stage").value("AI"));

		doThrow(new VoiceSynthesisStageException(HttpStatus.GATEWAY_TIMEOUT, "Speech synthesis timed out",
				"Mave generated a text response, but speech synthesis timed out."))
			.when(this.voiceAssistantService)
			.process(any());
		this.mockMvc.perform(multipart("/api/assistant/voice").file(wav()))
			.andExpect(status().isGatewayTimeout())
			.andExpect(jsonPath("$.stage").value("SYNTHESIS"));
	}

	@Test
	void healthReadyWhenAllServicesAvailable() throws Exception {
		stubHealth(true, true, true);

		this.mockMvc.perform(get("/api/assistant/voice/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.ready").value(true))
			.andExpect(jsonPath("$.transcription.available").value(true))
			.andExpect(jsonPath("$.ai.provider").value("ollama"))
			.andExpect(jsonPath("$.speech.available").value(true));
	}

	@Test
	void healthDegradedWhenAnyServiceUnavailable() throws Exception {
		stubHealth(false, true, false);

		this.mockMvc.perform(get("/api/assistant/voice/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DEGRADED"))
			.andExpect(jsonPath("$.ready").value(false))
			.andExpect(jsonPath("$.transcription.available").value(false))
			.andExpect(jsonPath("$.speech.available").value(false));
	}

	private void stubHealth(boolean transcriptionAvailable, boolean aiAvailable, boolean speechAvailable) {
		when(this.speechToTextService.health())
			.thenReturn(new TranscriptionHealthResult(transcriptionAvailable ? "UP" : "DOWN", "Mave", "whisper-cpp",
					transcriptionAvailable, "http://127.0.0.1:8081", Instant.now()));
		when(this.textToSpeechService.health())
			.thenReturn(new SpeechHealthResult(speechAvailable ? "UP" : "DOWN", "Mave", "piper", speechAvailable,
					true, Instant.now()));
		when(this.providerRouter.selectedProviderName()).thenReturn("ollama");
		when(this.aiProvider.getName()).thenReturn("ollama");
		when(this.aiProvider.isAvailable()).thenReturn(aiAvailable);
		when(this.providerRouter.providers()).thenReturn(List.of(this.aiProvider));
	}

	private VoiceAssistantResult result() {
		GeneratedAudio generatedAudio = new GeneratedAudio("audio-id",
				new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' }, "audio/wav", "voice-1",
				Instant.parse("2026-08-03T01:00:00Z"), Instant.parse("2026-08-03T01:05:00Z"));
		return new VoiceAssistantResult("Hello Mave", "en", "auto", "Hello back", "ollama", "qwen3:4b",
				"conversation-1", generatedAudio, 10, 10, 10, 30);
	}

	private MockMultipartFile wav() {
		return new MockMultipartFile("audio", "sample.wav", "audio/wav",
				new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' });
	}

}

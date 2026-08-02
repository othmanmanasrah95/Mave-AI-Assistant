package com.mave.assistant.voice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.assistant.AssistantService;
import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.controller.GeneratedAudioController;
import com.mave.assistant.controller.VoiceAssistantController;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.provider.AiProviderRouter;
import com.mave.assistant.speech.SpeechSynthesisResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionResult;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class VoiceAssistantMockedIntegrationTest {

	@Test
	void multipartVoiceRequestStoresAudioThatCanBeRetrieved() throws Exception {
		SpeechToTextService speechToTextService = Mockito.mock(SpeechToTextService.class);
		AssistantService assistantService = Mockito.mock(AssistantService.class);
		TextToSpeechService textToSpeechService = Mockito.mock(TextToSpeechService.class);
		AiProviderRouter providerRouter = Mockito.mock(AiProviderRouter.class);
		AssistantProperties assistantProperties = new AssistantProperties();
		VoicePipelineProperties voiceProperties = new VoicePipelineProperties();
		InMemoryGeneratedAudioStore generatedAudioStore = new InMemoryGeneratedAudioStore(voiceProperties,
				Clock.systemUTC());
		VoiceAssistantService voiceAssistantService = new DefaultVoiceAssistantService(speechToTextService,
				assistantService, textToSpeechService, generatedAudioStore, voiceProperties);

		when(speechToTextService.transcribe(any(), any())).thenReturn(new TranscriptionResult("Hello Mave", "en",
				"auto", null, 5L, "whisper-cpp", "Mave", Instant.now()));
		when(assistantService.chat(any()))
			.thenReturn(new AssistantResponse("Hello back", "ollama", "qwen3:4b", "conversation-1", Instant.now()));
		when(textToSpeechService.synthesize(any()))
			.thenReturn(new SpeechSynthesisResult(wav(), "audio/wav", "voice-1", 1.0, 7L, "piper", "Mave",
					Instant.now()));

		MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(
					new VoiceAssistantController(voiceAssistantService, speechToTextService, textToSpeechService,
							providerRouter, assistantProperties, voiceProperties),
					new GeneratedAudioController(generatedAudioStore))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

		MvcResult response = mockMvc.perform(multipart("/api/assistant/voice").file(audio()).param("language", "auto"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.transcript").value("Hello Mave"))
			.andExpect(jsonPath("$.response").value("Hello back"))
			.andExpect(jsonPath("$.audio.url").exists())
			.andReturn();

		String body = response.getResponse().getContentAsString();
		String audioUrl = body.replaceAll(".*\"url\":\"([^\"]+)\".*", "$1");
		mockMvc.perform(get(audioUrl)).andExpect(status().isOk()).andExpect(content().contentType("audio/wav"))
			.andExpect(content().bytes(wav()));
	}

	private MockMultipartFile audio() {
		return new MockMultipartFile("audio", "sample.wav", "audio/wav", wav());
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' };
	}

}

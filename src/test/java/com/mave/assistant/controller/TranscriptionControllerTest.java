package com.mave.assistant.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.exception.AudioFileTooLargeException;
import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.exception.InvalidAudioFileException;
import com.mave.assistant.exception.TranscriptionFailedException;
import com.mave.assistant.exception.TranscriptionServiceUnavailableException;
import com.mave.assistant.exception.TranscriptionTimeoutException;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionHealthResult;
import com.mave.assistant.transcription.TranscriptionResult;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TranscriptionControllerTest {

	private MockMvc mockMvc;

	private final SpeechToTextService speechToTextService = org.mockito.Mockito.mock(SpeechToTextService.class);

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.standaloneSetup(new TranscriptionController(this.speechToTextService))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	void validMultipartRequestReturnsSuccess() throws Exception {
		when(this.speechToTextService.transcribe(any(), eq("auto")))
			.thenReturn(new TranscriptionResult("Hello Mave", "en", "auto", 1000L, 500L, "whisper-cpp", "Mave",
					Instant.parse("2026-08-02T20:45:00Z")));

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(wav()).param("language", "auto"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.transcript").value("Hello Mave"))
			.andExpect(jsonPath("$.detectedLanguage").value("en"))
			.andExpect(jsonPath("$.assistant").value("Mave"));
	}

	@Test
	void missingAudioReturnsBadRequest() throws Exception {
		this.mockMvc.perform(multipart("/api/assistant/transcribe").param("language", "auto"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void invalidAudioReturnsBadRequest() throws Exception {
		when(this.speechToTextService.transcribe(any(), any()))
			.thenThrow(new InvalidAudioFileException("Audio file must not be empty."));

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(wav()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error").value("Invalid audio request"));
	}

	@Test
	void oversizedAudioReturnsPayloadTooLarge() throws Exception {
		when(this.speechToTextService.transcribe(any(), any()))
			.thenThrow(new AudioFileTooLargeException("Audio file exceeds the configured maximum size."));

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(wav()))
			.andExpect(status().isPayloadTooLarge())
			.andExpect(jsonPath("$.status").value(413));
	}

	@Test
	void whisperUnavailableReturnsServiceUnavailable() throws Exception {
		when(this.speechToTextService.transcribe(any(), any()))
			.thenThrow(new TranscriptionServiceUnavailableException("Local Whisper server is not reachable."));

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(wav()))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.status").value(503));
	}

	@Test
	void whisperTimeoutReturnsGatewayTimeout() throws Exception {
		when(this.speechToTextService.transcribe(any(), any()))
			.thenThrow(new TranscriptionTimeoutException("Local Whisper transcription timed out."));

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(wav()))
			.andExpect(status().isGatewayTimeout())
			.andExpect(jsonPath("$.status").value(504));
	}

	@Test
	void malformedUpstreamResponseReturnsBadGateway() throws Exception {
		when(this.speechToTextService.transcribe(any(), any()))
			.thenThrow(new TranscriptionFailedException("Local Whisper returned malformed output."));

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(wav()))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.status").value(502));
	}

	@Test
	void transcriptionHealthReturnsStatus() throws Exception {
		when(this.speechToTextService.health())
			.thenReturn(new TranscriptionHealthResult("UP", "Mave", "whisper-cpp", true, "http://127.0.0.1:8081",
					Instant.now()));

		this.mockMvc.perform(get("/api/assistant/transcription/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.assistant").value("Mave"))
			.andExpect(jsonPath("$.serverReachable").value(true));
	}

	private MockMultipartFile wav() {
		return new MockMultipartFile("audio", "sample.wav", "audio/wav",
				new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' });
	}

}

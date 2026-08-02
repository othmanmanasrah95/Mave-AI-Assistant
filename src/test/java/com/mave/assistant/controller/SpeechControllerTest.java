package com.mave.assistant.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.exception.InvalidSpeechRequestException;
import com.mave.assistant.exception.TextToSpeechFailedException;
import com.mave.assistant.exception.TextToSpeechServiceUnavailableException;
import com.mave.assistant.exception.TextToSpeechTimeoutException;
import com.mave.assistant.exception.UnsupportedVoiceException;
import com.mave.assistant.speech.SpeechHealthResult;
import com.mave.assistant.speech.SpeechSynthesisResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.speech.VoiceInfo;
import com.mave.assistant.speech.VoiceListResult;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SpeechControllerTest {

	private MockMvc mockMvc;

	private final TextToSpeechService textToSpeechService = org.mockito.Mockito.mock(TextToSpeechService.class);

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.standaloneSetup(new SpeechController(this.textToSpeechService))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	void validRequestReturnsWavAudio() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenReturn(new SpeechSynthesisResult(wav(), "audio/wav", "en_US-lessac-medium", 1.0, 25L, "piper",
					"Mave", Instant.now()));

		this.mockMvc.perform(post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON)
			.accept("audio/wav")
			.content("{\"text\":\"Hello. I am Mave.\",\"speed\":1.0}"))
			.andExpect(status().isOk())
			.andExpect(content().contentType("audio/wav"))
			.andExpect(header().string("Content-Disposition", "inline; filename=\"mave-speech.wav\""))
			.andExpect(header().string("X-Mave-TTS-Provider", "piper"))
			.andExpect(header().string("X-Mave-Voice", "en_US-lessac-medium"))
			.andExpect(header().string("X-Mave-Processing-Time-Ms", "25"))
			.andExpect(content().bytes(wav()));
	}

	@Test
	void missingBodyReturnsBadRequest() throws Exception {
		this.mockMvc.perform(post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void missingTextReturnsBadRequest() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new InvalidSpeechRequestException("Speech text is required."));

		this.mockMvc.perform(post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error").value("Invalid speech request"));
	}

	@Test
	void blankTextReturnsBadRequest() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new InvalidSpeechRequestException("Speech text must not be blank."));

		this.mockMvc.perform(
				post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"   \"}"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void oversizedTextReturnsBadRequest() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new InvalidSpeechRequestException("Speech text exceeds the configured maximum length."));

		this.mockMvc.perform(post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON)
			.content("{\"text\":\"too long\"}"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void unknownVoiceReturnsBadRequest() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new UnsupportedVoiceException("Requested voice is not configured for Mave."));

		this.mockMvc.perform(post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON)
			.content("{\"text\":\"hello\",\"voice\":\"unknown\"}"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void invalidSpeedReturnsBadRequest() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new InvalidSpeechRequestException("Speech speed must be between 0.5 and 2.0."));

		this.mockMvc.perform(
				post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void piperUnavailableReturnsServiceUnavailable() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new TextToSpeechServiceUnavailableException("Local Piper server is not reachable."));

		this.mockMvc.perform(
				post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.status").value(503));
	}

	@Test
	void piperTimeoutReturnsGatewayTimeout() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new TextToSpeechTimeoutException("Local Piper synthesis timed out."));

		this.mockMvc.perform(
				post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
			.andExpect(status().isGatewayTimeout())
			.andExpect(jsonPath("$.status").value(504));
	}

	@Test
	void malformedPiperResponseReturnsBadGateway() throws Exception {
		when(this.textToSpeechService.synthesize(any()))
			.thenThrow(new TextToSpeechFailedException("Local Piper returned malformed WAV audio."));

		this.mockMvc.perform(
				post("/api/assistant/speak").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.status").value(502));
	}

	@Test
	void speechHealthReturnsStatus() throws Exception {
		when(this.textToSpeechService.health())
			.thenReturn(new SpeechHealthResult("UP", "Mave", "piper", true, true, Instant.now()));

		this.mockMvc.perform(get("/api/assistant/speech/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.assistant").value("Mave"))
			.andExpect(jsonPath("$.serverReachable").value(true));
	}

	@Test
	void voicesReturnsConfiguredVoices() throws Exception {
		when(this.textToSpeechService.voices())
			.thenReturn(new VoiceListResult("piper", "en_US-lessac-medium",
					List.of(new VoiceInfo("en_US-lessac-medium", "en_US", true, true)), Instant.now()));

		this.mockMvc.perform(get("/api/assistant/speech/voices"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.provider").value("piper"))
			.andExpect(jsonPath("$.voices[0].id").value("en_US-lessac-medium"));
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' };
	}

}

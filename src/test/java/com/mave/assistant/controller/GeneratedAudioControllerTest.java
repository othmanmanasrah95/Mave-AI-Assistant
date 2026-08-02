package com.mave.assistant.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.voice.GeneratedAudio;
import com.mave.assistant.voice.GeneratedAudioStore;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class GeneratedAudioControllerTest {

	private MockMvc mockMvc;

	private final GeneratedAudioStore generatedAudioStore = Mockito.mock(GeneratedAudioStore.class);

	@BeforeEach
	void setUp() {
		this.mockMvc = MockMvcBuilders.standaloneSetup(new GeneratedAudioController(this.generatedAudioStore))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	void existingAudioIdReturnsWavBytesAndSafeHeaders() throws Exception {
		when(this.generatedAudioStore.find("audio-id"))
			.thenReturn(Optional.of(new GeneratedAudio("audio-id", wav(), "audio/wav", "voice-1",
					Instant.parse("2026-08-03T01:00:00Z"), Instant.parse("2026-08-03T01:05:00Z"))));

		this.mockMvc.perform(get("/api/assistant/audio/audio-id"))
			.andExpect(status().isOk())
			.andExpect(content().contentType("audio/wav"))
			.andExpect(header().string("Content-Disposition", "inline; filename=\"mave-response.wav\""))
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(header().string("X-Mave-Voice", "voice-1"))
			.andExpect(header().string("X-Mave-Audio-Expires-At", "2026-08-03T01:05:00Z"))
			.andExpect(content().bytes(wav()));
	}

	@Test
	void unknownOrExpiredAudioReturnsNotFound() throws Exception {
		when(this.generatedAudioStore.find("missing")).thenReturn(Optional.empty());

		this.mockMvc.perform(get("/api/assistant/audio/missing"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void pathTraversalLikeIdDoesNotResolveAudio() throws Exception {
		this.mockMvc.perform(get("/api/assistant/audio/..%2Fsecret"))
			.andExpect(status().isNotFound());
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E' };
	}

}

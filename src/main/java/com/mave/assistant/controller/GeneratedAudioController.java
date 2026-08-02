package com.mave.assistant.controller;

import com.mave.assistant.exception.GeneratedAudioNotFoundException;
import com.mave.assistant.voice.GeneratedAudio;
import com.mave.assistant.voice.GeneratedAudioStore;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class GeneratedAudioController {

	private final GeneratedAudioStore generatedAudioStore;

	public GeneratedAudioController(GeneratedAudioStore generatedAudioStore) {
		this.generatedAudioStore = generatedAudioStore;
	}

	@GetMapping("/audio/{audioId}")
	public ResponseEntity<byte[]> audio(@PathVariable String audioId) {
		GeneratedAudio generatedAudio = this.generatedAudioStore.find(audioId)
			.orElseThrow(() -> new GeneratedAudioNotFoundException("Generated audio is missing or expired."));
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(generatedAudio.contentType()))
			.cacheControl(CacheControl.noStore())
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline().filename("mave-response.wav").build().toString())
			.header("X-Mave-Voice", generatedAudio.voice() == null ? "server-default" : generatedAudio.voice())
			.header("X-Mave-Audio-Expires-At", generatedAudio.expiresAt().toString())
			.body(generatedAudio.audio());
	}

}

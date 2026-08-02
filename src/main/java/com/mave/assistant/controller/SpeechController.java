package com.mave.assistant.controller;

import com.mave.assistant.dto.SpeakRequest;
import com.mave.assistant.dto.SpeechHealthResponse;
import com.mave.assistant.dto.VoiceInfoResponse;
import com.mave.assistant.dto.VoicesResponse;
import com.mave.assistant.speech.SpeechHealthResult;
import com.mave.assistant.speech.SpeechSynthesisRequest;
import com.mave.assistant.speech.SpeechSynthesisResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.speech.VoiceListResult;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class SpeechController {

	private final TextToSpeechService textToSpeechService;

	public SpeechController(TextToSpeechService textToSpeechService) {
		this.textToSpeechService = textToSpeechService;
	}

	@PostMapping(path = "/speak", consumes = MediaType.APPLICATION_JSON_VALUE, produces = "audio/wav")
	public ResponseEntity<byte[]> speak(@RequestBody SpeakRequest request) {
		SpeechSynthesisResult result = this.textToSpeechService
			.synthesize(new SpeechSynthesisRequest(request.text(), request.voice(), request.speed()));
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType("audio/wav"))
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline().filename("mave-speech.wav").build().toString())
			.header("X-Mave-TTS-Provider", result.provider())
			.header("X-Mave-Voice", result.voice())
			.header("X-Mave-Processing-Time-Ms", Long.toString(result.processingTimeMs()))
			.body(result.audio());
	}

	@GetMapping("/speech/health")
	public SpeechHealthResponse speechHealth() {
		SpeechHealthResult result = this.textToSpeechService.health();
		return new SpeechHealthResponse(result.status(), result.assistant(), result.provider(), result.serverReachable(),
				result.defaultVoiceConfigured(), result.timestamp());
	}

	@GetMapping("/speech/voices")
	public VoicesResponse voices() {
		VoiceListResult result = this.textToSpeechService.voices();
		List<VoiceInfoResponse> voices = result.voices()
			.stream()
			.map(voice -> new VoiceInfoResponse(voice.id(), voice.language(), voice.selected(), voice.available()))
			.toList();
		return new VoicesResponse(result.provider(), result.defaultVoice(), voices, result.timestamp());
	}

}

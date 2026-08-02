package com.mave.assistant.controller;

import com.mave.assistant.dto.TranscriptionHealthResponse;
import com.mave.assistant.dto.TranscriptionResponse;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionHealthResult;
import com.mave.assistant.transcription.TranscriptionResult;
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
public class TranscriptionController {

	private final SpeechToTextService speechToTextService;

	public TranscriptionController(SpeechToTextService speechToTextService) {
		this.speechToTextService = speechToTextService;
	}

	@PostMapping(path = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<TranscriptionResponse> transcribe(@RequestParam("audio") MultipartFile audio,
			@RequestParam(value = "language", required = false) String language) {
		TranscriptionResult result = this.speechToTextService.transcribe(audio, language);
		return ResponseEntity.ok(new TranscriptionResponse(result.transcript(), result.detectedLanguage(),
				result.requestedLanguage(), result.durationMs(), result.processingTimeMs(), result.provider(),
				result.assistant(), result.timestamp()));
	}

	@GetMapping("/transcription/health")
	public TranscriptionHealthResponse transcriptionHealth() {
		TranscriptionHealthResult result = this.speechToTextService.health();
		return new TranscriptionHealthResponse(result.status(), result.assistant(), result.provider(),
				result.serverReachable(), result.baseUrl(), result.timestamp());
	}

}

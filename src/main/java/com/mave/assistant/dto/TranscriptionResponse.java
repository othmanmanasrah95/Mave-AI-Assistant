package com.mave.assistant.dto;

import java.time.Instant;

public record TranscriptionResponse(String transcript, String detectedLanguage, String requestedLanguage,
		Long durationMs, long processingTimeMs, String provider, String assistant, Instant timestamp) {
}

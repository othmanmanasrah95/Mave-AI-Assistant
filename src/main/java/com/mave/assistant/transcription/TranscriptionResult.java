package com.mave.assistant.transcription;

import java.time.Instant;

public record TranscriptionResult(String transcript, String detectedLanguage, String requestedLanguage,
		Long durationMs, long processingTimeMs, String provider, String assistant, Instant timestamp) {
}

package com.mave.assistant.transcription;

import java.time.Instant;

public record TranscriptionHealthResult(String status, String assistant, String provider, boolean serverReachable,
		String baseUrl, Instant timestamp) {
}

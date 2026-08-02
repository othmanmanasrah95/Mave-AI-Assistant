package com.mave.assistant.dto;

import java.time.Instant;

public record TranscriptionHealthResponse(String status, String assistant, String provider, boolean serverReachable,
		String baseUrl, Instant timestamp) {
}

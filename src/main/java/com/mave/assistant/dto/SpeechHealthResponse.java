package com.mave.assistant.dto;

import java.time.Instant;

public record SpeechHealthResponse(String status, String assistant, String provider, boolean serverReachable,
		boolean defaultVoiceConfigured, Instant timestamp) {
}

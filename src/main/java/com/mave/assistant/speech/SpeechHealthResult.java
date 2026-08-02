package com.mave.assistant.speech;

import java.time.Instant;

public record SpeechHealthResult(String status, String assistant, String provider, boolean serverReachable,
		boolean defaultVoiceConfigured, Instant timestamp) {
}

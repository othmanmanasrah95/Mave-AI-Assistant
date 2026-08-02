package com.mave.assistant.speech;

import java.time.Instant;

public record SpeechSynthesisResult(byte[] audio, String contentType, String voice, double speed,
		long processingTimeMs, String provider, String assistant, Instant timestamp) {
}

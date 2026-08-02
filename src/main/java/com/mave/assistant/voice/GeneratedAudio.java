package com.mave.assistant.voice;

import java.time.Instant;

public record GeneratedAudio(String id, byte[] audio, String contentType, String voice, Instant createdAt,
		Instant expiresAt) {
}

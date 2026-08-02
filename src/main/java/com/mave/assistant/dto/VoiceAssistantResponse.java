package com.mave.assistant.dto;

import java.time.Instant;

public record VoiceAssistantResponse(String assistant, String transcript, String detectedLanguage,
		String requestedLanguage, String response, String provider, String model, String conversationId,
		GeneratedAudioMetadataResponse audio, VoiceTimingsResponse timings, Instant timestamp) {
}

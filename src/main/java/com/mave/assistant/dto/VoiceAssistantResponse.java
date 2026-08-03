package com.mave.assistant.dto;

import java.time.Instant;

public record VoiceAssistantResponse(String assistant, String transcript, String detectedLanguage,
		String requestedLanguage, String response, String provider, String model, String conversationId,
		GeneratedAudioMetadataResponse audio, VoiceTimingsResponse timings, Instant timestamp,
		PendingActionResponse pendingAction) {

	public VoiceAssistantResponse(String assistant, String transcript, String detectedLanguage,
			String requestedLanguage, String response, String provider, String model, String conversationId,
			GeneratedAudioMetadataResponse audio, VoiceTimingsResponse timings, Instant timestamp) {
		this(assistant, transcript, detectedLanguage, requestedLanguage, response, provider, model, conversationId,
				audio, timings, timestamp, null);
	}

}

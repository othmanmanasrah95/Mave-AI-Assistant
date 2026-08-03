package com.mave.assistant.voice;

import com.mave.assistant.dto.PendingActionResponse;

public record VoiceAssistantResult(String transcript, String detectedLanguage, String requestedLanguage,
		String response, String provider, String model, String conversationId, GeneratedAudio generatedAudio,
		long transcriptionTimeMs, long aiTimeMs, long synthesisTimeMs, long totalTimeMs,
		PendingActionResponse pendingAction) {

	public VoiceAssistantResult(String transcript, String detectedLanguage, String requestedLanguage, String response,
			String provider, String model, String conversationId, GeneratedAudio generatedAudio, long transcriptionTimeMs,
			long aiTimeMs, long synthesisTimeMs, long totalTimeMs) {
		this(transcript, detectedLanguage, requestedLanguage, response, provider, model, conversationId, generatedAudio,
				transcriptionTimeMs, aiTimeMs, synthesisTimeMs, totalTimeMs, null);
	}

}

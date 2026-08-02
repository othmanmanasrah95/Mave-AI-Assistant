package com.mave.assistant.voice;

public record VoiceAssistantResult(String transcript, String detectedLanguage, String requestedLanguage,
		String response, String provider, String model, String conversationId, GeneratedAudio generatedAudio,
		long transcriptionTimeMs, long aiTimeMs, long synthesisTimeMs, long totalTimeMs) {
}

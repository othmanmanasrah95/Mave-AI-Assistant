package com.mave.assistant.dto;

import java.time.Instant;

public record AssistantResponse(String response, String provider, String model, String conversationId,
		Instant timestamp) {
}

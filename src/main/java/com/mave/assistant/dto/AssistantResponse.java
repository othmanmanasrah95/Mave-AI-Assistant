package com.mave.assistant.dto;

import java.time.Instant;

public record AssistantResponse(String response, String provider, String model, String conversationId,
		Instant timestamp, PendingActionResponse pendingAction) {

	public AssistantResponse(String response, String provider, String model, String conversationId, Instant timestamp) {
		this(response, provider, model, conversationId, timestamp, null);
	}

}

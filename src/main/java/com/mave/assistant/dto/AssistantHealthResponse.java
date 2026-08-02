package com.mave.assistant.dto;

import java.time.Instant;

public record AssistantHealthResponse(String status, String application, String selectedProvider,
		boolean providerAvailable, Instant timestamp) {
}

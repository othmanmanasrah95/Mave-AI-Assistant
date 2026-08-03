package com.mave.assistant.dto;

import java.time.Instant;

public record ActionExecutionResponse(String actionId, String status, String toolId, String message,
		Instant executedAt) {
}

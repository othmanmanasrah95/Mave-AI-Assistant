package com.mave.assistant.dto;

import java.time.Instant;

public record AssistantToolsHealthResponse(String status, boolean toolsEnabled, int registeredTools,
		int enabledReadOnlyTools, int enabledActionTools, int pendingActions, Instant timestamp) {
}

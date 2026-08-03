package com.mave.assistant.dto;

import java.time.Instant;
import java.util.Map;

public record PendingActionResponse(String id, String toolId, String title, String summary,
		Map<String, Object> safeParameters, Instant expiresAt, String status) {
}

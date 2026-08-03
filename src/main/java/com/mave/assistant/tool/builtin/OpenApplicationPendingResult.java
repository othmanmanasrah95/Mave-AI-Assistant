package com.mave.assistant.tool.builtin;

import java.time.Instant;

public record OpenApplicationPendingResult(String status, String actionId, String summary, Instant expiresAt) {
}

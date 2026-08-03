package com.mave.assistant.tool;

import java.time.Instant;

public record ToolExecutionContext(String conversationId, String requestId, String provider, Instant requestedAt) {
}

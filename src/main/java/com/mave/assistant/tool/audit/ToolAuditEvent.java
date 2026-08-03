package com.mave.assistant.tool.audit;

import java.time.Instant;

public record ToolAuditEvent(String id, String requestId, String conversationId, String toolId, ToolAuditStatus status,
		Instant timestamp, String safeSummary) {
}

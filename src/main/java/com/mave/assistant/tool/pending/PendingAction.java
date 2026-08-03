package com.mave.assistant.tool.pending;

import java.time.Instant;
import java.util.Map;

public record PendingAction(String id, String toolId, String displayName, String summary,
		Map<String, Object> safeParameters, String conversationId, String requestId, Instant createdAt,
		Instant expiresAt, PendingActionStatus status) {

	public PendingAction withStatus(PendingActionStatus status) {
		return new PendingAction(this.id, this.toolId, this.displayName, this.summary, this.safeParameters,
				this.conversationId, this.requestId, this.createdAt, this.expiresAt, status);
	}

}

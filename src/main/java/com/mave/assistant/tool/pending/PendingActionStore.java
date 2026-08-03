package com.mave.assistant.tool.pending;

import java.util.Optional;

public interface PendingActionStore {

	PendingAction create(String toolId, String displayName, String summary, java.util.Map<String, Object> safeParameters,
			String conversationId, String requestId);

	Optional<PendingAction> find(String actionId);

	Optional<PendingAction> findLatestPendingForRequest(String requestId);

	PendingAction confirm(String actionId);

	PendingAction reject(String actionId);

	PendingAction markExecuted(String actionId);

	PendingAction markFailed(String actionId);

	int removeExpired();

	int pendingCount();

}

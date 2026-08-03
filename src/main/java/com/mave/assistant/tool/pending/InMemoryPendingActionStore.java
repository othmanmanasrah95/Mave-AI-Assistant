package com.mave.assistant.tool.pending;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.ToolException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class InMemoryPendingActionStore implements PendingActionStore {

	private static final SecureRandom secureRandom = new SecureRandom();

	private final ConcurrentHashMap<String, PendingAction> actions = new ConcurrentHashMap<>();

	private final AssistantProperties properties;

	private final Clock clock;

	public InMemoryPendingActionStore(AssistantProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public PendingAction create(String toolId, String displayName, String summary, Map<String, Object> safeParameters,
			String conversationId, String requestId) {
		if (!this.properties.getTools().isEnabled()) {
			throw new ToolException(HttpStatus.FORBIDDEN, "Tools disabled", "Mave tools are disabled.");
		}
		removeExpired();
		if (pendingCount() >= this.properties.getTools().getConfirmation().getMaxPendingActions()) {
			throw new ToolException(HttpStatus.SERVICE_UNAVAILABLE, "Pending action limit reached",
					"Too many pending actions are waiting for confirmation.");
		}
		Instant now = Instant.now(this.clock);
		PendingAction action = new PendingAction(newActionId(), toolId, displayName, summary, Map.copyOf(safeParameters),
				conversationId, requestId, now,
				now.plus(this.properties.getTools().getConfirmation().getPendingActionTtl()), PendingActionStatus.PENDING);
		this.actions.put(action.id(), action);
		return action;
	}

	@Override
	public Optional<PendingAction> find(String actionId) {
		validateActionId(actionId);
		PendingAction action = this.actions.get(actionId);
		if (action == null) {
			return Optional.empty();
		}
		if (isExpired(action)) {
			return Optional.of(expire(actionId, action));
		}
		return Optional.of(action);
	}

	@Override
	public Optional<PendingAction> findLatestPendingForRequest(String requestId) {
		if (requestId == null) {
			return Optional.empty();
		}
		return this.actions.values()
			.stream()
			.filter(action -> requestId.equals(action.requestId()))
			.filter(action -> action.status() == PendingActionStatus.PENDING)
			.max(Comparator.comparing(PendingAction::createdAt));
	}

	@Override
	public PendingAction confirm(String actionId) {
		return transition(actionId, PendingActionStatus.CONFIRMED);
	}

	@Override
	public PendingAction reject(String actionId) {
		return transition(actionId, PendingActionStatus.REJECTED);
	}

	@Override
	public PendingAction markExecuted(String actionId) {
		return transition(actionId, PendingActionStatus.EXECUTED);
	}

	@Override
	public PendingAction markFailed(String actionId) {
		return transition(actionId, PendingActionStatus.FAILED);
	}

	@Override
	@Scheduled(fixedDelayString = "${assistant.tools.confirmation.cleanup-interval:30s}")
	public int removeExpired() {
		int[] removed = { 0 };
		this.actions.replaceAll((id, action) -> {
			if (action.status() == PendingActionStatus.PENDING && isExpired(action)) {
				removed[0]++;
				return action.withStatus(PendingActionStatus.EXPIRED);
			}
			return action;
		});
		return removed[0];
	}

	@Override
	public int pendingCount() {
		return (int) this.actions.values().stream().filter(action -> action.status() == PendingActionStatus.PENDING).count();
	}

	private PendingAction transition(String actionId, PendingActionStatus targetStatus) {
		validateActionId(actionId);
		PendingAction[] updated = new PendingAction[1];
		this.actions.compute(actionId, (id, existing) -> {
			if (existing == null) {
				throw new ToolException(HttpStatus.NOT_FOUND, "Pending action not found", "Pending action was not found.");
			}
			PendingAction current = existing.status() == PendingActionStatus.PENDING && isExpired(existing)
					? existing.withStatus(PendingActionStatus.EXPIRED) : existing;
			validateTransition(current, targetStatus);
			updated[0] = current.withStatus(targetStatus);
			return updated[0];
		});
		return updated[0];
	}

	private PendingAction expire(String actionId, PendingAction action) {
		return this.actions.compute(actionId, (id, existing) -> existing == null ? null : existing.withStatus(PendingActionStatus.EXPIRED));
	}

	private void validateTransition(PendingAction action, PendingActionStatus targetStatus) {
		if (action.status() == PendingActionStatus.EXPIRED) {
			throw new ToolException(HttpStatus.GONE, "Pending action expired", "Pending action has expired.");
		}
		if (targetStatus == PendingActionStatus.CONFIRMED && action.status() != PendingActionStatus.PENDING) {
			throw new ToolException(HttpStatus.CONFLICT, "Pending action conflict",
					"Pending action is no longer waiting for confirmation.");
		}
		if (targetStatus == PendingActionStatus.REJECTED && action.status() != PendingActionStatus.PENDING) {
			throw new ToolException(HttpStatus.CONFLICT, "Pending action conflict",
					"Pending action is no longer waiting for cancellation.");
		}
		if ((targetStatus == PendingActionStatus.EXECUTED || targetStatus == PendingActionStatus.FAILED)
				&& action.status() != PendingActionStatus.CONFIRMED) {
			throw new ToolException(HttpStatus.CONFLICT, "Pending action conflict",
					"Pending action is not confirmed for execution.");
		}
	}

	private boolean isExpired(PendingAction action) {
		return !Instant.now(this.clock).isBefore(action.expiresAt());
	}

	private static String newActionId() {
		byte[] bytes = new byte[24];
		secureRandom.nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

	private static void validateActionId(String actionId) {
		if (actionId == null || !actionId.matches("^[a-f0-9]{48}$")) {
			throw new ToolException(HttpStatus.BAD_REQUEST, "Invalid pending action", "Pending action ID is invalid.");
		}
	}

}

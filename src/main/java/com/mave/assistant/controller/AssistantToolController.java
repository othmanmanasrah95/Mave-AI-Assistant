package com.mave.assistant.controller;

import com.mave.assistant.assistant.DefaultAssistantService;
import com.mave.assistant.dto.ActionExecutionResponse;
import com.mave.assistant.dto.ActionRejectionResponse;
import com.mave.assistant.dto.AssistantToolsHealthResponse;
import com.mave.assistant.dto.AssistantToolsResponse;
import com.mave.assistant.dto.PendingActionResponse;
import com.mave.assistant.tool.AssistantToolRegistry;
import com.mave.assistant.tool.ConfirmableAssistantAction;
import com.mave.assistant.tool.ToolException;
import com.mave.assistant.tool.ToolExecutionResult;
import com.mave.assistant.tool.audit.ToolAuditStatus;
import com.mave.assistant.tool.audit.ToolAuditStore;
import com.mave.assistant.tool.pending.PendingAction;
import com.mave.assistant.tool.pending.PendingActionStatus;
import com.mave.assistant.tool.pending.PendingActionStore;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class AssistantToolController {

	private final AssistantToolRegistry registry;

	private final PendingActionStore pendingActionStore;

	private final ToolAuditStore auditStore;

	private final Clock clock;

	public AssistantToolController(AssistantToolRegistry registry, PendingActionStore pendingActionStore,
			ToolAuditStore auditStore, Clock clock) {
		this.registry = registry;
		this.pendingActionStore = pendingActionStore;
		this.auditStore = auditStore;
		this.clock = clock;
	}

	@GetMapping("/tools")
	public AssistantToolsResponse tools() {
		return new AssistantToolsResponse(this.registry.toolsEnabled(), this.registry.listEnabledTools()
			.stream()
			.map(tool -> new AssistantToolsResponse.ToolMetadataResponse(tool.id(), tool.name(), tool.risk().name(),
					tool.confirmationRequired()))
			.toList(), Instant.now(this.clock));
	}

	@GetMapping("/tools/health")
	public AssistantToolsHealthResponse health() {
		return new AssistantToolsHealthResponse(this.registry.toolsEnabled() ? "UP" : "DOWN",
				this.registry.toolsEnabled(), this.registry.listEnabledTools().size(), this.registry.readOnlyTools().size(),
				this.registry.actionTools().size(), this.pendingActionStore.pendingCount(), Instant.now(this.clock));
	}

	@GetMapping("/actions/{actionId}")
	public PendingActionResponse action(@PathVariable String actionId) {
		PendingAction action = this.pendingActionStore.find(actionId)
			.orElseThrow(() -> new ToolException(HttpStatus.NOT_FOUND, "Pending action not found",
					"Pending action was not found."));
		if (action.status() == PendingActionStatus.EXPIRED) {
			throw new ToolException(HttpStatus.GONE, "Pending action expired", "Pending action has expired.");
		}
		return DefaultAssistantService.toPendingActionResponse(action);
	}

	@PostMapping("/actions/{actionId}/confirm")
	public ActionExecutionResponse confirm(@PathVariable String actionId) {
		if (!this.registry.toolsEnabled()) {
			throw new ToolException(HttpStatus.FORBIDDEN, "Tools disabled", "Mave tools are disabled.");
		}
		PendingAction confirmed = this.pendingActionStore.confirm(actionId);
		this.auditStore.record(confirmed.requestId(), confirmed.conversationId(), confirmed.toolId(),
				ToolAuditStatus.CONFIRMED, confirmed.summary());
		ConfirmableAssistantAction<?> action = this.registry.findAction(confirmed.toolId())
			.orElseThrow(() -> new ToolException(HttpStatus.NOT_FOUND, "Unknown tool", "Tool was not found."));
		ToolExecutionResult result = action.executeConfirmed(confirmed);
		PendingAction finalAction = result.success() ? this.pendingActionStore.markExecuted(actionId)
				: this.pendingActionStore.markFailed(actionId);
		this.auditStore.record(finalAction.requestId(), finalAction.conversationId(), finalAction.toolId(),
				result.success() ? ToolAuditStatus.EXECUTED : ToolAuditStatus.FAILED, result.message());
		return new ActionExecutionResponse(finalAction.id(), finalAction.status().name(), finalAction.toolId(),
				result.message(), result.executedAt());
	}

	@PostMapping("/actions/{actionId}/reject")
	public ActionRejectionResponse reject(@PathVariable String actionId) {
		if (!this.registry.toolsEnabled()) {
			throw new ToolException(HttpStatus.FORBIDDEN, "Tools disabled", "Mave tools are disabled.");
		}
		PendingAction rejected = this.pendingActionStore.reject(actionId);
		this.auditStore.record(rejected.requestId(), rejected.conversationId(), rejected.toolId(), ToolAuditStatus.REJECTED,
				rejected.summary());
		return new ActionRejectionResponse(rejected.id(), rejected.status().name(), "The action was cancelled.",
				Instant.now(this.clock));
	}

}

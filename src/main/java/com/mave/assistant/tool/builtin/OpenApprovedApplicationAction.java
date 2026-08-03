package com.mave.assistant.tool.builtin;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.AssistantToolDefinition;
import com.mave.assistant.tool.ConfirmableAssistantAction;
import com.mave.assistant.tool.ToolException;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.ToolExecutionResult;
import com.mave.assistant.tool.ToolRisk;
import com.mave.assistant.tool.application.ApplicationLaunchResult;
import com.mave.assistant.tool.application.ApprovedApplication;
import com.mave.assistant.tool.application.ApprovedApplicationCatalog;
import com.mave.assistant.tool.application.ApprovedApplicationLauncher;
import com.mave.assistant.tool.audit.ToolAuditStatus;
import com.mave.assistant.tool.audit.ToolAuditStore;
import com.mave.assistant.tool.pending.PendingAction;
import com.mave.assistant.tool.pending.PendingActionStore;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OpenApprovedApplicationAction implements ConfirmableAssistantAction<OpenApplicationInput> {

	private final AssistantProperties properties;

	private final ApprovedApplicationCatalog catalog;

	private final PendingActionStore pendingActionStore;

	private final ApprovedApplicationLauncher launcher;

	private final ToolAuditStore auditStore;

	private final Clock clock;

	public OpenApprovedApplicationAction(AssistantProperties properties, ApprovedApplicationCatalog catalog,
			PendingActionStore pendingActionStore, ApprovedApplicationLauncher launcher, ToolAuditStore auditStore,
			Clock clock) {
		this.properties = properties;
		this.catalog = catalog;
		this.pendingActionStore = pendingActionStore;
		this.launcher = launcher;
		this.auditStore = auditStore;
		this.clock = clock;
	}

	@Override
	public AssistantToolDefinition definition() {
		return new AssistantToolDefinition("applications.request-open", "applications_request_open",
				"Open approved application",
				"Create a pending action to open one configured approved application after explicit user confirmation.",
				ToolRisk.LOW_RISK_ACTION,
				this.properties.getTools().isEnabled() && this.properties.getTools().getApplications().isEnabled(),
				true);
	}

	@Override
	public Class<OpenApplicationInput> inputType() {
		return OpenApplicationInput.class;
	}

	@Override
	public PendingAction createPendingAction(OpenApplicationInput input, ToolExecutionContext context) {
		String applicationId = validateApplicationId(input == null ? null : input.applicationId());
		if (this.pendingActionStore.findLatestPendingForRequest(context.requestId()).isPresent()) {
			throw new ToolException(HttpStatus.CONFLICT, "Action proposal limit reached",
					"Only one pending action can be created per response.");
		}
		ApprovedApplication application = this.catalog.find(applicationId)
			.orElseThrow(() -> new ToolException(HttpStatus.BAD_REQUEST, "Invalid application",
					"Application is not approved."));
		String summary = "Open " + application.displayName() + " on this computer.";
		PendingAction pending = this.pendingActionStore.create(definition().id(), "Open " + application.displayName(),
				summary, Map.of("applicationId", application.id(), "displayName", application.displayName()),
				context.conversationId(), context.requestId());
		this.auditStore.record(context.requestId(), context.conversationId(), definition().id(),
				ToolAuditStatus.CONFIRMATION_REQUIRED, summary);
		return pending;
	}

	@Override
	public ToolExecutionResult executeConfirmed(PendingAction pendingAction) {
		Object applicationId = pendingAction.safeParameters().get("applicationId");
		if (!(applicationId instanceof String id)) {
			return new ToolExecutionResult(false, "Approved application could not be opened.", Instant.now(this.clock));
		}
		ApplicationLaunchResult result = this.launcher.launch(id);
		return new ToolExecutionResult(result.success(), result.message(), Instant.now(this.clock));
	}

	private static String validateApplicationId(String applicationId) {
		if (!StringUtils.hasText(applicationId)) {
			throw new ToolException(HttpStatus.BAD_REQUEST, "Invalid application", "Application ID is required.");
		}
		String trimmed = applicationId.trim().toLowerCase(java.util.Locale.ROOT);
		if (trimmed.length() > 64 || !trimmed.matches("^[a-z0-9][a-z0-9_-]{1,63}$")) {
			throw new ToolException(HttpStatus.BAD_REQUEST, "Invalid application", "Application ID is invalid.");
		}
		return trimmed;
	}

}

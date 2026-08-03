package com.mave.assistant.tool.builtin;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.AssistantTool;
import com.mave.assistant.tool.AssistantToolDefinition;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.ToolRisk;
import com.mave.assistant.tool.application.ApprovedApplicationCatalog;
import org.springframework.stereotype.Component;

@Component
public class ListApprovedApplicationsTool
		implements AssistantTool<ListApprovedApplicationsInput, ListApprovedApplicationsResult> {

	private final AssistantProperties properties;

	private final ApprovedApplicationCatalog catalog;

	public ListApprovedApplicationsTool(AssistantProperties properties, ApprovedApplicationCatalog catalog) {
		this.properties = properties;
		this.catalog = catalog;
	}

	@Override
	public AssistantToolDefinition definition() {
		return new AssistantToolDefinition("applications.list-approved", "applications_list_approved",
				"List approved applications", "Return approved application IDs and display names without commands.",
				ToolRisk.READ_ONLY,
				this.properties.getTools().isEnabled() && this.properties.getTools().getApplications().isEnabled(),
				false);
	}

	@Override
	public Class<ListApprovedApplicationsInput> inputType() {
		return ListApprovedApplicationsInput.class;
	}

	@Override
	public ListApprovedApplicationsResult execute(ListApprovedApplicationsInput input, ToolExecutionContext context) {
		return new ListApprovedApplicationsResult(this.catalog.listApproved()
			.stream()
			.map(app -> new ListApprovedApplicationsResult.ApplicationInfo(app.id(), app.displayName()))
			.toList());
	}

}

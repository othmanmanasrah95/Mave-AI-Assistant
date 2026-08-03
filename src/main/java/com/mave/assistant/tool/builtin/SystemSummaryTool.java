package com.mave.assistant.tool.builtin;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.AssistantTool;
import com.mave.assistant.tool.AssistantToolDefinition;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.ToolRisk;
import java.lang.management.ManagementFactory;
import java.time.Clock;
import org.springframework.boot.info.BuildProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
public class SystemSummaryTool implements AssistantTool<SystemSummaryInput, SystemSummaryResult> {

	private final AssistantProperties properties;

	private final Clock clock;

	private final ObjectProvider<BuildProperties> buildProperties;

	public SystemSummaryTool(AssistantProperties properties, Clock clock, ObjectProvider<BuildProperties> buildProperties) {
		this.properties = properties;
		this.clock = clock;
		this.buildProperties = buildProperties;
	}

	@Override
	public AssistantToolDefinition definition() {
		return new AssistantToolDefinition("system.summary", "system_summary", "Safe system summary",
				"Return non-sensitive OS, Java, processor, memory, uptime, and application version details.",
				ToolRisk.READ_ONLY, this.properties.getTools().isEnabled()
						&& this.properties.getTools().getSystem().isSummaryEnabled(),
				false);
	}

	@Override
	public Class<SystemSummaryInput> inputType() {
		return SystemSummaryInput.class;
	}

	@Override
	public SystemSummaryResult execute(SystemSummaryInput input, ToolExecutionContext context) {
		Runtime runtime = Runtime.getRuntime();
		long uptimeSeconds = Math.max(0,
				(this.clock.millis() - ManagementFactory.getRuntimeMXBean().getStartTime()) / 1000);
		BuildProperties build = this.buildProperties.getIfAvailable();
		return new SystemSummaryResult(System.getProperty("os.name"), System.getProperty("os.version"),
				System.getProperty("os.arch"), System.getProperty("java.version"), runtime.availableProcessors(),
				runtime.maxMemory(), runtime.totalMemory(), runtime.freeMemory(), uptimeSeconds,
				build == null ? null : build.getVersion());
	}

}

package com.mave.assistant.tool.builtin;

import static org.assertj.core.api.Assertions.assertThat;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.application.ConfiguredApprovedApplicationCatalog;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ListApprovedApplicationsToolTest {

	@Test
	void returnsOnlyIdsAndDisplayNames() {
		AssistantProperties properties = new AssistantProperties();
		ListApprovedApplicationsTool tool = new ListApprovedApplicationsTool(properties,
				new ConfiguredApprovedApplicationCatalog(properties));

		ListApprovedApplicationsResult result = tool.execute(new ListApprovedApplicationsInput(),
				new ToolExecutionContext("conversation-1", "request-1", "ollama", Instant.now()));

		assertThat(result.applications()).extracting(ListApprovedApplicationsResult.ApplicationInfo::id)
			.containsExactly("calculator", "notepad");
		assertThat(result.toString()).doesNotContain("calc.exe").doesNotContain("notepad.exe");
	}

}

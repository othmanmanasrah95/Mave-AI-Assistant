package com.mave.assistant.tool.builtin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.ToolException;
import com.mave.assistant.tool.ToolExecutionContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class CurrentDateTimeToolTest {

	private final AssistantProperties properties = new AssistantProperties();

	private final Clock clock = Clock.fixed(Instant.parse("2026-08-03T15:30:00Z"), ZoneId.of("UTC"));

	@Test
	void usesConfiguredDefaultTimeZoneWhenAbsent() {
		this.properties.getTools().setDefaultTimeZone("Asia/Hebron");
		CurrentDateTimeTool tool = new CurrentDateTimeTool(this.properties, this.clock);

		CurrentDateTimeResult result = tool.execute(new CurrentDateTimeInput(null), context());

		assertThat(result.date()).isEqualTo("2026-08-03");
		assertThat(result.time()).isEqualTo("18:30:00");
		assertThat(result.timeZone()).isEqualTo("Asia/Hebron");
		assertThat(result.dayOfWeek()).isEqualTo("MONDAY");
	}

	@Test
	void supportsUtc() {
		CurrentDateTimeTool tool = new CurrentDateTimeTool(this.properties, this.clock);

		CurrentDateTimeResult result = tool.execute(new CurrentDateTimeInput("UTC"), context());

		assertThat(result.time()).isEqualTo("15:30:00");
		assertThat(result.timeZone()).isEqualTo("UTC");
	}

	@Test
	void rejectsInvalidTimeZone() {
		CurrentDateTimeTool tool = new CurrentDateTimeTool(this.properties, this.clock);

		assertThatThrownBy(() -> tool.execute(new CurrentDateTimeInput("not/a-zone"), context()))
			.isInstanceOf(ToolException.class)
			.hasMessage("Time zone is invalid.");
	}

	private static ToolExecutionContext context() {
		return new ToolExecutionContext("conversation-1", "request-1", "ollama", Instant.parse("2026-08-03T15:30:00Z"));
	}

}

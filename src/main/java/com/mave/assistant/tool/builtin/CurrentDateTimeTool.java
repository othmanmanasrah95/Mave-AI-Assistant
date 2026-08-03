package com.mave.assistant.tool.builtin;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.AssistantTool;
import com.mave.assistant.tool.AssistantToolDefinition;
import com.mave.assistant.tool.ToolException;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.ToolRisk;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class CurrentDateTimeTool implements AssistantTool<CurrentDateTimeInput, CurrentDateTimeResult> {

	private final AssistantProperties properties;

	private final Clock clock;

	public CurrentDateTimeTool(AssistantProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public AssistantToolDefinition definition() {
		return new AssistantToolDefinition("datetime.current", "datetime_current", "Current date and time",
				"Return the current date and time for an optional IANA time-zone ID.", ToolRisk.READ_ONLY,
				this.properties.getTools().isEnabled(), false);
	}

	@Override
	public Class<CurrentDateTimeInput> inputType() {
		return CurrentDateTimeInput.class;
	}

	@Override
	public CurrentDateTimeResult execute(CurrentDateTimeInput input, ToolExecutionContext context) {
		String requestedZone = input == null ? null : input.timeZone();
		ZoneId zone = resolveZone(requestedZone);
		LocalDateTime now = LocalDateTime.ofInstant(this.clock.instant(), zone);
		return new CurrentDateTimeResult(now.toLocalDate().toString(),
				now.toLocalTime().withNano(0).format(DateTimeFormatter.ISO_LOCAL_TIME), zone.getId(),
				now.getDayOfWeek().name());
	}

	private ZoneId resolveZone(String requestedZone) {
		String zone = StringUtils.hasText(requestedZone) ? requestedZone.trim()
				: this.properties.getTools().getDefaultTimeZone();
		if (zone.length() > 64 || zone.chars().anyMatch(Character::isISOControl)) {
			throw new ToolException(HttpStatus.BAD_REQUEST, "Invalid time zone", "Time zone is invalid.");
		}
		try {
			return ZoneId.of(zone);
		}
		catch (Exception ex) {
			throw new ToolException(HttpStatus.BAD_REQUEST, "Invalid time zone", "Time zone is invalid.");
		}
	}

}

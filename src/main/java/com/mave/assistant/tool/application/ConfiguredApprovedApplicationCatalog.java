package com.mave.assistant.tool.application;

import com.mave.assistant.config.AssistantProperties;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ConfiguredApprovedApplicationCatalog implements ApprovedApplicationCatalog {

	private static final Logger logger = LoggerFactory.getLogger(ConfiguredApprovedApplicationCatalog.class);

	private static final String SAFE_ID_PATTERN = "^[a-z0-9][a-z0-9_-]{1,63}$";

	private final List<ApprovedApplication> applications;

	public ConfiguredApprovedApplicationCatalog(AssistantProperties properties) {
		this.applications = loadApplications(properties);
	}

	@Override
	public List<ApprovedApplication> listApproved() {
		return this.applications;
	}

	@Override
	public Optional<ApprovedApplication> find(String applicationId) {
		if (!StringUtils.hasText(applicationId)) {
			return Optional.empty();
		}
		String normalized = applicationId.trim().toLowerCase(Locale.ROOT);
		return this.applications.stream().filter(application -> application.id().equals(normalized)).findFirst();
	}

	private static List<ApprovedApplication> loadApplications(AssistantProperties properties) {
		if (!properties.getTools().getApplications().isEnabled()) {
			return List.of();
		}
		return properties.getTools()
			.getApplications()
			.getAllowed()
			.entrySet()
			.stream()
			.map(ConfiguredApprovedApplicationCatalog::toApplicationOrNull)
			.filter(java.util.Objects::nonNull)
			.sorted(Comparator.comparing(ApprovedApplication::id))
			.toList();
	}

	private static ApprovedApplication toApplicationOrNull(
			Map.Entry<String, AssistantProperties.AllowedApplication> entry) {
		String id = entry.getKey() == null ? "" : entry.getKey().trim().toLowerCase(Locale.ROOT);
		AssistantProperties.AllowedApplication value = entry.getValue();
		if (!id.matches(SAFE_ID_PATTERN) || value == null || !StringUtils.hasText(value.getDisplayName())
				|| value.getCommand() == null || value.getCommand().isEmpty()
				|| value.getCommand().stream().anyMatch(commandPart -> !isSafeCommandPart(commandPart))) {
			logger.warn("Configured approved application id={} is invalid and will be disabled.", safeIdForLog(id));
			return null;
		}
		return new ApprovedApplication(id, value.getDisplayName().trim(), List.copyOf(value.getCommand()));
	}

	private static boolean isSafeCommandPart(String value) {
		return StringUtils.hasText(value) && value.length() <= 128 && value.chars().noneMatch(Character::isISOControl)
				&& !value.contains("&") && !value.contains("|") && !value.contains(";") && !value.contains(">")
				&& !value.contains("<") && !value.contains("`");
	}

	private static String safeIdForLog(String id) {
		return id == null ? "" : id.replaceAll("[^a-z0-9_-]", "");
	}

}

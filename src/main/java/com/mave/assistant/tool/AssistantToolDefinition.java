package com.mave.assistant.tool;

public record AssistantToolDefinition(String id, String aiName, String name, String description, ToolRisk risk,
		boolean enabled, boolean confirmationRequired) {
}

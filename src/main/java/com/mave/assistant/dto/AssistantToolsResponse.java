package com.mave.assistant.dto;

import java.time.Instant;
import java.util.List;

public record AssistantToolsResponse(boolean enabled, List<ToolMetadataResponse> tools, Instant timestamp) {

	public record ToolMetadataResponse(String id, String name, String risk, boolean confirmationRequired) {
	}

}

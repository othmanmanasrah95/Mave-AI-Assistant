package com.mave.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantRequest(
		@NotBlank(message = "message must not be blank") @Size(max = 10000,
				message = "message must not exceed 10000 characters") String message,
		String conversationId) {
}

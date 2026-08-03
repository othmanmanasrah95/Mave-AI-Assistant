package com.mave.assistant.dto;

import java.time.Instant;

public record ActionRejectionResponse(String actionId, String status, String message, Instant timestamp) {
}

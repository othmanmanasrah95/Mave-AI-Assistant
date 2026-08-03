package com.mave.assistant.tool;

import java.time.Instant;

public record ToolExecutionResult(boolean success, String message, Instant executedAt) {
}

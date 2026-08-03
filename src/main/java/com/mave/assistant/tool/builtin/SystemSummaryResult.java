package com.mave.assistant.tool.builtin;

public record SystemSummaryResult(String operatingSystem, String operatingSystemVersion, String architecture,
		String javaVersion, int availableProcessors, long maxMemoryBytes, long totalMemoryBytes, long freeMemoryBytes,
		long applicationUptimeSeconds, String applicationVersion) {
}

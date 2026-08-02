package com.mave.assistant.dto;

public record VoiceTimingsResponse(long transcriptionMs, long aiMs, long synthesisMs, long totalMs) {
}

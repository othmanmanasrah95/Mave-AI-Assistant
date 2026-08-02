package com.mave.assistant.dto;

import java.time.Instant;

public record VoicePipelineHealthResponse(String status, String assistant, boolean voicePipelineEnabled,
		StageHealth transcription, StageHealth ai, StageHealth speech, boolean ready, Instant timestamp) {

	public record StageHealth(String provider, boolean available) {
	}

}

package com.mave.assistant.tool.builtin;

public record MaveStatusResult(String backend, StageStatus aiProvider, StageStatus whisper, StageStatus piper,
		StageStatus voicePipeline) {

	public record StageStatus(String name, boolean available) {
	}

}

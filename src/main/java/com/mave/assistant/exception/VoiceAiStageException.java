package com.mave.assistant.exception;

import com.mave.assistant.voice.VoicePipelineStage;
import org.springframework.http.HttpStatus;

public class VoiceAiStageException extends VoicePipelineException {

	public VoiceAiStageException(HttpStatus status, String error, String message, Throwable cause) {
		super(VoicePipelineStage.AI, status, error, message, cause);
	}

	public VoiceAiStageException(HttpStatus status, String error, String message) {
		super(VoicePipelineStage.AI, status, error, message);
	}

}

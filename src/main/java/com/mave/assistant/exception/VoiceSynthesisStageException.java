package com.mave.assistant.exception;

import com.mave.assistant.voice.VoicePipelineStage;
import org.springframework.http.HttpStatus;

public class VoiceSynthesisStageException extends VoicePipelineException {

	public VoiceSynthesisStageException(HttpStatus status, String error, String message, Throwable cause) {
		super(VoicePipelineStage.SYNTHESIS, status, error, message, cause);
	}

	public VoiceSynthesisStageException(HttpStatus status, String error, String message) {
		super(VoicePipelineStage.SYNTHESIS, status, error, message);
	}

}

package com.mave.assistant.exception;

import com.mave.assistant.voice.VoicePipelineStage;
import org.springframework.http.HttpStatus;

public class VoicePipelineException extends RuntimeException {

	private final VoicePipelineStage stage;

	private final HttpStatus status;

	private final String error;

	public VoicePipelineException(VoicePipelineStage stage, HttpStatus status, String error, String message) {
		super(message);
		this.stage = stage;
		this.status = status;
		this.error = error;
	}

	public VoicePipelineException(VoicePipelineStage stage, HttpStatus status, String error, String message,
			Throwable cause) {
		super(message, cause);
		this.stage = stage;
		this.status = status;
		this.error = error;
	}

	public VoicePipelineStage getStage() {
		return this.stage;
	}

	public HttpStatus getStatus() {
		return this.status;
	}

	public String getError() {
		return this.error;
	}

}

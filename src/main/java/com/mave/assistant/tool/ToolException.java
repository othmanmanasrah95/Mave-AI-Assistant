package com.mave.assistant.tool;

import org.springframework.http.HttpStatus;

public class ToolException extends RuntimeException {

	private final HttpStatus status;

	private final String error;

	public ToolException(HttpStatus status, String error, String message) {
		super(message);
		this.status = status;
		this.error = error;
	}

	public ToolException(HttpStatus status, String error, String message, Throwable cause) {
		super(message, cause);
		this.status = status;
		this.error = error;
	}

	public HttpStatus getStatus() {
		return this.status;
	}

	public String getError() {
		return this.error;
	}

}

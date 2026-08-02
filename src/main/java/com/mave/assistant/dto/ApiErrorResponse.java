package com.mave.assistant.dto;

import java.time.Instant;

public record ApiErrorResponse(Instant timestamp, int status, String error, String message, String path, String stage) {

	public ApiErrorResponse(Instant timestamp, int status, String error, String message, String path) {
		this(timestamp, status, error, message, path, null);
	}

}

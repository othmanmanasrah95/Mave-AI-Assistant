package com.mave.assistant.exception;

public class TranscriptionServiceUnavailableException extends RuntimeException {

	public TranscriptionServiceUnavailableException(String message) {
		super(message);
	}

	public TranscriptionServiceUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}

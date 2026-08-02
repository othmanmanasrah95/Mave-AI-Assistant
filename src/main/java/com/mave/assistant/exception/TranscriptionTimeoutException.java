package com.mave.assistant.exception;

public class TranscriptionTimeoutException extends RuntimeException {

	public TranscriptionTimeoutException(String message) {
		super(message);
	}

	public TranscriptionTimeoutException(String message, Throwable cause) {
		super(message, cause);
	}

}

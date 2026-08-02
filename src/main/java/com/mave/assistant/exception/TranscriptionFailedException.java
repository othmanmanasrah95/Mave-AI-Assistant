package com.mave.assistant.exception;

public class TranscriptionFailedException extends RuntimeException {

	public TranscriptionFailedException(String message) {
		super(message);
	}

	public TranscriptionFailedException(String message, Throwable cause) {
		super(message, cause);
	}

}

package com.mave.assistant.exception;

public class TextToSpeechTimeoutException extends RuntimeException {

	public TextToSpeechTimeoutException(String message) {
		super(message);
	}

	public TextToSpeechTimeoutException(String message, Throwable cause) {
		super(message, cause);
	}

}

package com.mave.assistant.exception;

public class TextToSpeechFailedException extends RuntimeException {

	public TextToSpeechFailedException(String message) {
		super(message);
	}

	public TextToSpeechFailedException(String message, Throwable cause) {
		super(message, cause);
	}

}

package com.mave.assistant.exception;

public class TextToSpeechServiceUnavailableException extends RuntimeException {

	public TextToSpeechServiceUnavailableException(String message) {
		super(message);
	}

	public TextToSpeechServiceUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}

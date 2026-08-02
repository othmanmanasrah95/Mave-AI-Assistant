package com.mave.assistant.exception;

import com.mave.assistant.voice.VoicePipelineStage;
import org.springframework.http.HttpStatus;

public class VoiceTranscriptionStageException extends VoicePipelineException {

	public VoiceTranscriptionStageException(HttpStatus status, String error, String message, Throwable cause) {
		super(VoicePipelineStage.TRANSCRIPTION, status, error, message, cause);
	}

	public VoiceTranscriptionStageException(HttpStatus status, String error, String message) {
		super(VoicePipelineStage.TRANSCRIPTION, status, error, message);
	}

}

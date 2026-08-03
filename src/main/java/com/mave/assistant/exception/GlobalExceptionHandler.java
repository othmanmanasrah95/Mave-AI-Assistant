package com.mave.assistant.exception;

import com.mave.assistant.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		String message = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(this::formatFieldError)
			.collect(Collectors.joining("; "));
		return error(HttpStatus.BAD_REQUEST, "Invalid request", message, request);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
			HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, "Invalid request body", "Request body is missing or invalid.", request);
	}

	@ExceptionHandler({ InvalidAudioFileException.class, UnsupportedAudioFormatException.class,
			MissingServletRequestPartException.class })
	public ResponseEntity<ApiErrorResponse> handleInvalidAudio(Exception ex, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, "Invalid audio request", safeMessage(ex, "Invalid audio upload."),
				request);
	}

	@ExceptionHandler({ InvalidSpeechRequestException.class, UnsupportedVoiceException.class })
	public ResponseEntity<ApiErrorResponse> handleInvalidSpeech(Exception ex, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, "Invalid speech request", safeMessage(ex, "Invalid speech request."),
				request);
	}

	@ExceptionHandler({ AudioFileTooLargeException.class, MaxUploadSizeExceededException.class })
	public ResponseEntity<ApiErrorResponse> handleAudioTooLarge(Exception ex, HttpServletRequest request) {
		return error(HttpStatus.PAYLOAD_TOO_LARGE, "Audio file too large",
				"Audio file exceeds the configured maximum size.", request);
	}

	@ExceptionHandler(InvalidProviderException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidProvider(InvalidProviderException ex,
			HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, "Invalid provider", ex.getMessage(), request);
	}

	@ExceptionHandler(ProviderUnavailableException.class)
	public ResponseEntity<ApiErrorResponse> handleProviderUnavailable(ProviderUnavailableException ex,
			HttpServletRequest request) {
		return error(HttpStatus.SERVICE_UNAVAILABLE, "Provider unavailable", ex.getMessage(), request);
	}

	@ExceptionHandler(AiRequestException.class)
	public ResponseEntity<ApiErrorResponse> handleAiRequest(AiRequestException ex, HttpServletRequest request) {
		return error(HttpStatus.GATEWAY_TIMEOUT, "AI request failed", ex.getMessage(), request);
	}

	@ExceptionHandler(TranscriptionServiceUnavailableException.class)
	public ResponseEntity<ApiErrorResponse> handleTranscriptionUnavailable(TranscriptionServiceUnavailableException ex,
			HttpServletRequest request) {
		return error(HttpStatus.SERVICE_UNAVAILABLE, "Transcription service unavailable", ex.getMessage(), request);
	}

	@ExceptionHandler(TranscriptionTimeoutException.class)
	public ResponseEntity<ApiErrorResponse> handleTranscriptionTimeout(TranscriptionTimeoutException ex,
			HttpServletRequest request) {
		return error(HttpStatus.GATEWAY_TIMEOUT, "Transcription timed out", ex.getMessage(), request);
	}

	@ExceptionHandler(TranscriptionFailedException.class)
	public ResponseEntity<ApiErrorResponse> handleTranscriptionFailed(TranscriptionFailedException ex,
			HttpServletRequest request) {
		return error(HttpStatus.BAD_GATEWAY, "Transcription failed", ex.getMessage(), request);
	}

	@ExceptionHandler(TextToSpeechServiceUnavailableException.class)
	public ResponseEntity<ApiErrorResponse> handleTextToSpeechUnavailable(TextToSpeechServiceUnavailableException ex,
			HttpServletRequest request) {
		return error(HttpStatus.SERVICE_UNAVAILABLE, "Text-to-speech service unavailable", ex.getMessage(), request);
	}

	@ExceptionHandler(TextToSpeechTimeoutException.class)
	public ResponseEntity<ApiErrorResponse> handleTextToSpeechTimeout(TextToSpeechTimeoutException ex,
			HttpServletRequest request) {
		return error(HttpStatus.GATEWAY_TIMEOUT, "Text-to-speech timed out", ex.getMessage(), request);
	}

	@ExceptionHandler(TextToSpeechFailedException.class)
	public ResponseEntity<ApiErrorResponse> handleTextToSpeechFailed(TextToSpeechFailedException ex,
			HttpServletRequest request) {
		return error(HttpStatus.BAD_GATEWAY, "Text-to-speech failed", ex.getMessage(), request);
	}

	@ExceptionHandler(InvalidAiResponseException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidAiResponse(InvalidAiResponseException ex,
			HttpServletRequest request) {
		return error(HttpStatus.BAD_GATEWAY, "AI response invalid", ex.getMessage(), request);
	}

	@ExceptionHandler(VoicePipelineException.class)
	public ResponseEntity<ApiErrorResponse> handleVoicePipeline(VoicePipelineException ex,
			HttpServletRequest request) {
		return error(ex.getStatus(), ex.getError(), ex.getMessage(), request, ex.getStage().name());
	}

	@ExceptionHandler(GeneratedAudioNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleGeneratedAudioNotFound(GeneratedAudioNotFoundException ex,
			HttpServletRequest request) {
		return error(HttpStatus.NOT_FOUND, "Generated audio not found", ex.getMessage(), request);
	}

	@ExceptionHandler(com.mave.assistant.tool.ToolException.class)
	public ResponseEntity<ApiErrorResponse> handleTool(com.mave.assistant.tool.ToolException ex,
			HttpServletRequest request) {
		return error(ex.getStatus(), ex.getError(), ex.getMessage(), request);
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleNoResourceFound(NoResourceFoundException ex,
			HttpServletRequest request) {
		return error(HttpStatus.NOT_FOUND, "Resource not found", "Resource was not found.", request);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
		logger.error("Unexpected application error while handling {}", request.getRequestURI(), ex);
		return error(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", "An unexpected error occurred.",
				request);
	}

	private String formatFieldError(FieldError error) {
		return error.getField() + ": " + error.getDefaultMessage();
	}

	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String error, String message,
			HttpServletRequest request) {
		return error(status, error, message, request, null);
	}

	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String error, String message,
			HttpServletRequest request, String stage) {
		request.removeAttribute(HandlerMapping.PRODUCIBLE_MEDIA_TYPES_ATTRIBUTE);
		return ResponseEntity.status(status)
			.contentType(MediaType.APPLICATION_JSON)
			.body(new ApiErrorResponse(Instant.now(), status.value(), error, message, request.getRequestURI(), stage));
	}

	private String safeMessage(Exception ex, String fallback) {
		return ex.getMessage() != null ? ex.getMessage() : fallback;
	}

}

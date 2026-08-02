package com.mave.assistant.transcription;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.TranscriptionFailedException;
import com.mave.assistant.exception.TranscriptionServiceUnavailableException;
import com.mave.assistant.exception.TranscriptionTimeoutException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class WhisperCppSpeechToTextService implements SpeechToTextService {

	private static final String CRLF = "\r\n";

	private final AssistantProperties properties;

	private final AudioFileValidator validator;

	private final ObjectMapper objectMapper;

	private final HttpClient httpClient;

	public WhisperCppSpeechToTextService(AssistantProperties properties, AudioFileValidator validator) {
		this.properties = properties;
		this.validator = validator;
		this.objectMapper = new ObjectMapper();
		this.httpClient = HttpClient.newBuilder()
			.connectTimeout(properties.getTranscription().getConnectTimeout())
			.build();
	}

	@Override
	public TranscriptionResult transcribe(MultipartFile audioFile, String requestedLanguage) {
		Instant startedAt = Instant.now();
		ValidatedAudioFile validatedAudioFile = this.validator.validate(audioFile);
		String language = this.validator.normalizeLanguage(requestedLanguage);
		String multipartBoundary = boundary();

		HttpRequest request = HttpRequest.newBuilder()
			.uri(endpoint(this.properties.getTranscription().getWhisper().getTranscriptionPath()))
			.timeout(this.properties.getTranscription().getRequestTimeout())
			.header("Accept", "application/json")
			.header("Content-Type", "multipart/form-data; boundary=" + multipartBoundary)
			.POST(multipartBody(validatedAudioFile, language, multipartBoundary))
			.build();

		HttpResponse<String> response = send(request);
		if (response.statusCode() < 200 || response.statusCode() >= 300) {
			throw new TranscriptionFailedException("Local Whisper transcription failed.");
		}

		JsonNode body = parseBody(response.body());
		String transcript = text(body);
		if (!StringUtils.hasText(transcript)) {
			throw new TranscriptionFailedException("Local Whisper returned an empty or malformed transcription.");
		}

		long processingTimeMs = Duration.between(startedAt, Instant.now()).toMillis();
		return new TranscriptionResult(transcript.trim(), detectedLanguage(body), language, durationMs(body),
				processingTimeMs, this.properties.getTranscription().getProvider(), this.properties.getName(),
				Instant.now());
	}

	@Override
	public TranscriptionHealthResult health() {
		boolean reachable = false;
		try {
			HttpRequest request = HttpRequest.newBuilder()
				.uri(endpoint(this.properties.getTranscription().getWhisper().getHealthPath()))
				.timeout(this.properties.getTranscription().getConnectTimeout())
				.GET()
				.build();
			HttpResponse<Void> response = this.httpClient.send(request, HttpResponse.BodyHandlers.discarding());
			reachable = response.statusCode() >= 200 && response.statusCode() < 300;
		}
		catch (Exception ex) {
			reachable = false;
		}

		return new TranscriptionHealthResult(reachable ? "UP" : "DOWN", this.properties.getName(),
				this.properties.getTranscription().getProvider(), reachable,
				this.properties.getTranscription().getWhisper().getBaseUrl(), Instant.now());
	}

	private HttpResponse<String> send(HttpRequest request) {
		try {
			return this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		}
		catch (HttpTimeoutException ex) {
			throw new TranscriptionTimeoutException("Local Whisper transcription timed out.", ex);
		}
		catch (ConnectException ex) {
			throw new TranscriptionServiceUnavailableException("Local Whisper server is not reachable.", ex);
		}
		catch (IOException ex) {
			if (isTimeout(ex)) {
				throw new TranscriptionTimeoutException("Local Whisper transcription timed out.", ex);
			}
			throw new TranscriptionServiceUnavailableException("Local Whisper server is not reachable.", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new TranscriptionFailedException("Local Whisper transcription was interrupted.", ex);
		}
	}

	private HttpRequest.BodyPublisher multipartBody(ValidatedAudioFile audioFile, String language, String boundary) {
		try {
			ByteArrayOutputStream output = new ByteArrayOutputStream();
			writeFilePart(output, boundary, audioFile);
			writeTextPart(output, boundary, "language", language);
			writeTextPart(output, boundary, "response_format", "verbose_json");
			writeTextPart(output, boundary, "temperature", "0.0");
			output.write(("--" + boundary + "--" + CRLF).getBytes(StandardCharsets.UTF_8));
			return HttpRequest.BodyPublishers.ofByteArray(output.toByteArray());
		}
		catch (IOException ex) {
			throw new TranscriptionFailedException("Could not prepare transcription request.", ex);
		}
	}

	private void writeFilePart(ByteArrayOutputStream output, String boundary, ValidatedAudioFile audioFile)
			throws IOException {
		output.write(("--" + boundary + CRLF).getBytes(StandardCharsets.UTF_8));
		output.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + audioFile.safeFilename() + "\""
				+ CRLF).getBytes(StandardCharsets.UTF_8));
		output.write(("Content-Type: " + audioFile.contentType() + CRLF + CRLF).getBytes(StandardCharsets.UTF_8));
		output.write(audioFile.content());
		output.write(CRLF.getBytes(StandardCharsets.UTF_8));
	}

	private void writeTextPart(ByteArrayOutputStream output, String boundary, String name, String value)
			throws IOException {
		output.write(("--" + boundary + CRLF).getBytes(StandardCharsets.UTF_8));
		output.write(("Content-Disposition: form-data; name=\"" + name + "\"" + CRLF + CRLF)
			.getBytes(StandardCharsets.UTF_8));
		output.write(value.getBytes(StandardCharsets.UTF_8));
		output.write(CRLF.getBytes(StandardCharsets.UTF_8));
	}

	private URI endpoint(String path) {
		String baseUrl = this.properties.getTranscription().getWhisper().getBaseUrl();
		String normalizedBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
		String normalizedPath = path.startsWith("/") ? path : "/" + path;
		return URI.create(normalizedBaseUrl + normalizedPath);
	}

	private JsonNode parseBody(String body) {
		try {
			return this.objectMapper.readTree(body);
		}
		catch (Exception ex) {
			throw new TranscriptionFailedException("Local Whisper returned malformed output.", ex);
		}
	}

	private String text(JsonNode body) {
		JsonNode text = body.get("text");
		return text != null && text.isTextual() ? text.asText() : null;
	}

	private Long durationMs(JsonNode body) {
		JsonNode duration = body.get("duration");
		if (duration == null || !duration.isNumber()) {
			return null;
		}
		return Math.round(duration.asDouble() * 1000);
	}

	private String detectedLanguage(JsonNode body) {
		String value = textual(body, "detected_language");
		if (!StringUtils.hasText(value)) {
			value = textual(body, "language");
		}
		if (!StringUtils.hasText(value)) {
			return null;
		}
		return switch (value.trim().toLowerCase(Locale.ROOT)) {
			case "en", "english" -> "en";
			case "ar", "arabic" -> "ar";
			default -> value.trim().toLowerCase(Locale.ROOT);
		};
	}

	private String textual(JsonNode body, String field) {
		JsonNode value = body.get(field);
		return value != null && value.isTextual() ? value.asText() : null;
	}

	private boolean isTimeout(IOException ex) {
		String message = ex.getMessage();
		return message != null && message.toLowerCase(Locale.ROOT).contains("timed out");
	}

	private String boundary() {
		return "mave-" + UUID.randomUUID();
	}

}

package com.mave.assistant.speech;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.TextToSpeechFailedException;
import com.mave.assistant.exception.TextToSpeechServiceUnavailableException;
import com.mave.assistant.exception.TextToSpeechTimeoutException;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class PiperTextToSpeechService implements TextToSpeechService {

	private final AssistantProperties properties;

	private final SpeechTextValidator validator;

	private final ObjectMapper objectMapper;

	private final HttpClient httpClient;

	public PiperTextToSpeechService(AssistantProperties properties, SpeechTextValidator validator) {
		this.properties = properties;
		this.validator = validator;
		this.objectMapper = new ObjectMapper();
		this.httpClient = HttpClient.newBuilder().connectTimeout(properties.getSpeech().getConnectTimeout()).build();
	}

	@Override
	public SpeechSynthesisResult synthesize(SpeechSynthesisRequest request) {
		Instant startedAt = Instant.now();
		validateOutputFormat();
		SpeechTextValidator.ValidatedSpeechRequest validated = this.validator.validate(request);
		byte[] requestBody = requestBody(validated);

		HttpRequest httpRequest = HttpRequest.newBuilder()
			.uri(endpoint(this.properties.getSpeech().getPiper().getSynthesisPath()))
			.timeout(this.properties.getSpeech().getRequestTimeout())
			.header("Accept", "audio/wav")
			.header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
			.POST(HttpRequest.BodyPublishers.ofByteArray(requestBody))
			.build();

		HttpResponse<byte[]> response = sendForAudio(httpRequest);
		if (response.statusCode() < 200 || response.statusCode() >= 300) {
			throw new TextToSpeechFailedException("Local Piper synthesis failed.");
		}

		String contentType = response.headers().firstValue("Content-Type").orElse("application/octet-stream");
		byte[] audio = response.body();
		validateAudio(contentType, audio);

		long processingTimeMs = Duration.between(startedAt, Instant.now()).toMillis();
		return new SpeechSynthesisResult(audio, "audio/wav", validated.voiceForHeader(), validated.speed(),
				processingTimeMs, this.properties.getSpeech().getProvider(), this.properties.getName(), Instant.now());
	}

	@Override
	public SpeechHealthResult health() {
		boolean reachable = false;
		try {
			HttpRequest request = HttpRequest.newBuilder()
				.uri(endpoint(this.properties.getSpeech().getPiper().getHealthPath()))
				.timeout(this.properties.getSpeech().getConnectTimeout())
				.GET()
				.build();
			HttpResponse<Void> response = this.httpClient.send(request, HttpResponse.BodyHandlers.discarding());
			reachable = response.statusCode() >= 200 && response.statusCode() < 300;
		}
		catch (Exception ex) {
			reachable = false;
		}

		return new SpeechHealthResult(reachable ? "UP" : "DOWN", this.properties.getName(),
				this.properties.getSpeech().getProvider(), reachable,
				StringUtils.hasText(this.properties.getSpeech().getPiper().getDefaultVoice()), Instant.now());
	}

	@Override
	public VoiceListResult voices() {
		Map<String, VoiceInfo> voices = new LinkedHashMap<>();
		String defaultVoice = SpeechTextValidator.trimToNull(this.properties.getSpeech().getPiper().getDefaultVoice());
		for (String voice : this.validator.allowedVoices(defaultVoice)) {
			voices.put(voice, new VoiceInfo(voice, null, voice.equals(defaultVoice), false));
		}

		try {
			HttpRequest request = HttpRequest.newBuilder()
				.uri(endpoint(this.properties.getSpeech().getPiper().getVoicesPath()))
				.timeout(this.properties.getSpeech().getConnectTimeout())
				.header("Accept", MediaType.APPLICATION_JSON_VALUE)
				.GET()
				.build();
			HttpResponse<String> response = sendForText(request);
			if (response.statusCode() >= 200 && response.statusCode() < 300 && StringUtils.hasText(response.body())) {
				addServerVoices(voices, defaultVoice, response.body());
			}
		}
		catch (RuntimeException ex) {
			// Voice metadata is best-effort; synthesis and health endpoints carry failure status.
		}

		return new VoiceListResult(this.properties.getSpeech().getProvider(), defaultVoice, new ArrayList<>(voices.values()),
				Instant.now());
	}

	private byte[] requestBody(SpeechTextValidator.ValidatedSpeechRequest request) {
		try {
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("text", request.text());
			if (StringUtils.hasText(request.voice())) {
				body.put("voice", request.voice());
			}
			body.put("length_scale", request.lengthScale());
			return this.objectMapper.writeValueAsBytes(body);
		}
		catch (Exception ex) {
			throw new TextToSpeechFailedException("Could not prepare speech synthesis request.", ex);
		}
	}

	private void validateOutputFormat() {
		String outputFormat = this.properties.getSpeech().getPiper().getOutputFormat();
		if (!"wav".equalsIgnoreCase(outputFormat.trim())) {
			throw new TextToSpeechFailedException("Only WAV output is supported for local Piper synthesis.");
		}
	}

	private HttpResponse<byte[]> sendForAudio(HttpRequest request) {
		try {
			return this.httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
		}
		catch (HttpTimeoutException ex) {
			throw new TextToSpeechTimeoutException("Local Piper synthesis timed out.", ex);
		}
		catch (ConnectException ex) {
			throw new TextToSpeechServiceUnavailableException("Local Piper server is not reachable.", ex);
		}
		catch (IOException ex) {
			if (isTimeout(ex)) {
				throw new TextToSpeechTimeoutException("Local Piper synthesis timed out.", ex);
			}
			throw new TextToSpeechServiceUnavailableException("Local Piper server is not reachable.", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new TextToSpeechFailedException("Local Piper synthesis was interrupted.", ex);
		}
	}

	private HttpResponse<String> sendForText(HttpRequest request) {
		try {
			return this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		}
		catch (HttpTimeoutException ex) {
			throw new TextToSpeechTimeoutException("Local Piper request timed out.", ex);
		}
		catch (ConnectException ex) {
			throw new TextToSpeechServiceUnavailableException("Local Piper server is not reachable.", ex);
		}
		catch (IOException ex) {
			if (isTimeout(ex)) {
				throw new TextToSpeechTimeoutException("Local Piper request timed out.", ex);
			}
			throw new TextToSpeechServiceUnavailableException("Local Piper server is not reachable.", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new TextToSpeechFailedException("Local Piper request was interrupted.", ex);
		}
	}

	private void validateAudio(String contentType, byte[] audio) {
		if (audio == null || audio.length < 12) {
			throw new TextToSpeechFailedException("Local Piper returned empty or malformed audio.");
		}
		if (!hasWavSignature(audio)) {
			throw new TextToSpeechFailedException("Local Piper returned malformed WAV audio.");
		}
		if (!isWavContentType(contentType) && !isOctetStreamContentType(contentType)
				&& !isMislabelledPiperWavContentType(contentType)) {
			throw new TextToSpeechFailedException("Local Piper returned an unsupported audio content type.");
		}
	}

	private boolean isWavContentType(String contentType) {
		if (!StringUtils.hasText(contentType)) {
			return false;
		}
		String normalized = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
		return normalized.equals("audio/wav") || normalized.equals("audio/x-wav") || normalized.equals("audio/wave")
				|| normalized.equals("audio/vnd.wave");
	}

	private boolean isOctetStreamContentType(String contentType) {
		if (!StringUtils.hasText(contentType)) {
			return false;
		}
		String normalized = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
		return normalized.equals("application/octet-stream");
	}

	private boolean isMislabelledPiperWavContentType(String contentType) {
		if (!StringUtils.hasText(contentType)) {
			return false;
		}
		String normalized = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
		return normalized.equals("text/html");
	}

	private boolean hasWavSignature(byte[] audio) {
		return audio[0] == 'R' && audio[1] == 'I' && audio[2] == 'F' && audio[3] == 'F' && audio[8] == 'W'
				&& audio[9] == 'A' && audio[10] == 'V' && audio[11] == 'E';
	}

	private void addServerVoices(Map<String, VoiceInfo> voices, String defaultVoice, String body) {
		try {
			JsonNode root = this.objectMapper.readTree(body);
			if (!root.isObject()) {
				return;
			}
			root.fieldNames().forEachRemaining(voiceId -> {
				VoiceInfo configured = voices.get(voiceId);
				JsonNode voice = root.get(voiceId);
				String language = language(voice);
				boolean selected = voiceId.equals(defaultVoice) || (configured != null && configured.selected());
				voices.put(voiceId, new VoiceInfo(voiceId, language, selected, true));
			});
		}
		catch (Exception ex) {
			// Ignore malformed optional metadata.
		}
	}

	private String language(JsonNode voice) {
		if (voice == null) {
			return null;
		}
		JsonNode language = voice.get("language");
		if (language != null && language.isTextual()) {
			return language.asText();
		}
		JsonNode code = voice.at("/language/code");
		return code.isTextual() ? code.asText() : null;
	}

	private URI endpoint(String path) {
		String baseUrl = this.properties.getSpeech().getPiper().getBaseUrl();
		String normalizedBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
		String normalizedPath = path.startsWith("/") ? path : "/" + path;
		return URI.create(normalizedBaseUrl + normalizedPath);
	}

	private boolean isTimeout(IOException ex) {
		String message = ex.getMessage();
		return message != null && message.toLowerCase(Locale.ROOT).contains("timed out");
	}

}

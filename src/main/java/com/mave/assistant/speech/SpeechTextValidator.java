package com.mave.assistant.speech;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.InvalidSpeechRequestException;
import com.mave.assistant.exception.UnsupportedVoiceException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class SpeechTextValidator {

	private final AssistantProperties properties;

	public SpeechTextValidator(AssistantProperties properties) {
		this.properties = properties;
	}

	public ValidatedSpeechRequest validate(SpeechSynthesisRequest request) {
		if (request == null) {
			throw new InvalidSpeechRequestException("Speech request body is required.");
		}

		String text = normalizeText(request.text());
		String voice = resolveVoice(request.voice());
		double speed = resolveSpeed(request.speed());

		return new ValidatedSpeechRequest(text, voice, speed);
	}

	public String normalizeText(String text) {
		if (text == null) {
			throw new InvalidSpeechRequestException("Speech text is required.");
		}
		String normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim();
		if (!StringUtils.hasText(normalized)) {
			throw new InvalidSpeechRequestException("Speech text must not be blank.");
		}
		if (normalized.length() > this.properties.getSpeech().getMaxTextLength()) {
			throw new InvalidSpeechRequestException("Speech text exceeds the configured maximum length.");
		}
		return normalized;
	}

	public String resolveVoice(String requestedVoice) {
		String defaultVoice = trimToNull(this.properties.getSpeech().getPiper().getDefaultVoice());
		String voice = StringUtils.hasText(requestedVoice) ? requestedVoice.trim() : defaultVoice;
		if (!StringUtils.hasText(voice)) {
			return null;
		}

		Set<String> allowedVoices = allowedVoices(defaultVoice);
		if (!allowedVoices.isEmpty() && !allowedVoices.contains(voice)) {
			throw new UnsupportedVoiceException("Requested voice is not configured for Mave.");
		}
		if (allowedVoices.isEmpty() && StringUtils.hasText(requestedVoice)) {
			throw new UnsupportedVoiceException("Requested voice is not configured for Mave.");
		}
		return voice;
	}

	public double resolveSpeed(Double requestedSpeed) {
		double speed = requestedSpeed != null ? requestedSpeed : this.properties.getSpeech().getPiper().getDefaultSpeed();
		if (!Double.isFinite(speed)) {
			throw new InvalidSpeechRequestException("Speech speed must be a finite number.");
		}
		if (speed < this.properties.getSpeech().getMinSpeed() || speed > this.properties.getSpeech().getMaxSpeed()) {
			throw new InvalidSpeechRequestException("Speech speed must be between "
					+ this.properties.getSpeech().getMinSpeed() + " and " + this.properties.getSpeech().getMaxSpeed()
					+ ".");
		}
		return speed;
	}

	public Set<String> allowedVoices(String defaultVoice) {
		Set<String> voices = new LinkedHashSet<>();
		if (StringUtils.hasText(defaultVoice)) {
			voices.add(defaultVoice.trim());
		}
		for (String voice : this.properties.getSpeech().getPiper().getAllowedVoices()) {
			if (StringUtils.hasText(voice)) {
				voices.add(voice.trim());
			}
		}
		return voices;
	}

	public static String trimToNull(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		return value.trim();
	}

	public record ValidatedSpeechRequest(String text, String voice, double speed) {

		public double lengthScale() {
			return 1.0 / this.speed;
		}

		public String voiceForHeader() {
			return this.voice != null ? this.voice : "server-default";
		}

	}

}

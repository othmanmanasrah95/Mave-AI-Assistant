package com.mave.assistant.transcription;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.AudioFileTooLargeException;
import com.mave.assistant.exception.InvalidAudioFileException;
import com.mave.assistant.exception.UnsupportedAudioFormatException;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Component
public class AudioFileValidator {

	private final AssistantProperties properties;

	public AudioFileValidator(AssistantProperties properties) {
		this.properties = properties;
	}

	public ValidatedAudioFile validate(MultipartFile audioFile) {
		if (audioFile == null) {
			throw new InvalidAudioFileException("Audio file is required.");
		}
		if (audioFile.isEmpty()) {
			throw new InvalidAudioFileException("Audio file must not be empty.");
		}
		long maxBytes = this.properties.getTranscription().getMaxFileSize().toBytes();
		if (audioFile.getSize() > maxBytes) {
			throw new AudioFileTooLargeException("Audio file exceeds the configured maximum size.");
		}

		String extension = extension(audioFile.getOriginalFilename());
		if (!allowed(this.properties.getTranscription().getAllowedExtensions(), extension)) {
			throw new UnsupportedAudioFormatException("Unsupported audio file extension.");
		}

		String contentType = audioFile.getContentType();
		String normalizedContentType = normalizeMimeType(contentType);
		if (StringUtils.hasText(normalizedContentType)
				&& !allowed(this.properties.getTranscription().getAllowedMimeTypes(), normalizedContentType)) {
			throw new UnsupportedAudioFormatException("Unsupported audio MIME type.");
		}

		byte[] content;
		try {
			content = audioFile.getBytes();
		}
		catch (IOException ex) {
			throw new InvalidAudioFileException("Audio file could not be read.");
		}

		if (!hasExpectedSignature(extension, content)) {
			throw new InvalidAudioFileException("Audio file content does not match a supported audio signature.");
		}

		return new ValidatedAudioFile("upload." + extension, extension,
				StringUtils.hasText(normalizedContentType) ? normalizedContentType : "application/octet-stream", content);
	}

	public String normalizeLanguage(String requestedLanguage) {
		String language = StringUtils.hasText(requestedLanguage)
				? requestedLanguage.trim().toLowerCase(Locale.ROOT)
				: this.properties.getTranscription().getWhisper().getDefaultLanguage().trim().toLowerCase(Locale.ROOT);
		if (!allowed(this.properties.getTranscription().getAllowedLanguages(), language)) {
			throw new InvalidAudioFileException("Unsupported transcription language.");
		}
		return language;
	}

	private boolean allowed(Iterable<String> allowedValues, String candidate) {
		if (!StringUtils.hasText(candidate)) {
			return false;
		}
		String normalized = candidate.trim().toLowerCase(Locale.ROOT);
		for (String allowedValue : allowedValues) {
			if (normalized.equals(allowedValue.trim().toLowerCase(Locale.ROOT))) {
				return true;
			}
		}
		return false;
	}

	private String normalizeMimeType(String contentType) {
		if (!StringUtils.hasText(contentType)) {
			return contentType;
		}
		String normalized = contentType.trim().toLowerCase(Locale.ROOT);
		int parameterStart = normalized.indexOf(';');
		if (parameterStart >= 0) {
			normalized = normalized.substring(0, parameterStart).trim();
		}
		return normalized;
	}

	private String extension(String originalFilename) {
		String filename = StringUtils.hasText(originalFilename) ? StringUtils.getFilename(originalFilename) : "";
		int dot = filename.lastIndexOf('.');
		if (dot < 0 || dot == filename.length() - 1) {
			throw new UnsupportedAudioFormatException("Audio file extension is required.");
		}
		return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
	}

	private boolean hasExpectedSignature(String extension, byte[] content) {
		if (content.length < 4) {
			return false;
		}
		return switch (extension) {
			case "wav" -> startsWith(content, "RIFF".getBytes()) && content.length >= 12
					&& content[8] == 'W' && content[9] == 'A' && content[10] == 'V' && content[11] == 'E';
			case "mp3" -> startsWith(content, "ID3".getBytes()) || ((content[0] & 0xFF) == 0xFF
					&& (content[1] & 0xE0) == 0xE0);
			case "flac" -> startsWith(content, "fLaC".getBytes());
			case "ogg" -> startsWith(content, "OggS".getBytes());
			case "webm" -> content.length >= 4 && (content[0] & 0xFF) == 0x1A && (content[1] & 0xFF) == 0x45
					&& (content[2] & 0xFF) == 0xDF && (content[3] & 0xFF) == 0xA3;
			case "m4a" -> content.length >= 12 && content[4] == 'f' && content[5] == 't' && content[6] == 'y'
					&& content[7] == 'p' && Set.of("M4A ", "isom", "mp42", "mp41", "MSNV")
						.contains(new String(content, 8, 4));
			default -> false;
		};
	}

	private boolean startsWith(byte[] content, byte[] signature) {
		if (content.length < signature.length) {
			return false;
		}
		for (int i = 0; i < signature.length; i++) {
			if (content[i] != signature[i]) {
				return false;
			}
		}
		return true;
	}

}

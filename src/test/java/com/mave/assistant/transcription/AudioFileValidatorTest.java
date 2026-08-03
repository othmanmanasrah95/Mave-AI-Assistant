package com.mave.assistant.transcription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.AudioFileTooLargeException;
import com.mave.assistant.exception.InvalidAudioFileException;
import com.mave.assistant.exception.UnsupportedAudioFormatException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

class AudioFileValidatorTest {

	private final AssistantProperties properties = new AssistantProperties();

	private final AudioFileValidator validator = new AudioFileValidator(this.properties);

	@Test
	void validWavIsAccepted() {
		ValidatedAudioFile result = this.validator
			.validate(new MockMultipartFile("audio", "sample.wav", "audio/wav", wav()));

		assertThat(result.safeFilename()).isEqualTo("upload.wav");
		assertThat(result.extension()).isEqualTo("wav");
	}

	@Test
	void configuredExtensionWithValidSignatureIsAccepted() {
		ValidatedAudioFile result = this.validator
			.validate(new MockMultipartFile("audio", "sample.flac", "audio/flac", "fLaCdata".getBytes()));

		assertThat(result.extension()).isEqualTo("flac");
	}

	@Test
	void missingFileIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(null)).isInstanceOf(InvalidAudioFileException.class);
	}

	@Test
	void emptyFileIsRejected() {
		assertThatThrownBy(() -> this.validator
			.validate(new MockMultipartFile("audio", "sample.wav", "audio/wav", new byte[0])))
			.isInstanceOf(InvalidAudioFileException.class);
	}

	@Test
	void oversizedFileIsRejected() {
		this.properties.getTranscription().setMaxFileSize(DataSize.ofBytes(4));

		assertThatThrownBy(() -> this.validator
			.validate(new MockMultipartFile("audio", "sample.wav", "audio/wav", wav())))
			.isInstanceOf(AudioFileTooLargeException.class);
	}

	@Test
	void unsupportedExtensionIsRejected() {
		assertThatThrownBy(() -> this.validator
			.validate(new MockMultipartFile("audio", "sample.txt", "text/plain", "text".getBytes())))
			.isInstanceOf(UnsupportedAudioFormatException.class);
	}

	@Test
	void unsupportedMimeTypeIsRejectedWhenPresent() {
		assertThatThrownBy(() -> this.validator
			.validate(new MockMultipartFile("audio", "sample.wav", "text/plain", wav())))
			.isInstanceOf(UnsupportedAudioFormatException.class);
	}

	@Test
	void mimeTypeParametersAreAcceptedWhenBaseTypeIsAllowed() {
		ValidatedAudioFile result = this.validator.validate(new MockMultipartFile("audio", "sample.webm",
				"audio/webm;codecs=opus", webm()));

		assertThat(result.extension()).isEqualTo("webm");
		assertThat(result.contentType()).isEqualTo("audio/webm");
	}

	@Test
	void invalidLanguageIsRejected() {
		assertThatThrownBy(() -> this.validator.normalizeLanguage("fr")).isInstanceOf(InvalidAudioFileException.class);
	}

	@Test
	void supportedLanguagesAreAccepted() {
		assertThat(this.validator.normalizeLanguage("auto")).isEqualTo("auto");
		assertThat(this.validator.normalizeLanguage("en")).isEqualTo("en");
		assertThat(this.validator.normalizeLanguage("ar")).isEqualTo("ar");
	}

	@Test
	void suspiciousFilenameDoesNotBecomePath() {
		ValidatedAudioFile result = this.validator
			.validate(new MockMultipartFile("audio", "..\\..\\sample.wav", "audio/wav", wav()));

		assertThat(result.safeFilename()).isEqualTo("upload.wav");
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' };
	}

	private byte[] webm() {
		return new byte[] { 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, 0x00 };
	}

}

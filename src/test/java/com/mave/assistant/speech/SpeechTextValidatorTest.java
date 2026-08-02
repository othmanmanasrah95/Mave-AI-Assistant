package com.mave.assistant.speech;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.InvalidSpeechRequestException;
import com.mave.assistant.exception.UnsupportedVoiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SpeechTextValidatorTest {

	private AssistantProperties properties;

	private SpeechTextValidator validator;

	@BeforeEach
	void setUp() {
		this.properties = new AssistantProperties();
		this.properties.getSpeech().setMaxTextLength(10);
		this.properties.getSpeech().getPiper().setDefaultVoice("en_US-lessac-medium");
		this.properties.getSpeech().getPiper().setAllowedVoices(java.util.List.of("en_US-lessac-medium"));
		this.validator = new SpeechTextValidator(this.properties);
	}

	@Test
	void validTextIsAcceptedAndTrimmed() {
		SpeechTextValidator.ValidatedSpeechRequest result = this.validator
			.validate(new SpeechSynthesisRequest(" hello \r\n", null, null));

		assertThat(result.text()).isEqualTo("hello");
		assertThat(result.voice()).isEqualTo("en_US-lessac-medium");
		assertThat(result.speed()).isEqualTo(1.0);
	}

	@Test
	void missingTextIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(new SpeechSynthesisRequest(null, null, null)))
			.isInstanceOf(InvalidSpeechRequestException.class);
	}

	@Test
	void blankTextIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(new SpeechSynthesisRequest("   \n", null, null)))
			.isInstanceOf(InvalidSpeechRequestException.class);
	}

	@Test
	void textAtMaximumLengthIsAccepted() {
		assertThat(this.validator.validate(new SpeechSynthesisRequest("1234567890", null, null)).text())
			.isEqualTo("1234567890");
	}

	@Test
	void textBeyondMaximumLengthIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(new SpeechSynthesisRequest("12345678901", null, null)))
			.isInstanceOf(InvalidSpeechRequestException.class);
	}

	@Test
	void configuredVoiceIsAccepted() {
		assertThat(this.validator.validate(new SpeechSynthesisRequest("hello", "en_US-lessac-medium", null)).voice())
			.isEqualTo("en_US-lessac-medium");
	}

	@Test
	void unknownVoiceIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(new SpeechSynthesisRequest("hello", "bad/voice", null)))
			.isInstanceOf(UnsupportedVoiceException.class);
	}

	@Test
	void validSpeedIsAccepted() {
		assertThat(this.validator.validate(new SpeechSynthesisRequest("hello", null, 1.5)).speed()).isEqualTo(1.5);
	}

	@Test
	void speedBelowMinimumIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(new SpeechSynthesisRequest("hello", null, 0.49)))
			.isInstanceOf(InvalidSpeechRequestException.class);
	}

	@Test
	void speedAboveMaximumIsRejected() {
		assertThatThrownBy(() -> this.validator.validate(new SpeechSynthesisRequest("hello", null, 2.01)))
			.isInstanceOf(InvalidSpeechRequestException.class);
	}

	@Test
	void shellLikeTextRemainsPlainSpeechText() {
		String text = "del *";

		assertThat(this.validator.validate(new SpeechSynthesisRequest(text, null, null)).text()).isEqualTo(text);
	}

}

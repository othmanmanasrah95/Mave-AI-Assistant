package com.mave.assistant.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AssistantPropertiesTest {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(PropertiesConfiguration.class)
		.withPropertyValues("assistant.name=Jarvis", "assistant.ai.provider=anthropic",
				"assistant.ai.request-timeout=15s", "assistant.conversation.max-history-messages=7",
				"assistant.transcription.whisper.base-url=http://127.0.0.1:8081",
				"assistant.transcription.whisper.transcription-path=/inference",
				"assistant.transcription.whisper.health-path=/health",
				"assistant.transcription.whisper.default-language=auto",
				"assistant.speech.piper.base-url=http://127.0.0.1:8082",
				"assistant.speech.piper.synthesis-path=/synthesize", "assistant.speech.piper.health-path=/info",
				"assistant.speech.piper.voices-path=/voices",
				"assistant.speech.piper.default-voice=en_US-lessac-medium",
				"assistant.speech.piper.allowed-voices[0]=en_US-lessac-medium", "assistant.voice.enabled=true",
				"assistant.voice.generated-audio.ttl=5m", "assistant.voice.generated-audio.cleanup-interval=1m",
				"assistant.voice.generated-audio.max-items=100",
				"assistant.voice.generated-audio.max-total-bytes=104857600");

	@Test
	void propertiesBindCorrectly() {
		this.contextRunner.run(context -> {
			AssistantProperties properties = context.getBean(AssistantProperties.class);
			assertThat(properties.getName()).isEqualTo("Jarvis");
			assertThat(properties.getAi().getProvider()).isEqualTo("anthropic");
			assertThat(properties.getAi().getRequestTimeout()).hasSeconds(15);
			assertThat(properties.getConversation().getMaxHistoryMessages()).isEqualTo(7);
			assertThat(properties.getTranscription().getProvider()).isEqualTo("whisper-cpp");
			assertThat(properties.getTranscription().getAllowedLanguages()).containsExactly("auto", "en", "ar");
			assertThat(properties.getTranscription().getWhisper().getTranscriptionPath()).isEqualTo("/inference");
			assertThat(properties.getSpeech().getProvider()).isEqualTo("piper");
			assertThat(properties.getSpeech().getPiper().getBaseUrl()).isEqualTo("http://127.0.0.1:8082");
			assertThat(properties.getSpeech().getPiper().getSynthesisPath()).isEqualTo("/synthesize");
			assertThat(properties.getSpeech().getPiper().getHealthPath()).isEqualTo("/info");
			assertThat(properties.getSpeech().getPiper().getDefaultVoice()).isEqualTo("en_US-lessac-medium");
			assertThat(properties.getSpeech().getPiper().getAllowedVoices()).containsExactly("en_US-lessac-medium");
			VoicePipelineProperties voiceProperties = context.getBean(VoicePipelineProperties.class);
			assertThat(voiceProperties.isEnabled()).isTrue();
			assertThat(voiceProperties.getGeneratedAudio().getTtl()).hasMinutes(5);
			assertThat(voiceProperties.getGeneratedAudio().getCleanupInterval()).hasMinutes(1);
			assertThat(voiceProperties.getGeneratedAudio().getMaxItems()).isEqualTo(100);
			assertThat(voiceProperties.getGeneratedAudio().getMaxTotalBytes()).isEqualTo(104857600L);
		});
	}

	@EnableConfigurationProperties({ AssistantProperties.class, VoicePipelineProperties.class })
	static class PropertiesConfiguration {
	}

}

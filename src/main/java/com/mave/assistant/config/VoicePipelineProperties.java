package com.mave.assistant.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "assistant.voice")
public class VoicePipelineProperties {

	private boolean enabled = true;

	private boolean rejectBlankTranscript = true;

	private boolean rejectBlankAiResponse = true;

	@Valid
	private GeneratedAudio generatedAudio = new GeneratedAudio();

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public boolean isRejectBlankTranscript() {
		return this.rejectBlankTranscript;
	}

	public void setRejectBlankTranscript(boolean rejectBlankTranscript) {
		this.rejectBlankTranscript = rejectBlankTranscript;
	}

	public boolean isRejectBlankAiResponse() {
		return this.rejectBlankAiResponse;
	}

	public void setRejectBlankAiResponse(boolean rejectBlankAiResponse) {
		this.rejectBlankAiResponse = rejectBlankAiResponse;
	}

	public GeneratedAudio getGeneratedAudio() {
		return this.generatedAudio;
	}

	public void setGeneratedAudio(GeneratedAudio generatedAudio) {
		this.generatedAudio = generatedAudio;
	}

	public static class GeneratedAudio {

		@NotNull
		private Duration ttl = Duration.ofMinutes(5);

		@NotNull
		private Duration cleanupInterval = Duration.ofMinutes(1);

		@Min(1)
		private int maxItems = 100;

		@Min(1024)
		private long maxTotalBytes = 104857600L;

		public Duration getTtl() {
			return this.ttl;
		}

		public void setTtl(Duration ttl) {
			this.ttl = ttl;
		}

		public Duration getCleanupInterval() {
			return this.cleanupInterval;
		}

		public void setCleanupInterval(Duration cleanupInterval) {
			this.cleanupInterval = cleanupInterval;
		}

		public int getMaxItems() {
			return this.maxItems;
		}

		public void setMaxItems(int maxItems) {
			this.maxItems = maxItems;
		}

		public long getMaxTotalBytes() {
			return this.maxTotalBytes;
		}

		public void setMaxTotalBytes(long maxTotalBytes) {
			this.maxTotalBytes = maxTotalBytes;
		}

	}

}

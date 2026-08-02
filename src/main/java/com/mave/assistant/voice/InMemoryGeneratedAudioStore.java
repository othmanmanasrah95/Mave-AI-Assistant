package com.mave.assistant.voice;

import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.exception.VoicePipelineException;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class InMemoryGeneratedAudioStore implements GeneratedAudioStore {

	private static final String WAV_CONTENT_TYPE = "audio/wav";

	private final ConcurrentMap<String, GeneratedAudio> audioById = new ConcurrentHashMap<>();

	private final AtomicLong totalBytes = new AtomicLong();

	private final VoicePipelineProperties properties;

	private final Clock clock;

	public InMemoryGeneratedAudioStore(VoicePipelineProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public synchronized GeneratedAudio save(byte[] audio, String contentType, String voice) {
		validate(audio, contentType);
		removeExpired();
		if (audio.length > this.properties.getGeneratedAudio().getMaxTotalBytes()) {
			throw storageFull();
		}
		evictUntilCapacity(audio.length);
		if (this.audioById.size() >= this.properties.getGeneratedAudio().getMaxItems()
				|| this.totalBytes.get() + audio.length > this.properties.getGeneratedAudio().getMaxTotalBytes()) {
			throw storageFull();
		}

		Instant createdAt = Instant.now(this.clock);
		GeneratedAudio generatedAudio = new GeneratedAudio(UUID.randomUUID().toString(), audio.clone(), WAV_CONTENT_TYPE,
				voice, createdAt, createdAt.plus(this.properties.getGeneratedAudio().getTtl()));
		this.audioById.put(generatedAudio.id(), generatedAudio);
		this.totalBytes.addAndGet(generatedAudio.audio().length);
		return generatedAudio;
	}

	@Override
	public Optional<GeneratedAudio> find(String id) {
		if (!isSafeId(id)) {
			return Optional.empty();
		}
		GeneratedAudio generatedAudio = this.audioById.get(id);
		if (generatedAudio == null) {
			return Optional.empty();
		}
		if (isExpired(generatedAudio)) {
			delete(generatedAudio.id());
			return Optional.empty();
		}
		return Optional.of(new GeneratedAudio(generatedAudio.id(), generatedAudio.audio().clone(),
				generatedAudio.contentType(), generatedAudio.voice(), generatedAudio.createdAt(),
				generatedAudio.expiresAt()));
	}

	@Override
	public synchronized void delete(String id) {
		GeneratedAudio removed = this.audioById.remove(id);
		if (removed != null) {
			this.totalBytes.addAndGet(-removed.audio().length);
		}
	}

	@Override
	@Scheduled(fixedDelayString = "${assistant.voice.generated-audio.cleanup-interval:1m}")
	public synchronized int removeExpired() {
		int before = this.audioById.size();
		for (GeneratedAudio generatedAudio : this.audioById.values()) {
			if (isExpired(generatedAudio)) {
				delete(generatedAudio.id());
			}
		}
		return before - this.audioById.size();
	}

	private void validate(byte[] audio, String contentType) {
		if (audio == null || audio.length == 0) {
			throw new VoicePipelineException(VoicePipelineStage.AUDIO_STORAGE, HttpStatus.BAD_GATEWAY,
					"Generated audio storage failed", "Mave generated empty speech audio.");
		}
		if (!WAV_CONTENT_TYPE.equalsIgnoreCase(contentType)) {
			throw new VoicePipelineException(VoicePipelineStage.AUDIO_STORAGE, HttpStatus.BAD_GATEWAY,
					"Generated audio storage failed", "Mave generated speech audio in an unsupported format.");
		}
	}

	private void evictUntilCapacity(long incomingBytes) {
		while (!this.audioById.isEmpty()
				&& (this.audioById.size() >= this.properties.getGeneratedAudio().getMaxItems()
						|| this.totalBytes.get() + incomingBytes > this.properties.getGeneratedAudio().getMaxTotalBytes())) {
			GeneratedAudio oldest = this.audioById.values()
				.stream()
				.min(Comparator.comparing(GeneratedAudio::createdAt))
				.orElse(null);
			if (oldest == null) {
				return;
			}
			delete(oldest.id());
		}
	}

	private boolean isExpired(GeneratedAudio generatedAudio) {
		return !generatedAudio.expiresAt().isAfter(Instant.now(this.clock));
	}

	private boolean isSafeId(String id) {
		return StringUtils.hasText(id) && id.length() <= 80 && id.matches("[A-Za-z0-9._-]+");
	}

	private VoicePipelineException storageFull() {
		return new VoicePipelineException(VoicePipelineStage.AUDIO_STORAGE, HttpStatus.SERVICE_UNAVAILABLE,
				"Generated audio storage unavailable", "Temporary generated-audio storage is full.");
	}

}

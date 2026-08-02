package com.mave.assistant.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.exception.VoicePipelineException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class InMemoryGeneratedAudioStoreTest {

	private final MutableClock clock = new MutableClock();

	@Test
	void savingAudioReturnsUnpredictableIdAndCanBeRetrieved() {
		InMemoryGeneratedAudioStore store = store(5, 1000);

		GeneratedAudio saved = store.save(wav(20), "audio/wav", "voice-1");

		assertThat(saved.id()).isNotBlank();
		assertThat(saved.id()).doesNotContain("voice-1");
		assertThat(store.find(saved.id())).isPresent();
	}

	@Test
	void multipleAudioItemsAreIsolated() {
		InMemoryGeneratedAudioStore store = store(5, 1000);

		GeneratedAudio first = store.save(wav(20), "audio/wav", "a");
		GeneratedAudio second = store.save(wav(30), "audio/wav", "b");

		assertThat(store.find(first.id()).orElseThrow().audio()).hasSize(20);
		assertThat(store.find(second.id()).orElseThrow().audio()).hasSize(30);
	}

	@Test
	void expiredAudioCannotBeRetrievedAndCleanupRemovesIt() {
		InMemoryGeneratedAudioStore store = store(5, 1000);
		GeneratedAudio saved = store.save(wav(20), "audio/wav", "voice");

		this.clock.advance(Duration.ofMinutes(6));

		assertThat(store.find(saved.id())).isEmpty();
		assertThat(store.removeExpired()).isZero();
	}

	@Test
	void maxItemLimitEvictsOldestItem() {
		InMemoryGeneratedAudioStore store = store(1, 1000);
		GeneratedAudio first = store.save(wav(20), "audio/wav", "a");
		this.clock.advance(Duration.ofSeconds(1));

		GeneratedAudio second = store.save(wav(20), "audio/wav", "b");

		assertThat(store.find(first.id())).isEmpty();
		assertThat(store.find(second.id())).isPresent();
	}

	@Test
	void maxByteLimitEvictsOldestItem() {
		InMemoryGeneratedAudioStore store = store(5, 50);
		GeneratedAudio first = store.save(wav(30), "audio/wav", "a");
		this.clock.advance(Duration.ofSeconds(1));

		GeneratedAudio second = store.save(wav(30), "audio/wav", "b");

		assertThat(store.find(first.id())).isEmpty();
		assertThat(store.find(second.id())).isPresent();
	}

	@Test
	void audioLargerThanTotalByteLimitIsRejected() {
		InMemoryGeneratedAudioStore store = store(5, 20);

		assertThatThrownBy(() -> store.save(wav(30), "audio/wav", "voice"))
			.isInstanceOf(VoicePipelineException.class);
	}

	@Test
	void emptyAudioAndUnsupportedContentTypeAreRejected() {
		InMemoryGeneratedAudioStore store = store(5, 1000);

		assertThatThrownBy(() -> store.save(new byte[0], "audio/wav", "voice"))
			.isInstanceOf(VoicePipelineException.class);
		assertThatThrownBy(() -> store.save(wav(20), "audio/mpeg", "voice"))
			.isInstanceOf(VoicePipelineException.class);
	}

	@Test
	void deletingAudioWorks() {
		InMemoryGeneratedAudioStore store = store(5, 1000);
		GeneratedAudio saved = store.save(wav(20), "audio/wav", "voice");

		store.delete(saved.id());

		assertThat(store.find(saved.id())).isEmpty();
	}

	@Test
	void concurrentSavesAndReadsAreThreadSafe() throws Exception {
		InMemoryGeneratedAudioStore store = store(100, 10000);
		Set<String> ids = ConcurrentHashMap.newKeySet();
		var executor = Executors.newFixedThreadPool(8);
		for (int i = 0; i < 25; i++) {
			executor.submit(() -> ids.add(store.save(wav(20), "audio/wav", "voice").id()));
		}
		executor.shutdown();
		assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();

		ids.parallelStream().forEach(id -> assertThat(store.find(id)).isPresent());
		assertThat(ids).hasSize(25);
	}

	private InMemoryGeneratedAudioStore store(int maxItems, long maxBytes) {
		VoicePipelineProperties properties = new VoicePipelineProperties();
		properties.getGeneratedAudio().setTtl(Duration.ofMinutes(5));
		properties.getGeneratedAudio().setMaxItems(maxItems);
		properties.getGeneratedAudio().setMaxTotalBytes(maxBytes);
		return new InMemoryGeneratedAudioStore(properties, this.clock);
	}

	private byte[] wav(int size) {
		byte[] audio = new byte[size];
		audio[0] = 'R';
		audio[1] = 'I';
		audio[2] = 'F';
		audio[3] = 'F';
		audio[8] = 'W';
		audio[9] = 'A';
		audio[10] = 'V';
		audio[11] = 'E';
		return audio;
	}

	private static final class MutableClock extends Clock {

		private Instant instant = Instant.parse("2026-08-03T01:00:00Z");

		@Override
		public ZoneId getZone() {
			return ZoneId.of("UTC");
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return this.instant;
		}

		void advance(Duration duration) {
			this.instant = this.instant.plus(duration);
		}

	}

}

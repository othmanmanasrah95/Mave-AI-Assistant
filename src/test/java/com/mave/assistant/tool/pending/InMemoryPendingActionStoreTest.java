package com.mave.assistant.tool.pending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.ToolException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InMemoryPendingActionStoreTest {

	private final MutableClock clock = new MutableClock(Instant.parse("2026-08-03T15:00:00Z"));

	private final AssistantProperties properties = new AssistantProperties();

	@Test
	void createsUnpredictableActionIdAndRetrievesAction() {
		InMemoryPendingActionStore store = store();

		PendingAction action = create(store);

		assertThat(action.id()).matches("^[a-f0-9]{48}$");
		assertThat(action.id()).isNotEqualTo("conversation-1");
		assertThat(store.find(action.id())).contains(action);
	}

	@Test
	void expiredActionCannotBeConfirmed() {
		this.properties.getTools().getConfirmation().setPendingActionTtl(Duration.ofSeconds(5));
		InMemoryPendingActionStore store = store();
		PendingAction action = create(store);

		this.clock.advance(Duration.ofSeconds(5));

		assertThatThrownBy(() -> store.confirm(action.id())).isInstanceOf(ToolException.class)
			.hasMessageContaining("expired");
	}

	@Test
	void rejectedActionCannotBeConfirmed() {
		InMemoryPendingActionStore store = store();
		PendingAction action = create(store);

		store.reject(action.id());

		assertThatThrownBy(() -> store.confirm(action.id())).isInstanceOf(ToolException.class)
			.hasMessageContaining("no longer waiting");
	}

	@Test
	void executedActionCannotExecuteAgain() {
		InMemoryPendingActionStore store = store();
		PendingAction action = create(store);

		store.confirm(action.id());
		store.markExecuted(action.id());

		assertThatThrownBy(() -> store.markExecuted(action.id())).isInstanceOf(ToolException.class)
			.hasMessageContaining("not confirmed");
	}

	@Test
	void maxPendingActionsIsEnforced() {
		this.properties.getTools().getConfirmation().setMaxPendingActions(1);
		InMemoryPendingActionStore store = store();

		create(store);

		assertThatThrownBy(() -> create(store)).isInstanceOf(ToolException.class)
			.hasMessageContaining("Too many pending actions");
	}

	@Test
	void cleanupExpiresPendingActions() {
		this.properties.getTools().getConfirmation().setPendingActionTtl(Duration.ofSeconds(1));
		InMemoryPendingActionStore store = store();
		PendingAction action = create(store);

		this.clock.advance(Duration.ofSeconds(2));

		assertThat(store.removeExpired()).isEqualTo(1);
		assertThat(store.find(action.id()).orElseThrow().status()).isEqualTo(PendingActionStatus.EXPIRED);
	}

	@Test
	void concurrentConfirmAllowsOnlyOneWinner() throws Exception {
		InMemoryPendingActionStore store = store();
		PendingAction action = create(store);
		int callers = 8;
		CountDownLatch ready = new CountDownLatch(callers);
		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger confirmed = new AtomicInteger();
		AtomicInteger rejected = new AtomicInteger();
		try (var executor = Executors.newFixedThreadPool(callers)) {
			for (int i = 0; i < callers; i++) {
				executor.submit(() -> {
					ready.countDown();
					try {
						start.await();
						store.confirm(action.id());
						confirmed.incrementAndGet();
					}
					catch (Exception ex) {
						rejected.incrementAndGet();
					}
				});
			}
			ready.await();
			start.countDown();
		}

		assertThat(confirmed.get()).isEqualTo(1);
		assertThat(rejected.get()).isEqualTo(callers - 1);
	}

	private InMemoryPendingActionStore store() {
		return new InMemoryPendingActionStore(this.properties, this.clock);
	}

	private static PendingAction create(InMemoryPendingActionStore store) {
		return store.create("applications.request-open", "Open Calculator", "Open Calculator on this computer.",
				Map.of("applicationId", "calculator"), "conversation-1", "request-1");
	}

	private static final class MutableClock extends Clock {

		private Instant instant;

		private MutableClock(Instant instant) {
			this.instant = instant;
		}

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

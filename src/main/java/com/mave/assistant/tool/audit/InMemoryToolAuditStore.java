package com.mave.assistant.tool.audit;

import com.mave.assistant.config.AssistantProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class InMemoryToolAuditStore implements ToolAuditStore {

	private final ArrayDeque<ToolAuditEvent> events = new ArrayDeque<>();

	private final AssistantProperties properties;

	private final Clock clock;

	public InMemoryToolAuditStore(AssistantProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public synchronized void record(String requestId, String conversationId, String toolId, ToolAuditStatus status,
			String safeSummary) {
		int maxEvents = this.properties.getTools().getAudit().getMaxEvents();
		while (this.events.size() >= maxEvents) {
			this.events.removeFirst();
		}
		this.events.addLast(new ToolAuditEvent(UUID.randomUUID().toString(), requestId, conversationId, toolId, status,
				Instant.now(this.clock), safeSummary == null ? "" : safeSummary));
	}

	@Override
	public synchronized List<ToolAuditEvent> snapshot() {
		return List.copyOf(new ArrayList<>(this.events));
	}

}

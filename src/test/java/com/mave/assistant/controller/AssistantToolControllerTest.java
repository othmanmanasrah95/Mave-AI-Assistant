package com.mave.assistant.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.tool.AssistantToolDefinition;
import com.mave.assistant.tool.AssistantToolRegistry;
import com.mave.assistant.tool.ConfirmableAssistantAction;
import com.mave.assistant.tool.ToolExecutionResult;
import com.mave.assistant.tool.ToolRisk;
import com.mave.assistant.tool.audit.ToolAuditStore;
import com.mave.assistant.tool.pending.PendingAction;
import com.mave.assistant.tool.pending.PendingActionStatus;
import com.mave.assistant.tool.pending.PendingActionStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AssistantToolControllerTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-03T15:00:00Z"), ZoneId.of("UTC"));

	private final AssistantToolRegistry registry = mock(AssistantToolRegistry.class);

	private final PendingActionStore pendingActionStore = mock(PendingActionStore.class);

	private final ToolAuditStore auditStore = mock(ToolAuditStore.class);

	private final MockMvc mvc = MockMvcBuilders
		.standaloneSetup(new AssistantToolController(this.registry, this.pendingActionStore, this.auditStore, CLOCK))
		.setControllerAdvice(new GlobalExceptionHandler())
		.build();

	@Test
	void toolsEndpointReturnsSafeMetadata() throws Exception {
		when(this.registry.toolsEnabled()).thenReturn(true);
		when(this.registry.listEnabledTools()).thenReturn(List.of(new AssistantToolDefinition("datetime.current",
				"datetime_current", "Current date and time", "desc", ToolRisk.READ_ONLY, true, false)));

		this.mvc.perform(get("/api/assistant/tools"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.enabled").value(true))
			.andExpect(jsonPath("$.tools[0].id").value("datetime.current"))
			.andExpect(jsonPath("$.tools[0].risk").value("READ_ONLY"))
			.andExpect(jsonPath("$..command").doesNotExist());
	}

	@Test
	void unknownActionReturnsNotFound() throws Exception {
		when(this.pendingActionStore.find(anyString())).thenReturn(Optional.empty());

		this.mvc.perform(get("/api/assistant/actions/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error").value("Pending action not found"));
	}

	@Test
	void confirmExecutesConfirmedActionOnce() throws Exception {
		PendingAction pending = pending(PendingActionStatus.PENDING);
		PendingAction confirmed = pending.withStatus(PendingActionStatus.CONFIRMED);
		PendingAction executed = pending.withStatus(PendingActionStatus.EXECUTED);
		@SuppressWarnings("unchecked")
		ConfirmableAssistantAction<Object> action = mock(ConfirmableAssistantAction.class);
		when(this.registry.toolsEnabled()).thenReturn(true);
		when(this.pendingActionStore.confirm(pending.id())).thenReturn(confirmed);
		when(this.registry.findAction(pending.toolId())).thenReturn(Optional.of(action));
		when(action.executeConfirmed(confirmed)).thenReturn(new ToolExecutionResult(true, "Calculator was opened.",
				Instant.parse("2026-08-03T15:00:01Z")));
		when(this.pendingActionStore.markExecuted(pending.id())).thenReturn(executed);

		this.mvc.perform(post("/api/assistant/actions/{id}/confirm", pending.id()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("EXECUTED"))
			.andExpect(jsonPath("$.message").value("Calculator was opened."));

		verify(action).executeConfirmed(confirmed);
	}

	@Test
	void rejectPreventsExecution() throws Exception {
		PendingAction rejected = pending(PendingActionStatus.REJECTED);
		when(this.registry.toolsEnabled()).thenReturn(true);
		when(this.pendingActionStore.reject(rejected.id())).thenReturn(rejected);

		this.mvc.perform(post("/api/assistant/actions/{id}/reject", rejected.id()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("REJECTED"))
			.andExpect(jsonPath("$.message").value("The action was cancelled."));
	}

	private static PendingAction pending(PendingActionStatus status) {
		return new PendingAction("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "applications.request-open",
				"Open Calculator", "Open Calculator on this computer.", Map.of("applicationId", "calculator"),
				"conversation-1", "request-1", Instant.parse("2026-08-03T14:59:00Z"),
				Instant.parse("2026-08-03T15:01:00Z"), status);
	}

}

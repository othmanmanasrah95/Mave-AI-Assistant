package com.mave.assistant.tool.spring;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.tool.AssistantTool;
import com.mave.assistant.tool.AssistantToolRegistry;
import com.mave.assistant.tool.ConfirmableAssistantAction;
import com.mave.assistant.tool.ToolException;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.audit.ToolAuditStatus;
import com.mave.assistant.tool.audit.ToolAuditStore;
import com.mave.assistant.tool.builtin.OpenApplicationPendingResult;
import com.mave.assistant.tool.pending.PendingAction;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class AssistantToolCallbackFactory {

	private final AssistantToolRegistry registry;

	private final AssistantProperties properties;

	private final ToolAuditStore auditStore;

	private final ObjectMapper objectMapper;

	public AssistantToolCallbackFactory(AssistantToolRegistry registry, AssistantProperties properties,
			ToolAuditStore auditStore) {
		this.registry = registry;
		this.properties = properties;
		this.auditStore = auditStore;
		this.objectMapper = new ObjectMapper();
	}

	public List<ToolCallback> enabledToolCallbacks() {
		if (!this.registry.toolsEnabled()) {
			return List.of();
		}
		List<ToolCallback> callbacks = new ArrayList<>();
		this.registry.readOnlyTools().forEach(tool -> callbacks.add(readOnlyCallback(tool)));
		this.registry.actionTools().forEach(action -> callbacks.add(actionCallback(action)));
		return callbacks;
	}

	private <I, O> ToolCallback readOnlyCallback(AssistantTool<I, O> tool) {
		return new RawJsonToolCallback(tool.definition().aiName(), tool.definition().description(),
				inputSchema(tool.inputType()), (rawInput, toolContext) -> {
			ToolExecutionContext context = context(toolContext);
			this.auditStore.record(context.requestId(), context.conversationId(), tool.definition().id(),
					ToolAuditStatus.REQUESTED, tool.definition().name());
			I input = parseInput(rawInput, tool.inputType());
			O output = tool.execute(input, context);
			this.auditStore.record(context.requestId(), context.conversationId(), tool.definition().id(),
					ToolAuditStatus.EXECUTED, tool.definition().name());
			return boundResult(output);
		});
	}

	private <I> ToolCallback actionCallback(ConfirmableAssistantAction<I> action) {
		return new RawJsonToolCallback(action.definition().aiName(), action.definition().description(),
				inputSchema(action.inputType()), (rawInput, toolContext) -> {
			ToolExecutionContext context = context(toolContext);
			this.auditStore.record(context.requestId(), context.conversationId(), action.definition().id(),
					ToolAuditStatus.REQUESTED, action.definition().name());
			I input = parseInput(rawInput, action.inputType());
			PendingAction pendingAction = action.createPendingAction(input, context);
			return boundResult(new OpenApplicationPendingResult("CONFIRMATION_REQUIRED", pendingAction.id(),
					pendingAction.summary(), pendingAction.expiresAt()));
		});
	}

	private <I> I parseInput(String rawInput, Class<I> inputType) {
		try {
			String json = rawInput == null || rawInput.isBlank() ? "{}" : rawInput;
			return this.objectMapper.readValue(json, inputType);
		}
		catch (Exception ex) {
			throw new ToolException(HttpStatus.BAD_REQUEST, "Invalid tool arguments", "Tool arguments are invalid.");
		}
	}

	private String boundResult(Object value) {
		try {
			String json = this.objectMapper.writeValueAsString(value);
			int max = this.properties.getTools().getMaxToolResultCharacters();
			if (json.length() > max) {
				return json.substring(0, max) + "...[truncated]";
			}
			return json;
		}
		catch (Exception ex) {
			throw new ToolException(HttpStatus.INTERNAL_SERVER_ERROR, "Tool serialization failed",
					"Tool result could not be serialized.");
		}
	}

	private ToolExecutionContext context(ToolContext toolContext) {
		Map<String, Object> map = toolContext == null ? Map.of() : toolContext.getContext();
		return new ToolExecutionContext(stringValue(map.get("conversationId")), stringValue(map.get("requestId")),
				stringValue(map.get("provider")), Instant.now());
	}

	private static String stringValue(Object value) {
		return value instanceof String string ? string : "";
	}

	private static String inputSchema(Class<?> inputType) {
		String simpleName = inputType.getSimpleName();
		return switch (simpleName) {
			case "CurrentDateTimeInput" ->
				"{\"type\":\"object\",\"properties\":{\"timeZone\":{\"type\":\"string\",\"description\":\"Optional IANA time-zone ID, for example Asia/Hebron or UTC.\"}},\"additionalProperties\":false}";
			case "OpenApplicationInput" ->
				"{\"type\":\"object\",\"properties\":{\"applicationId\":{\"type\":\"string\",\"description\":\"Approved application ID only, such as calculator or notepad.\"}},\"required\":[\"applicationId\"],\"additionalProperties\":false}";
			default -> "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}";
		};
	}

	@FunctionalInterface
	private interface RawJsonToolFunction {

		String call(String rawInput, ToolContext toolContext);

	}

	private record RawJsonToolCallback(ToolDefinition getToolDefinition, ToolMetadata getToolMetadata,
			RawJsonToolFunction function) implements ToolCallback {

		private RawJsonToolCallback(String name, String description, String inputSchema, RawJsonToolFunction function) {
			this(DefaultToolDefinition.builder().name(name).description(description).inputSchema(inputSchema).build(),
					ToolMetadata.builder().returnDirect(false).build(), function);
		}

		@Override
		public String call(String toolInput) {
			return this.function.call(toolInput, null);
		}

		@Override
		public String call(String toolInput, ToolContext toolContext) {
			return this.function.call(toolInput, toolContext);
		}

	}

}

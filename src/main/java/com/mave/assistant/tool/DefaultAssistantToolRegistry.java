package com.mave.assistant.tool;

import com.mave.assistant.config.AssistantProperties;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DefaultAssistantToolRegistry implements AssistantToolRegistry {

	private final AssistantProperties properties;

	private final List<AssistantTool<?, ?>> readOnlyTools;

	private final List<ConfirmableAssistantAction<?>> actionTools;

	private final Map<String, AssistantToolDefinition> definitions;

	private final Map<String, ConfirmableAssistantAction<?>> actionsById;

	public DefaultAssistantToolRegistry(AssistantProperties properties, List<AssistantTool<?, ?>> readOnlyTools,
			List<ConfirmableAssistantAction<?>> actionTools) {
		this.properties = properties;
		this.readOnlyTools = readOnlyTools.stream()
			.filter(tool -> tool.definition().enabled())
			.sorted(Comparator.comparing(tool -> tool.definition().id()))
			.toList();
		this.actionTools = actionTools.stream()
			.filter(tool -> tool.definition().enabled())
			.sorted(Comparator.comparing(tool -> tool.definition().id()))
			.toList();
		this.definitions = buildDefinitions(this.readOnlyTools, this.actionTools);
		this.actionsById = this.actionTools.stream()
			.collect(HashMap::new, (map, action) -> map.put(action.definition().id(), action), HashMap::putAll);
	}

	@Override
	public List<AssistantToolDefinition> listEnabledTools() {
		if (!toolsEnabled()) {
			return List.of();
		}
		return this.definitions.values().stream().sorted(Comparator.comparing(AssistantToolDefinition::id)).toList();
	}

	@Override
	public List<AssistantTool<?, ?>> readOnlyTools() {
		return toolsEnabled() ? this.readOnlyTools : List.of();
	}

	@Override
	public List<ConfirmableAssistantAction<?>> actionTools() {
		return toolsEnabled() ? this.actionTools : List.of();
	}

	@Override
	public java.util.Optional<AssistantToolDefinition> findDefinition(String toolId) {
		return java.util.Optional.ofNullable(this.definitions.get(toolId)).filter(definition -> toolsEnabled());
	}

	@Override
	public java.util.Optional<ConfirmableAssistantAction<?>> findAction(String toolId) {
		if (!toolsEnabled()) {
			return java.util.Optional.empty();
		}
		return java.util.Optional.ofNullable(this.actionsById.get(toolId));
	}

	@Override
	public boolean toolsEnabled() {
		return this.properties.getTools().isEnabled();
	}

	private static Map<String, AssistantToolDefinition> buildDefinitions(List<AssistantTool<?, ?>> readOnlyTools,
			List<ConfirmableAssistantAction<?>> actionTools) {
		Map<String, AssistantToolDefinition> map = new HashMap<>();
		for (AssistantTool<?, ?> tool : readOnlyTools) {
			putUnique(map, tool.definition());
		}
		for (ConfirmableAssistantAction<?> action : actionTools) {
			putUnique(map, action.definition());
		}
		return Map.copyOf(map);
	}

	private static void putUnique(Map<String, AssistantToolDefinition> map, AssistantToolDefinition definition) {
		if (map.putIfAbsent(definition.id(), definition) != null) {
			throw new IllegalStateException("Duplicate assistant tool id: " + definition.id());
		}
	}

}

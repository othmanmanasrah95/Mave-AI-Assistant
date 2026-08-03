package com.mave.assistant.tool;

import java.util.List;
import java.util.Optional;

public interface AssistantToolRegistry {

	List<AssistantToolDefinition> listEnabledTools();

	List<AssistantTool<?, ?>> readOnlyTools();

	List<ConfirmableAssistantAction<?>> actionTools();

	Optional<AssistantToolDefinition> findDefinition(String toolId);

	Optional<ConfirmableAssistantAction<?>> findAction(String toolId);

	boolean toolsEnabled();

}

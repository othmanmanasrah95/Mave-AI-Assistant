package com.mave.assistant.tool;

import com.mave.assistant.tool.pending.PendingAction;

public interface ConfirmableAssistantAction<I> {

	AssistantToolDefinition definition();

	Class<I> inputType();

	PendingAction createPendingAction(I input, ToolExecutionContext context);

	ToolExecutionResult executeConfirmed(PendingAction pendingAction);

}

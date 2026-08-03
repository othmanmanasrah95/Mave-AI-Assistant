package com.mave.assistant.tool;

public interface AssistantTool<I, O> {

	AssistantToolDefinition definition();

	Class<I> inputType();

	O execute(I input, ToolExecutionContext context);

}

package com.mave.assistant.assistant;

import com.mave.assistant.dto.AssistantRequest;
import com.mave.assistant.dto.AssistantResponse;

public interface AssistantService {

	AssistantResponse chat(AssistantRequest request);

}

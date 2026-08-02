package com.mave.assistant.provider;

public interface AiProvider {

	String getName();

	String getModelName();

	boolean isAvailable();

	AiProviderResponse generate(AiProviderRequest request);

}

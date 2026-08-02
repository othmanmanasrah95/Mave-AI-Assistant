package com.mave.assistant.dto;

import java.util.List;

public record ProvidersResponse(String selectedProvider, List<ProviderInfoResponse> providers) {
}

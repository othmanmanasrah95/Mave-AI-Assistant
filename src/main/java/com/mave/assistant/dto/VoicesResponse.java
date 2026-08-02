package com.mave.assistant.dto;

import java.time.Instant;
import java.util.List;

public record VoicesResponse(String provider, String defaultVoice, List<VoiceInfoResponse> voices, Instant timestamp) {
}

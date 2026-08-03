package com.mave.assistant.tool.application;

import java.util.List;

public record ApprovedApplication(String id, String displayName, List<String> command) {
}

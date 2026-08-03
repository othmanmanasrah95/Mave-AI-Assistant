package com.mave.assistant.tool.builtin;

import java.util.List;

public record ListApprovedApplicationsResult(List<ApplicationInfo> applications) {

	public record ApplicationInfo(String id, String displayName) {
	}

}

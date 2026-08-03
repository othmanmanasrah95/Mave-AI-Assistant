package com.mave.assistant.tool.audit;

import java.util.List;

public interface ToolAuditStore {

	void record(String requestId, String conversationId, String toolId, ToolAuditStatus status, String safeSummary);

	List<ToolAuditEvent> snapshot();

}

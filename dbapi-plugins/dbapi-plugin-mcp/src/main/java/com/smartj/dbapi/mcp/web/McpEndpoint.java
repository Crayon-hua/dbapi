package com.smartj.dbapi.mcp.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

public class McpEndpoint {

	private final String projectCode;

	private final McpJsonRpcHandler handler;

	public McpEndpoint(String projectCode, McpJsonRpcHandler handler) {
		this.projectCode = projectCode;
		this.handler = handler;
	}

	public ResponseEntity<?> handle(HttpServletRequest request) {
		return handler.handle(request, projectCode);
	}
}

package com.smartj.dbapi.mcp.model;

import com.smartj.dbapi.core.model.ApiInfo;

import java.util.Map;

public class McpTool {

	private final String name;

	private final String description;

	private final Map<String, Object> inputSchema;

	private final Map<String, Object> outputSchema;

	private final String resultMode;

	private final ApiInfo apiInfo;

	public McpTool(String name, String description, Map<String, Object> inputSchema,
				   Map<String, Object> outputSchema, String resultMode, ApiInfo apiInfo) {
		this.name = name;
		this.description = description;
		this.inputSchema = inputSchema;
		this.outputSchema = outputSchema;
		this.resultMode = resultMode;
		this.apiInfo = apiInfo;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public Map<String, Object> getInputSchema() {
		return inputSchema;
	}

	public Map<String, Object> getOutputSchema() {
		return outputSchema;
	}

	public String getResultMode() {
		return resultMode;
	}

	public ApiInfo getApiInfo() {
		return apiInfo;
	}
}

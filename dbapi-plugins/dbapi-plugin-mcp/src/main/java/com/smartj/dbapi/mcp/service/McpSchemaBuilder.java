package com.smartj.dbapi.mcp.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.model.BaseDefinition;
import com.smartj.dbapi.core.model.DataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class McpSchemaBuilder {

	private McpSchemaBuilder() {
	}

	public static Map<String, Object> buildInputSchema(ApiInfo info) {
		Map<String, Object> properties = new LinkedHashMap<>();
		List<String> required = new ArrayList<>();
		addDefinitions(properties, required, info.getParameters());
		addDefinitions(properties, required, info.getPaths());
		BaseDefinition body = info.getRequestBodyDefinition();
		if (body != null) {
			if (body.getChildren() != null && !body.getChildren().isEmpty()) {
				addDefinitions(properties, required, body.getChildren());
			} else if (StringUtils.isNotBlank(body.getName())) {
				if (!properties.containsKey(body.getName())) {
					properties.put(body.getName(), schemaOf(body));
				}
				if (body.isRequired() && !required.contains(body.getName())) {
					required.add(body.getName());
				}
			}
		}
		Map<String, Object> schema = new LinkedHashMap<>();
		schema.put("type", "object");
		schema.put("properties", properties);
		if (!required.isEmpty()) {
			schema.put("required", required);
		}
		return schema;
	}

	public static Map<String, Object> buildOutputSchema(ApiInfo info) {
		BaseDefinition response = info.getResponseBodyDefinition();
		if (response == null) {
			return null;
		}
		Map<String, Object> schema = schemaOf(response);
		return schema.isEmpty() ? null : schema;
	}

	private static void addDefinitions(Map<String, Object> properties, List<String> required, List<? extends BaseDefinition> definitions) {
		if (definitions == null) {
			return;
		}
		for (BaseDefinition definition : definitions) {
			if (definition == null || StringUtils.isBlank(definition.getName())) {
				continue;
			}
			String name = definition.getName();
			properties.put(name, schemaOf(definition));
			if (definition.isRequired() && !required.contains(name)) {
				required.add(name);
			}
		}
	}

	public static Map<String, Object> schemaOf(BaseDefinition definition) {
		Map<String, Object> schema = new LinkedHashMap<>();
		if (definition == null) {
			return schema;
		}
		DataType dataType = definition.getDataType();
		if (dataType == null) {
			dataType = DataType.String;
		}
		switch (dataType) {
			case Object:
				schema.put("type", "object");
				appendChildren(schema, definition.getChildren());
				break;
			case Array:
				schema.put("type", "array");
				schema.put("items", arrayItemSchema(definition.getChildren()));
				break;
			case Any:
				break;
			case Boolean:
				schema.put("type", "boolean");
				break;
			case String:
				schema.put("type", "string");
				break;
			case Integer:
			case Long:
			case Short:
			case Byte:
				schema.put("type", "integer");
				break;
			case Double:
			case Float:
				schema.put("type", "number");
				break;
			case Date:
				schema.put("type", "string");
				schema.put("format", "date-time");
				break;
			case MultipartFile:
			case MultipartFiles:
				schema.put("type", "string");
				schema.put("contentEncoding", "base64");
				break;
			default:
				schema.put("type", "string");
				break;
		}
		if (StringUtils.isNotBlank(definition.getDescription())) {
			schema.put("description", definition.getDescription());
		}
		return schema;
	}

	private static void appendChildren(Map<String, Object> schema, List<BaseDefinition> children) {
		if (children == null || children.isEmpty()) {
			return;
		}
		Map<String, Object> properties = new LinkedHashMap<>();
		List<String> required = new ArrayList<>();
		addDefinitions(properties, required, children);
		schema.put("properties", properties);
		if (!required.isEmpty()) {
			schema.put("required", required);
		}
	}

	private static Map<String, Object> arrayItemSchema(List<BaseDefinition> children) {
		if (children == null || children.isEmpty()) {
			return new LinkedHashMap<>();
		}
		if (children.size() == 1) {
			return schemaOf(children.get(0));
		}
		Map<String, Object> itemSchema = new LinkedHashMap<>();
		itemSchema.put("type", "object");
		appendChildren(itemSchema, children);
		return itemSchema;
	}
}

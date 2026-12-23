package com.smartj.dbapi.mcp.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.event.GroupEvent;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.model.Group;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.model.Options;
import com.smartj.dbapi.core.model.TreeNode;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.mcp.config.MagicMcpConfig;
import com.smartj.dbapi.mcp.model.McpCaller;
import com.smartj.dbapi.mcp.model.McpTool;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class McpToolRegistry {

	private static final Logger logger = LoggerFactory.getLogger(McpToolRegistry.class);

	private static final Pattern TOOL_NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

	private final MagicMcpConfig config;

	private final ObjectProvider<MagicResourceService> resourceServiceProvider;

	private final Map<String, List<McpTool>> cache = new ConcurrentHashMap<>();

	public McpToolRegistry(MagicMcpConfig config, ObjectProvider<MagicResourceService> resourceServiceProvider) {
		this.config = config;
		this.resourceServiceProvider = resourceServiceProvider;
	}

	@EventListener(condition = "#event.type == 'api' or #event.type == 'project'")
	public void onFileEvent(FileEvent event) {
		clearCache();
	}

	@EventListener(condition = "#event.type == 'api' or #event.type == 'project'")
	public void onGroupEvent(GroupEvent event) {
		clearCache();
	}

	public void clearCache() {
		cache.clear();
	}

	public List<McpTool> tools(String projectCode) {
		String key = normalizeProject(projectCode);
		return cache.computeIfAbsent(key, this::buildTools);
	}

	public McpTool findTool(String projectCode, String name) {
		if (StringUtils.isBlank(name)) {
			return null;
		}
		for (McpTool tool : tools(projectCode)) {
			if (name.equals(tool.getName())) {
				return tool;
			}
		}
		return null;
	}

	public boolean isVisible(McpTool tool, McpCaller caller) {
		if (tool == null || tool.getApiInfo() == null || caller == null) {
			return false;
		}
		ApiInfo api = tool.getApiInfo();
		if (!caller.isAuthenticated()) {
			return config.isAllowAnonymous() && "true".equalsIgnoreCase(option(api, Options.ANONYMOUS));
		}
		String role = option(api, Options.ROLE);
		if (StringUtils.isNotBlank(role) && !caller.hasAnyRole(split(role))) {
			return false;
		}
		String permission = option(api, Options.PERMISSION);
		return StringUtils.isBlank(permission) || caller.hasAnyPermission(split(permission));
	}

	private List<McpTool> buildTools(String projectKey) {
		MagicResourceService resourceService = resourceServiceProvider.getIfAvailable();
		if (resourceService == null) {
			return Collections.emptyList();
		}
		List<ApiInfo> apis = collectApis(resourceService);
		apis.sort(Comparator.comparing(it -> StringUtils.defaultString(it.getPath()) + ":" + StringUtils.defaultString(it.getMethod()) + ":" + StringUtils.defaultString(it.getId())));
		Map<String, McpTool> tools = new LinkedHashMap<>();
		for (ApiInfo api : apis) {
			if (api == null || !projectKey.equals(normalizeProject(api.getProjectCode()))) {
				continue;
			}
			if (!isEnabledForMcp(api) || isInternal(api)) {
				continue;
			}
			String toolName = resolveToolName(api);
			if (StringUtils.isBlank(toolName) || !TOOL_NAME_PATTERN.matcher(toolName).matches()) {
				logger.warn("接口[{}({})]的MCP工具名不合法: {}", api.getName(), api.getPath(), toolName);
				continue;
			}
			if (tools.containsKey(toolName)) {
				logger.warn("接口[{}({})]的MCP工具名[{}]与接口[{}]冲突，已跳过", api.getName(), api.getPath(), toolName, tools.get(toolName).getApiInfo().getName());
				continue;
			}
			Map<String, Object> inputSchema = resolveInputSchema(api);
			Map<String, Object> outputSchema = McpSchemaBuilder.buildOutputSchema(api);
			String description = option(api, Options.MCP_DESCRIPTION);
			if (StringUtils.isBlank(description)) {
				description = api.getDescription();
			}
			if (StringUtils.isBlank(description)) {
				description = StringUtils.defaultIfBlank(api.getName(), toolName);
			}
			String resultMode = "data".equalsIgnoreCase(option(api, Options.MCP_RESULT_MODE)) ? "data" : "response";
			tools.put(toolName, new McpTool(toolName, description, inputSchema, outputSchema, resultMode, api));
		}
		List<McpTool> result = new ArrayList<>(tools.values());
		result.sort(Comparator.comparing(McpTool::getName));
		return Collections.unmodifiableList(result);
	}

	private List<ApiInfo> collectApis(MagicResourceService resourceService) {
		Map<String, ApiInfo> result = new LinkedHashMap<>();
		TreeNode<Group> tree = resourceService.tree("api");
		if (tree != null) {
			for (Group group : tree.flat()) {
				if (group == null || !"api".equals(group.getType()) || StringUtils.isBlank(group.getId())) {
					continue;
				}
				try {
					for (MagicEntity entity : resourceService.<MagicEntity>listFiles(group.getId())) {
						if (entity instanceof ApiInfo) {
							result.putIfAbsent(entity.getId(), (ApiInfo) entity);
						}
					}
				} catch (Exception e) {
					logger.warn("读取分组[{}]接口列表失败", group.getId(), e);
				}
			}
		}
		if (result.isEmpty()) {
			try {
				for (ApiInfo api : resourceService.<ApiInfo>files("api")) {
					if (api != null) {
						result.putIfAbsent(StringUtils.defaultString(api.getId(), api.getPath() + ":" + api.getMethod()), api);
					}
				}
			} catch (Exception e) {
				logger.warn("读取接口列表失败", e);
			}
		}
		return new ArrayList<>(result.values());
	}

	private Map<String, Object> resolveInputSchema(ApiInfo api) {
		String custom = option(api, Options.MCP_INPUT_SCHEMA);
		if (StringUtils.isNotBlank(custom)) {
			Map<String, Object> schema = JsonUtils.readValue(custom, new TypeReference<Map<String, Object>>() {
			});
			if (schema != null) {
				return schema;
			}
			logger.warn("接口[{}({})]自定义MCP输入Schema解析失败，回退自动生成", api.getName(), api.getPath());
		}
		return McpSchemaBuilder.buildInputSchema(api);
	}

	private boolean isEnabledForMcp(ApiInfo api) {
		return "true".equalsIgnoreCase(option(api, Options.MCP_ENABLED));
	}

	private boolean isInternal(ApiInfo api) {
		String name = StringUtils.trimToEmpty(api.getName());
		String path = StringUtils.trimToEmpty(api.getPath());
		return name.startsWith("__") || path.startsWith("/__");
	}

	private String resolveToolName(ApiInfo api) {
		String configured = option(api, Options.MCP_TOOL_NAME);
		if (StringUtils.isNotBlank(configured)) {
			return configured.trim();
		}
		String fromName = sanitize(api.getName());
		if (StringUtils.isNotBlank(fromName)) {
			return fromName;
		}
		String fallback = StringUtils.defaultString(api.getMethod(), "get").toLowerCase() + "_" + StringUtils.defaultString(api.getPath());
		String sanitized = sanitize(fallback);
		return StringUtils.isNotBlank(sanitized) ? sanitized : sanitize(api.getId());
	}

	private String sanitize(String raw) {
		if (StringUtils.isBlank(raw)) {
			return "";
		}
		String value = raw.trim().replaceAll("[^a-zA-Z0-9_-]+", "_").replaceAll("_+", "_");
		while (value.startsWith("_") && value.length() > 1) {
			value = value.substring(1);
		}
		while (value.endsWith("_") && value.length() > 1) {
			value = value.substring(0, value.length() - 1);
		}
		if (value.length() > 64) {
			value = value.substring(0, 64);
		}
		return value;
	}

	private String option(ApiInfo api, Options option) {
		try {
			String value = api.getOptionValue(option);
			return value == null ? option.getDefaultValue() : value;
		} catch (Exception e) {
			return option.getDefaultValue();
		}
	}

	private List<String> split(String value) {
		List<String> result = new ArrayList<>();
		if (StringUtils.isBlank(value)) {
			return result;
		}
		for (String item : value.split("[,;\\s]+")) {
			if (StringUtils.isNotBlank(item)) {
				result.add(item.trim());
			}
		}
		return result;
	}

	private String normalizeProject(String projectCode) {
		return StringUtils.trimToEmpty(projectCode);
	}
}

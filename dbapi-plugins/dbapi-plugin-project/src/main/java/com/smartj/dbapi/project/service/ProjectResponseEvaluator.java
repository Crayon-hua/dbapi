package com.smartj.dbapi.project.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.modules.db.model.PageResult;
import com.smartj.dbapi.project.model.ProjectResponseConfig;
import org.ssssssss.script.MagicScriptContext;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 项目级响应格式求值器
 */
public class ProjectResponseEvaluator {

	public static final String MODE_BUILTIN = "builtin";

	public static final String MODE_TEMPLATE = "template";

	public static final String MODE_SCRIPT = "script";

	public static boolean isSupportedMode(String mode) {
		return MODE_BUILTIN.equals(mode) || MODE_TEMPLATE.equals(mode) || MODE_SCRIPT.equals(mode);
	}

	public static String normalizeMode(String mode) {
		if (StringUtils.isBlank(mode)) {
			return MODE_BUILTIN;
		}
		String normalized = mode.trim().toLowerCase(Locale.ROOT);
		return isSupportedMode(normalized) ? normalized : MODE_BUILTIN;
	}

	public boolean isBuiltin(ProjectResponseConfig config) {
		return config == null || MODE_BUILTIN.equals(normalizeMode(config.getMode()));
	}

	public boolean isConfigured(ProjectResponseConfig config) {
		if (config == null) {
			return false;
		}
		String mode = normalizeMode(config.getMode());
		if (MODE_TEMPLATE.equals(mode)) {
			return config.getTemplate() != null && !config.getTemplate().isEmpty();
		}
		if (MODE_SCRIPT.equals(mode)) {
			return StringUtils.isNotBlank(config.getScript());
		}
		return false;
	}

	public Map<String, Object> baseVariables(int code, String message, Object data, RequestEntity requestEntity, ProjectContext project, long timestamp) {
		Map<String, Object> variables = new LinkedHashMap<>();
		variables.put("code", code);
		variables.put("message", message);
		variables.put("data", data);
		variables.put("apiInfo", requestEntity == null ? null : requestEntity.getApiInfo());
		variables.put("request", requestEntity == null ? null : requestEntity.getRequest());
		variables.put("response", requestEntity == null ? null : requestEntity.getResponse());
		variables.put("timestamp", timestamp);
		variables.put("requestTime", requestEntity == null ? timestamp : requestEntity.getRequestTime());
		variables.put("executeTime", requestEntity == null ? 0L : timestamp - requestEntity.getRequestTime());
		variables.put("requestId", requestEntity == null ? "preview" : requestEntity.getRequestId());
		variables.put("project", project);
		return variables;
	}

	public Object evaluate(ProjectResponseConfig config, Map<String, Object> variables, String projectCode, ProjectExpressionCache cache) {
		String mode = normalizeMode(config.getMode());
		MagicScriptContext context = new MagicScriptContext();
		Map<String, Object> contextVariables = new LinkedHashMap<>(variables);
		Object data = contextVariables.get("data");
		if (data instanceof PageResult) {
			PageResult<?> pageResult = (PageResult<?>) data;
			Map<String, Object> pager = new LinkedHashMap<>();
			pager.put("total", pageResult.getTotal());
			pager.put("rows", pageResult.getList());
			contextVariables.put("pager", pager);
		} else {
			contextVariables.put("pager", null);
		}
		context.putMapIntoContext(contextVariables);
		if (MODE_SCRIPT.equals(mode)) {
			return cache.evaluate(projectCode, config.getScript(), context);
		}
		if (data instanceof PageResult && config.getPage() != null && !config.getPage().isEmpty()) {
			Map<String, Object> pageData = evaluateMap(config.getPage(), projectCode, context, cache);
			context.set("data", pageData);
		}
		return evaluateMap(config.getTemplate(), projectCode, context, cache);
	}

	private Map<String, Object> evaluateMap(Map<String, String> mapping, String projectCode, MagicScriptContext context, ProjectExpressionCache cache) {
		Map<String, Object> result = new LinkedHashMap<>();
		if (mapping != null) {
			for (Map.Entry<String, String> entry : mapping.entrySet()) {
				if (StringUtils.isBlank(entry.getKey())) {
					continue;
				}
				String expression = entry.getValue();
				Object value = StringUtils.isBlank(expression) ? null : cache.evaluate(projectCode, expression, context);
				result.put(entry.getKey(), value);
			}
		}
		return result;
	}

	public Object preview(ProjectResponseConfig config, int code, String message, Object data, boolean isPage, ProjectContext project, ProjectExpressionCache cache) {
		Object sampleData = data;
		if (isPage && !(data instanceof PageResult)) {
			sampleData = toPageResult(data);
		}
		ProjectResponseConfig effective = config == null ? new ProjectResponseConfig() : config;
		if (isBuiltin(effective) || !isConfigured(effective)) {
			return new JsonBean<>(code, message, sampleData, 0);
		}
		long timestamp = System.currentTimeMillis();
		Map<String, Object> variables = baseVariables(code, message, sampleData, null, project, timestamp);
		return evaluate(effective, variables, project == null ? null : project.getCode(), cache);
	}

	private PageResult<Object> toPageResult(Object data) {
		if (data instanceof Map) {
			Map<?, ?> map = (Map<?, ?>) data;
			Object total = map.containsKey("total") ? map.get("total") : 0;
			long totalValue = total instanceof Number ? ((Number) total).longValue() : parseLong(total);
			Object list = map.containsKey("list") ? map.get("list") : map.get("rows");
			List<Object> rows = list instanceof List ? (List<Object>) list : Collections.emptyList();
			return new PageResult<>(totalValue, rows);
		}
		if (data instanceof List) {
			return new PageResult<>(((List<?>) data).size(), (List<Object>) data);
		}
		return new PageResult<>(0L, Collections.emptyList());
	}

	private long parseLong(Object value) {
		try {
			return value == null ? 0L : Long.parseLong(value.toString());
		} catch (Exception e) {
			return 0L;
		}
	}
}

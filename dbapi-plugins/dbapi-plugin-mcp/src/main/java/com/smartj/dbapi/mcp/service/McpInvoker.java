package com.smartj.dbapi.mcp.service;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.LinkedCaseInsensitiveMap;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.model.BaseDefinition;
import com.smartj.dbapi.core.model.Header;
import com.smartj.dbapi.core.model.Path;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.core.web.ApiExecutor;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.mcp.model.McpCaller;
import com.smartj.dbapi.mcp.model.McpTool;
import com.smartj.dbapi.mcp.web.McpHttpServletRequest;
import com.smartj.dbapi.mcp.web.McpHttpServletResponse;

import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

public class McpInvoker {

	private final ObjectProvider<MagicConfiguration> configurationProvider;

	private final ObjectProvider<RequestMagicDynamicRegistry> requestRegistryProvider;

	private volatile ApiExecutor executor;

	public McpInvoker(ObjectProvider<MagicConfiguration> configurationProvider,
					  ObjectProvider<RequestMagicDynamicRegistry> requestRegistryProvider) {
		this.configurationProvider = configurationProvider;
		this.requestRegistryProvider = requestRegistryProvider;
	}

	public Object invoke(String projectCode, McpTool tool, Map<String, Object> arguments,
						 McpCaller caller, HttpServletRequest servletRequest) throws Throwable {
		MagicConfiguration configuration = configurationProvider.getIfAvailable();
		if (configuration == null) {
			throw new IllegalStateException("dbapi 尚未初始化完成");
		}
		ProjectContext project = resolveProject(configuration, projectCode);
		ApiInfo info = tool.getApiInfo();
		Map<String, Object> args = arguments == null ? new LinkedHashMap<>() : new LinkedHashMap<>(arguments);
		Map<String, Object> parameters = new LinkedHashMap<>(args);
		Map<String, Object> pathVariables = new LinkedHashMap<>();
		if (info.getPaths() != null) {
			for (Path path : info.getPaths()) {
				if (path != null && StringUtils.isNotBlank(path.getName()) && args.containsKey(path.getName())) {
					pathVariables.put(path.getName(), args.get(path.getName()));
				}
			}
		}
		Map<String, Object> headers = new LinkedCaseInsensitiveMap<>();
		if (servletRequest != null) {
			Enumeration<String> names = servletRequest.getHeaderNames();
			if (names != null) {
				while (names.hasMoreElements()) {
					String name = names.nextElement();
					if (isSafeHeader(name)) {
						headers.put(name, servletRequest.getHeader(name));
					}
				}
			}
		}
		if (info.getHeaders() != null) {
			for (Header header : info.getHeaders()) {
				if (header != null && StringUtils.isNotBlank(header.getName()) && args.containsKey(header.getName())) {
					headers.put(header.getName(), args.get(header.getName()));
				}
			}
		}
		Object requestBody = buildRequestBody(info, args);
		RequestEntity requestEntity = RequestEntity.create()
				.info(info)
				.request(new McpHttpServletRequest(servletRequest))
				.response(new McpHttpServletResponse())
				.project(project)
				.principal(caller == null ? null : caller.getPrincipal())
				.parameters(parameters)
				.pathVariables(pathVariables);
		requestEntity.setHeaders(headers);
		if (requestBody != null) {
			requestEntity.setRequestBody(requestBody);
		}
		requestEntity.attribute("MAGIC_AUDIT_SOURCE", "MCP");
		requestEntity.attribute("MAGIC_AUDIT_METHOD", tool.getName());
		requestEntity.attribute("MAGIC_AUDIT_OPERATION", "CALL");
		requestEntity.attribute(ApiExecutor.ATTR_THROW_EXCEPTION, Boolean.TRUE);
		if ("data".equalsIgnoreCase(tool.getResultMode())) {
			requestEntity.attribute(ApiExecutor.ATTR_RESULT_RAW, Boolean.TRUE);
		}
		return executor(configuration).execute(requestEntity);
	}

	private static final java.util.Set<String> SAFE_HEADERS = java.util.Set.of(
			"content-type", "accept", "accept-language", "user-agent",
			"x-requested-with", "x-forwarded-for", "x-real-ip", "referer", "origin");

	private boolean isSafeHeader(String name) {
		return name != null && SAFE_HEADERS.contains(name.trim().toLowerCase());
	}

	private ProjectContext resolveProject(MagicConfiguration configuration, String projectCode) {
		if (StringUtils.isBlank(projectCode)) {
			return null;
		}
		com.smartj.dbapi.core.context.ProjectProvider provider = configuration.getProjectProvider();
		ProjectContext project = provider == null ? null : provider.getProject(projectCode);
		if (project == null || !project.isEnabled()) {
			throw new IllegalStateException("项目不存在或已停用：" + projectCode);
		}
		return project;
	}

	private Object buildRequestBody(ApiInfo info, Map<String, Object> args) {
		BaseDefinition bodyDefinition = info.getRequestBodyDefinition();
		if (bodyDefinition != null) {
			if (bodyDefinition.getChildren() != null && !bodyDefinition.getChildren().isEmpty()) {
				Map<String, Object> body = new LinkedHashMap<>();
				for (BaseDefinition child : bodyDefinition.getChildren()) {
					if (child != null && StringUtils.isNotBlank(child.getName()) && args.containsKey(child.getName())) {
						body.put(child.getName(), args.get(child.getName()));
					}
				}
				return body.isEmpty() ? null : body;
			}
			if (StringUtils.isNotBlank(bodyDefinition.getName())) {
				return args.get(bodyDefinition.getName());
			}
		}
		if (StringUtils.isNotBlank(info.getRequestBody()) && !args.isEmpty()) {
			return new LinkedHashMap<>(args);
		}
		return null;
	}

	private ApiExecutor executor(MagicConfiguration configuration) {
		ApiExecutor current = executor;
		if (current == null) {
			synchronized (this) {
				current = executor;
				if (current == null) {
					RequestMagicDynamicRegistry registry = requestRegistryProvider.getIfAvailable();
					current = new ApiExecutor(configuration, registry);
					executor = current;
				}
			}
		}
		return current;
	}
}

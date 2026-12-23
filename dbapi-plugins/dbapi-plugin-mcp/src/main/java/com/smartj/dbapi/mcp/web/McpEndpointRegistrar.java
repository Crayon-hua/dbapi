package com.smartj.dbapi.mcp.web;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.event.EventListener;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.smartj.dbapi.core.event.EventAction;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.event.GroupEvent;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.mcp.config.MagicMcpConfig;
import com.smartj.dbapi.utils.Mapping;
import com.smartj.dbapi.utils.PathUtils;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class McpEndpointRegistrar implements SmartInitializingSingleton {

	private static final Logger logger = LoggerFactory.getLogger(McpEndpointRegistrar.class);

	private static final String DEFAULT_KEY = "";

	private static final String PROJECT_GROUP_ID = "project:0";

	private final MagicMcpConfig config;

	private final McpJsonRpcHandler handler;

	private final ObjectProvider<RequestMappingHandlerMapping> mappingProvider;

	private final ObjectProvider<MagicResourceService> resourceServiceProvider;

	private final Map<String, EndpointRegistration> registrations = new ConcurrentHashMap<>();

	private Mapping mapping;

	private Method endpointMethod;

	private volatile boolean initialized;

	public McpEndpointRegistrar(MagicMcpConfig config, McpJsonRpcHandler handler,
								ObjectProvider<RequestMappingHandlerMapping> mappingProvider,
								ObjectProvider<MagicResourceService> resourceServiceProvider) {
		this.config = config;
		this.handler = handler;
		this.mappingProvider = mappingProvider;
		this.resourceServiceProvider = resourceServiceProvider;
	}

	@Override
	public void afterSingletonsInstantiated() {
		if (!config.isEnable()) {
			return;
		}
		RequestMappingHandlerMapping handlerMapping = mappingProvider.getIfAvailable();
		if (handlerMapping == null) {
			logger.warn("未找到RequestMappingHandlerMapping，MCP端点未注册");
			return;
		}
		try {
			mapping = Mapping.create(handlerMapping, null);
			endpointMethod = McpEndpoint.class.getMethod("handle", HttpServletRequest.class);
			initialized = true;
			registerEndpoint(DEFAULT_KEY, normalizePath(config.getPath()));
			registerAllProjects();
		} catch (Exception e) {
			logger.error("注册MCP端点失败", e);
		}
	}

	@EventListener(condition = "#event.type == 'project'")
	public void onFileEvent(FileEvent event) {
		if (!initialized) {
			return;
		}
		if (event == null || event.getAction() == EventAction.CLEAR || event.getEntity() == null) {
			refreshProjects();
			return;
		}
		MagicEntity entity = event.getEntity();
		if (!(entity instanceof ProjectContext)) {
			refreshProjects();
			return;
		}
		ProjectContext project = (ProjectContext) entity;
		String projectCode = StringUtils.trimToEmpty(project.getCode());
		if (StringUtils.isBlank(projectCode)) {
			return;
		}
		unregisterEndpoint(projectCode);
		if (event.getAction() != EventAction.DELETE && project.isEnabled()) {
			registerProject(project);
		}
	}

	@EventListener(condition = "#event.type == 'project'")
	public void onGroupEvent(GroupEvent event) {
		if (initialized) {
			refreshProjects();
		}
	}

	private void refreshProjects() {
		registrations.keySet().removeIf(key -> {
			if (DEFAULT_KEY.equals(key)) {
				return false;
			}
			unregisterEndpoint(key);
			return false;
		});
		registerAllProjects();
	}

	private void registerAllProjects() {
		MagicResourceService resourceService = resourceServiceProvider.getIfAvailable();
		if (resourceService == null) {
			return;
		}
		try {
			for (MagicEntity entity : resourceService.<MagicEntity>listFiles(PROJECT_GROUP_ID)) {
				if (entity instanceof ProjectContext) {
					ProjectContext project = (ProjectContext) entity;
					if (project.isEnabled()) {
						registerProject(project);
					}
				}
			}
		} catch (Exception e) {
			if (StringUtils.contains(e.getMessage(), "找不到分组信息")) {
				logger.info("未读取到项目分组，跳过项目级MCP端点注册");
			} else {
				logger.warn("读取项目列表注册MCP端点失败", e);
			}
		}
	}

	private void registerProject(ProjectContext project) {
		String projectCode = StringUtils.trimToEmpty(project.getCode());
		if (StringUtils.isBlank(projectCode)) {
			return;
		}
		String basePath = StringUtils.trimToEmpty(project.getBasePath());
		if (StringUtils.isBlank(basePath)) {
			basePath = "/p/" + projectCode;
		}
		String path = normalizePath(basePath) + "/mcp";
		registerEndpoint(projectCode, PathUtils.replaceSlash(path));
	}

	private void registerEndpoint(String key, String path) {
		if (mapping == null || StringUtils.isBlank(path)) {
			return;
		}
		unregisterEndpoint(key);
		try {
			McpEndpoint endpoint = new McpEndpoint(key, handler);
			RequestMappingInfo info = mapping.paths(path).methods(RequestMethod.POST).build();
			if (mapping.getHandlerMethods().containsKey(info)) {
				logger.warn("MCP端点路径[{}]已被占用，跳过注册", path);
				return;
			}
			mapping.register(info, endpoint, endpointMethod);
			registrations.put(key, new EndpointRegistration(path, info));
			logger.info("注册MCP端点：POST {}", path);
		} catch (Exception e) {
			logger.warn("注册MCP端点[{}]失败: {}", path, e.getMessage());
		}
	}

	private void unregisterEndpoint(String key) {
		EndpointRegistration registration = registrations.remove(key);
		if (registration != null && mapping != null) {
			try {
				mapping.unregister(registration.info);
			} catch (Exception e) {
				logger.warn("注销MCP端点[{}]失败: {}", registration.path, e.getMessage());
			}
		}
	}

	private String normalizePath(String raw) {
		String path = StringUtils.trimToEmpty(raw);
		if (path.isEmpty()) {
			return "/";
		}
		if (!path.startsWith("/")) {
			path = "/" + path;
		}
		path = PathUtils.replaceSlash(path);
		while (path.length() > 1 && path.endsWith("/")) {
			path = path.substring(0, path.length() - 1);
		}
		return path;
	}

	private static class EndpointRegistration {

		private final String path;

		private final RequestMappingInfo info;

		private EndpointRegistration(String path, RequestMappingInfo info) {
			this.path = path;
			this.info = info;
		}
	}
}

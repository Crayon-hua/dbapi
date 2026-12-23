package com.smartj.dbapi.project.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.core.event.EventAction;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.model.Group;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.model.TreeNode;
import com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.project.model.ProjectInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 项目动态注册表：维护 projectCache，并在项目创建/变更/停用/删除时重建项目下 API 路由。
 */
public class ProjectMagicDynamicRegistry extends AbstractMagicDynamicRegistry<ProjectInfo> implements ProjectProvider {

	private static final Logger logger = LoggerFactory.getLogger(ProjectMagicDynamicRegistry.class);

	private final ObjectProvider<RequestMagicDynamicRegistry> requestRegistryProvider;

	private final Map<String, ProjectInfo> projectCache = new ConcurrentHashMap<>();

	private final Map<String, String> basePathCache = new ConcurrentHashMap<>();

	public ProjectMagicDynamicRegistry(MagicResourceStorage<ProjectInfo> magicResourceStorage,
									   ObjectProvider<RequestMagicDynamicRegistry> requestRegistryProvider) {
		super(magicResourceStorage);
		this.requestRegistryProvider = requestRegistryProvider;
	}

	@EventListener(condition = "#event.type == 'project'")
	public void onFileEvent(FileEvent event) {
		ProjectInfo info = (ProjectInfo) event.getEntity();
		if (event.getAction() == EventAction.DELETE) {
			unregister(info);
		} else {
			register(info);
		}
	}

	@Override
	public boolean register(ProjectInfo entity) {
		if (entity == null) {
			return false;
		}
		String code = StringUtils.trimToEmpty(entity.getPath());
		if (StringUtils.isBlank(code)) {
			return false;
		}
		if (projectCache.containsKey(code)) {
			unregisterProjectApis(code);
		}
		boolean result = super.register(entity);
		if (result) {
			putCache(entity);
			if (entity.isEnabled()) {
				registerProjectApis(code);
			}
		}
		return result;
	}

	@Override
	public boolean unregister(ProjectInfo entity) {
		boolean removed = super.unregister(entity);
		String code = entity == null ? null : StringUtils.trimToEmpty(entity.getPath());
		if (StringUtils.isNotBlank(code) && (removed || projectCache.containsKey(code))) {
			unregisterProjectApis(code);
			removeCache(code);
		}
		return removed;
	}

	@Override
	protected void unregister(MappingNode<ProjectInfo> mappingNode) {
		ProjectInfo info = mappingNode == null ? null : mappingNode.getEntity();
		if (info != null) {
			String code = StringUtils.trimToEmpty(info.getPath());
			unregisterProjectApis(code);
			removeCache(code);
		}
	}

	@Override
	public ProjectInfo getProject(String projectCode) {
		if (StringUtils.isBlank(projectCode)) {
			return null;
		}
		return projectCache.get(StringUtils.trim(projectCode));
	}

	@Override
	public ProjectInfo getProjectByBasePath(String basePath) {
		if (StringUtils.isBlank(basePath)) {
			return null;
		}
		String normalized = ProjectInfo.normalizeBasePath(basePath, null, null);
		String code = basePathCache.get(normalized);
		return code == null ? null : projectCache.get(code);
	}

	private void putCache(ProjectInfo project) {
		String code = StringUtils.trimToEmpty(project.getPath());
		projectCache.put(code, project);
		basePathCache.entrySet().removeIf(entry -> code.equals(entry.getValue()));
		String basePath = project.getBasePath();
		if (StringUtils.isNotBlank(basePath)) {
			basePathCache.put(basePath, code);
		}
	}

	private void removeCache(String code) {
		if (StringUtils.isBlank(code)) {
			return;
		}
		projectCache.remove(code);
		basePathCache.entrySet().removeIf(entry -> code.equals(entry.getValue()));
	}

	private List<ApiInfo> projectApis(String projectCode) {
		if (StringUtils.isBlank(projectCode)) {
			return Collections.emptyList();
		}
		MagicResourceService resourceService = MagicConfiguration.getMagicResourceService();
		if (resourceService == null) {
			return Collections.emptyList();
		}
		List<ApiInfo> result = new ArrayList<>();
		try {
			TreeNode<Group> tree = resourceService.tree("api");
			if (tree == null) {
				return result;
			}
			for (Group group : tree.flat()) {
				if (group == null || !"api".equals(group.getType()) || StringUtils.isBlank(group.getId())) {
					continue;
				}
				try {
					for (MagicEntity entity : resourceService.listFiles(group.getId())) {
						if (entity instanceof ApiInfo && projectCode.equals(StringUtils.trimToEmpty(((ApiInfo) entity).getProjectCode()))) {
							result.add((ApiInfo) entity);
						}
					}
				} catch (Exception ignored) {
				}
			}
		} catch (Exception e) {
			logger.warn("获取项目[{}]接口列表失败", projectCode, e);
		}
		return result;
	}

	private void unregisterProjectApis(String projectCode) {
		RequestMagicDynamicRegistry registry = requestRegistryProvider.getIfAvailable();
		if (registry == null) {
			return;
		}
		for (ApiInfo api : projectApis(projectCode)) {
			try {
				registry.unregister(api);
			} catch (Exception e) {
				logger.warn("取消注册项目[{}]接口[{}]失败", projectCode, api.getName(), e);
			}
		}
	}

	private void registerProjectApis(String projectCode) {
		RequestMagicDynamicRegistry registry = requestRegistryProvider.getIfAvailable();
		if (registry == null) {
			return;
		}
		for (ApiInfo api : projectApis(projectCode)) {
			try {
				registry.register(api);
			} catch (Exception e) {
				logger.warn("注册项目[{}]接口[{}({})]失败: {}", projectCode, api.getName(), api.getPath(), e.getMessage());
			}
		}
	}
}

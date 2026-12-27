package com.smartj.dbapi.project.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.event.EventAction;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.Group;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.model.TreeNode;
import com.smartj.dbapi.core.resource.Resource;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.project.model.ProjectInfo;
import com.smartj.dbapi.project.model.ProjectResponseConfig;
import com.smartj.dbapi.project.model.ProjectResponsePreviewRequest;
import com.smartj.dbapi.utils.JsonUtils;
import com.smartj.dbapi.utils.WebUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 项目管理服务（持久化到 dbapi_project 表）
 */
public class ProjectService implements JsonCodeConstants {

	public static final String EVENT_TYPE = "project";

	private static final String GROUP_ID = "project:0";

	private static final Pattern PATH_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+$");

	private static final Pattern BASE_PATH_PATTERN = Pattern.compile("^/[a-zA-Z0-9_\\-/]+$");

	private static final Logger logger = LoggerFactory.getLogger(ProjectService.class);

	private final ProjectInfoRepository repository;

	private final ObjectProvider<MagicResourceService> magicResourceServiceProvider;

	private final ApplicationEventPublisher publisher;

	private final String basePathPrefix;

	private final ProjectResponseEvaluator evaluator = new ProjectResponseEvaluator();

	private final ProjectExpressionCache expressionCache = new ProjectExpressionCache();

	public ProjectService(ProjectInfoRepository repository,
						  ObjectProvider<MagicResourceService> magicResourceServiceProvider,
						  ApplicationEventPublisher publisher,
						  String basePathPrefix) {
		this.repository = repository;
		this.magicResourceServiceProvider = magicResourceServiceProvider;
		this.publisher = publisher;
		this.basePathPrefix = StringUtils.defaultIfBlank(basePathPrefix, "/p");
	}

	public List<ProjectInfo> list() {
		return repository.list();
	}

	public ProjectInfo find(String id, String code) {
		if (StringUtils.isNotBlank(id)) {
			ProjectInfo info = repository.findById(id);
			if (info != null) {
				return info;
			}
		}
		if (StringUtils.isNotBlank(code)) {
			return repository.findByPath(code);
		}
		return null;
	}

	public ProjectInfo detail(String id, String code) {
		ProjectInfo info = find(id, code);
		notNull(info, new JsonCode(-1, "项目不存在"));
		return info;
	}

	public ProjectInfo save(ProjectInfo project) {
		notNull(project, new JsonCode(-1, "项目信息不能为空"));
		ProjectInfo existing = StringUtils.isBlank(project.getId()) ? null : repository.findById(project.getId());
		if (StringUtils.isNotBlank(project.getId()) && existing == null) {
			throw new InvalidArgumentException(new JsonCode(-1, "项目不存在"));
		}
		boolean creating = existing == null;
		String previousCode = existing == null ? null : StringUtils.trimToEmpty(existing.getPath());
		validate(project, existing);
		if (creating) {
			if (StringUtils.isBlank(project.getId())) {
				project.setId(UUID.randomUUID().toString().replace("-", ""));
			}
			project.setCreateTime(System.currentTimeMillis());
			project.setCreateBy(WebUtils.currentUserName());
			project.setUpdateTime(null);
			project.setUpdateBy(null);
			isTrue(repository.insert(project), new JsonCode(-1, "保存失败"));
		} else {
			project.setCreateTime(existing.getCreateTime());
			project.setCreateBy(existing.getCreateBy());
			project.setUpdateTime(System.currentTimeMillis());
			project.setUpdateBy(WebUtils.currentUserName());
			isTrue(repository.update(project), new JsonCode(-1, "保存失败"));
		}
		project.setGroupId(GROUP_ID);
		String currentCode = StringUtils.trimToEmpty(project.getPath());
		if (previousCode != null && !previousCode.equals(currentCode)) {
			expressionCache.invalidate(previousCode);
		}
		expressionCache.invalidate(currentCode);
		publisher.publishEvent(new FileEvent(EVENT_TYPE, creating ? EventAction.CREATE : EventAction.SAVE, project));
		return project;
	}

	public boolean delete(String id, String code) {
		ProjectInfo project = find(id, code);
		notNull(project, new JsonCode(-1, "项目不存在"));
		final String projectCode = StringUtils.trimToEmpty(project.getPath());
		List<String> referenced = new ArrayList<>();
		if (StringUtils.isNotBlank(projectCode)) {
			for (MagicEntity entity : allResources()) {
				if (projectCode.equals(StringUtils.trimToEmpty(entity.getProjectCode()))) {
					referenced.add(StringUtils.defaultIfBlank(entity.getName(), entity.getId()));
				}
			}
		}
		isTrue(referenced.isEmpty(), new JsonCode(-1, "项目[" + project.getName() + "]下存在资源[" + String.join(",", referenced) + "]，无法删除"));
		boolean deleted = repository.delete(project.getId());
		if (deleted) {
			if (StringUtils.isNotBlank(projectCode)) {
				expressionCache.invalidate(projectCode);
			}
			publisher.publishEvent(new FileEvent(EVENT_TYPE, EventAction.DELETE, project));
		}
		return deleted;
	}

	/**
	 * 将旧版本保存在资源存储 project/ 目录下的项目信息迁移到 dbapi_project 表。
	 */
	public void migrateLegacyProjects() {
		MagicResourceService resourceService = magicResourceServiceProvider.getIfAvailable();
		if (resourceService == null) {
			return;
		}
		try {
			Resource legacy = resourceService.getResource().getDirectory(EVENT_TYPE);
			List<Resource> files = legacy.files(".json");
			if (files.isEmpty()) {
				return;
			}
			int migrated = 0;
			for (Resource file : files) {
				try {
					ProjectInfo info = JsonUtils.readValue(file.read(), ProjectInfo.class);
					if (info == null || StringUtils.isBlank(info.getPath())) {
						continue;
					}
					String path = info.getPath().trim();
					ProjectInfo existing = StringUtils.isNotBlank(info.getId()) ? repository.findById(info.getId()) : null;
					if (existing == null) {
						existing = repository.findByPath(path);
					}
					if (existing == null) {
						if (StringUtils.isBlank(info.getName())) {
							info.setName(path);
						}
						if (StringUtils.isBlank(info.getId())) {
							info.setId(UUID.randomUUID().toString().replace("-", ""));
						}
						info.setPath(path);
						info.setBasePath(ProjectInfo.normalizeBasePath(info.getBasePath(), path, basePathPrefix));
						if (info.getStatus() == null) {
							info.setStatus(1);
						}
						if (info.getCreateTime() == null) {
							info.setCreateTime(System.currentTimeMillis());
						}
						if (info.getDataSourceKeys() == null) {
							info.setDataSourceKeys(new ArrayList<>());
						}
						info.setGroupId(GROUP_ID);
						if (repository.insert(info)) {
							migrated++;
						}
					}
					file.delete();
				} catch (Exception e) {
					logger.warn("迁移旧项目数据[{}]失败：{}", file.name(), e.getMessage());
				}
			}
			if (migrated > 0) {
				logger.info("已将 {} 个旧项目从资源存储迁移到 dbapi_project 表", migrated);
			}
		} catch (Exception e) {
			logger.warn("检查旧项目数据失败：{}", e.getMessage());
		}
	}

	private void validate(ProjectInfo entity, ProjectInfo existing) {
		String name = StringUtils.trimToEmpty(entity.getName());
		notBlank(name, NAME_REQUIRED);
		isTrue(name.length() <= 128, new JsonCode(-1, "项目名称长度不能超过128个字符"));
		entity.setName(name);
		String path = StringUtils.trimToEmpty(entity.getPath());
		notBlank(path, new JsonCode(-1, "项目编码不能为空"));
		isTrue(PATH_PATTERN.matcher(path).matches(), new JsonCode(-1, "项目编码只允许字母、数字、下划线和短横线"));
		isTrue(path.length() <= 64, new JsonCode(-1, "项目编码长度不能超过64个字符"));
		entity.setPath(path);
		if (existing != null) {
			isTrue(Objects.equals(StringUtils.trimToEmpty(existing.getPath()), path), new JsonCode(-1, "项目编码创建后不允许修改"));
		}
		List<ProjectInfo> projects = repository.list();
		boolean pathUnique = projects.stream()
				.filter(it -> existing == null || !Objects.equals(it.getId(), existing.getId()))
				.noneMatch(it -> path.equals(StringUtils.trimToEmpty(it.getPath())));
		isTrue(pathUnique, new JsonCode(-1, "项目编码已被使用，请更换后在试"));
		boolean nameUnique = projects.stream()
				.filter(it -> existing == null || !Objects.equals(it.getId(), existing.getId()))
				.noneMatch(it -> name.equals(StringUtils.trimToEmpty(it.getName())));
		isTrue(nameUnique, new JsonCode(-1, "项目名称已被使用，请更换后在试"));

		String basePath = ProjectInfo.normalizeBasePath(entity.getBasePath(), path, basePathPrefix);
		isTrue(StringUtils.isNotBlank(basePath) && basePath.length() > 1, new JsonCode(-1, "路由前缀不能为空"));
		isTrue(BASE_PATH_PATTERN.matcher(basePath).matches(), new JsonCode(-1, "路由前缀只允许字母、数字、下划线、短横线和斜杠"));
		isTrue(basePath.length() <= 255, new JsonCode(-1, "路由前缀长度不能超过255个字符"));
		for (String segment : basePath.split("/")) {
			isTrue(!".".equals(segment) && !"..".equals(segment), new JsonCode(-1, "路由前缀不合法"));
		}
		final String normalizedBasePath = basePath;
		boolean basePathConflict = projects.stream()
				.filter(it -> existing == null || !Objects.equals(it.getId(), existing.getId()))
				.map(ProjectInfo::getBasePath)
				.filter(StringUtils::isNotBlank)
				.anyMatch(other -> other.equals(normalizedBasePath)
						|| other.startsWith(normalizedBasePath + "/")
						|| normalizedBasePath.startsWith(other + "/"));
		isTrue(!basePathConflict, new JsonCode(-1, "路由前缀与已有项目冲突，请更换后在试"));
		entity.setBasePath(normalizedBasePath);
		if (entity.getStatus() == null) {
			entity.setStatus(1);
		}
		List<String> keys = entity.getDataSourceKeys();
		if (keys == null) {
			entity.setDataSourceKeys(new ArrayList<>());
		} else {
			LinkedHashSet<String> cleaned = new LinkedHashSet<>();
			for (String key : keys) {
				if (StringUtils.isNotBlank(key)) {
					cleaned.add(key.trim());
				}
			}
			entity.setDataSourceKeys(new ArrayList<>(cleaned));
		}
		if (entity.getDefaultDataSourceKey() != null) {
			String defaultKey = entity.getDefaultDataSourceKey().trim();
			isTrue(defaultKey.length() <= 128, new JsonCode(-1, "默认数据源 key 长度不能超过128个字符"));
			entity.setDefaultDataSourceKey(defaultKey);
		}
		isTrue(entity.getDescription() == null || entity.getDescription().length() <= 1024, new JsonCode(-1, "备注长度不能超过1024个字符"));
		validateResponseConfig(entity.getResponseConfig());
	}

	private void validateResponseConfig(ProjectResponseConfig config) {
		if (config == null) {
			return;
		}
		String rawMode = StringUtils.defaultIfBlank(config.getMode(), ProjectResponseEvaluator.MODE_BUILTIN).trim().toLowerCase();
		isTrue(ProjectResponseEvaluator.isSupportedMode(rawMode), new JsonCode(-1, "响应格式模式仅支持 builtin/template/script"));
		config.setMode(rawMode);
		if (ProjectResponseEvaluator.MODE_TEMPLATE.equals(rawMode)) {
			isTrue(config.getTemplate() != null && !config.getTemplate().isEmpty(), new JsonCode(-1, "模板模式必须配置字段映射"));
			config.getTemplate().keySet().forEach(key -> notBlank(key, new JsonCode(-1, "模板字段名不能为空")));
		} else if (ProjectResponseEvaluator.MODE_SCRIPT.equals(rawMode)) {
			notBlank(config.getScript(), new JsonCode(-1, "脚本模式必须填写表达式"));
		}
		if (config.getPage() != null) {
			config.getPage().keySet().forEach(key -> notBlank(key, new JsonCode(-1, "分页映射字段名不能为空")));
		}
	}

	private List<MagicEntity> allResources() {
		List<MagicEntity> result = new ArrayList<>();
		MagicResourceService magicResourceService = magicResourceServiceProvider.getIfAvailable();
		if (magicResourceService == null) {
			return result;
		}
		Map<String, TreeNode<Group>> tree = magicResourceService.tree();
		if (tree == null) {
			return result;
		}
		for (Map.Entry<String, TreeNode<Group>> entry : tree.entrySet()) {
			if (EVENT_TYPE.equals(entry.getKey()) || entry.getValue() == null) {
				continue;
			}
			for (Group group : entry.getValue().flat()) {
				if (group == null || StringUtils.isBlank(group.getId())) {
					continue;
				}
				try {
					result.addAll(magicResourceService.listFiles(group.getId()));
				} catch (Exception ignored) {
				}
			}
		}
		return result;
	}

	public Map<String, Object> preview(ProjectResponsePreviewRequest request) {
		notNull(request, new JsonCode(-1, "预览请求不能为空"));
		notNull(request.getResponseConfig(), new JsonCode(-1, "响应格式配置不能为空"));
		ProjectResponseConfig config = request.getResponseConfig();
		Map<String, Object> sample = request.getSample();
		int code = 1;
		String message = "success";
		Object data = null;
		boolean isPage = false;
		if (sample != null) {
			code = parseCode(sample.get("code"), code);
			message = Objects.toString(sample.get("message"), message);
			data = sample.get("data");
			isPage = Boolean.parseBoolean(Objects.toString(sample.get("isPage"), "false"));
		}
		ProjectInfo project = StringUtils.isBlank(request.getProjectCode()) ? null : find(null, request.getProjectCode());
		Map<String, Object> result = new LinkedHashMap<>();
		try {
			Object evaluated = evaluator.preview(config, code, message, data, isPage, project, expressionCache);
			result.put("success", true);
			result.put("result", evaluated);
			result.put("error", null);
		} catch (Throwable e) {
			result.put("success", false);
			result.put("result", null);
			result.put("error", e.getMessage());
		}
		return result;
	}

	private int parseCode(Object value, int defaultValue) {
		if (value instanceof Number) {
			return ((Number) value).intValue();
		}
		if (value == null) {
			return defaultValue;
		}
		try {
			return Integer.parseInt(value.toString());
		} catch (Exception e) {
			return defaultValue;
		}
	}

	public Map<String, Object> responseTemplate() {
		Map<String, Object> result = new LinkedHashMap<>();
		List<Map<String, Object>> modes = new ArrayList<>();
		modes.add(entry("builtin", "默认结构（JsonBean）"));
		modes.add(entry("template", "模板字段映射"));
		modes.add(entry("script", "脚本表达式"));
		result.put("modes", modes);
		List<Map<String, Object>> variables = new ArrayList<>();
		variables.add(entry("code", "业务状态码"));
		variables.add(entry("message", "状态说明"));
		variables.add(entry("data", "业务数据（分页时为 PageResult）"));
		variables.add(entry("apiInfo", "接口信息"));
		variables.add(entry("request", "请求对象"));
		variables.add(entry("response", "响应对象"));
		variables.add(entry("timestamp", "当前时间戳（毫秒）"));
		variables.add(entry("requestTime", "请求开始时间"));
		variables.add(entry("executeTime", "执行耗时（毫秒）"));
		variables.add(entry("requestId", "请求ID"));
		variables.add(entry("project", "当前项目上下文"));
		variables.add(entry("pager", "分页信息：{total, rows}，仅分页结果可用"));
		result.put("variables", variables);
		Map<String, String> defaultTemplate = new LinkedHashMap<>();
		defaultTemplate.put("code", "code");
		defaultTemplate.put("message", "message");
		defaultTemplate.put("data", "data");
		defaultTemplate.put("timestamp", "timestamp");
		defaultTemplate.put("executeTime", "executeTime");
		defaultTemplate.put("success", "code == 1");
		result.put("defaultTemplate", defaultTemplate);
		Map<String, String> defaultPage = new LinkedHashMap<>();
		defaultPage.put("total", "data.total");
		defaultPage.put("rows", "data.list");
		result.put("defaultPageMapping", defaultPage);
		result.put("defaultScript", "{\n  code: code,\n  message: message,\n  data: data,\n  timestamp: timestamp\n}");
		result.put("sample", sampleData(false));
		result.put("pageSample", sampleData(true));
		return result;
	}

	private Map<String, Object> sampleData(boolean isPage) {
		Map<String, Object> sample = new LinkedHashMap<>();
		sample.put("code", 1);
		sample.put("message", "success");
		if (isPage) {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("total", 100);
			List<Map<String, Object>> list = new ArrayList<>();
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("id", "1");
			row.put("name", "示例数据");
			list.add(row);
			Map<String, Object> pageResult = new LinkedHashMap<>();
			pageResult.put("total", data.get("total"));
			pageResult.put("list", list);
			sample.put("data", pageResult);
		} else {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("id", "1");
			data.put("name", "示例数据");
			sample.put("data", data);
		}
		sample.put("isPage", isPage);
		return sample;
	}

	private Map<String, Object> entry(String value, String label) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("value", value);
		map.put("label", label);
		return map;
	}
}

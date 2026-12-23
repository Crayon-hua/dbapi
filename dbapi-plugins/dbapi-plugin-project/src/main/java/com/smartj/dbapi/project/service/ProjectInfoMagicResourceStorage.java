package com.smartj.dbapi.project.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.project.model.ProjectInfo;
import com.smartj.dbapi.project.model.ProjectResponseConfig;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 项目资源存储（project/ 目录）
 */
public class ProjectInfoMagicResourceStorage implements MagicResourceStorage<ProjectInfo>, JsonCodeConstants {

	private static final String GROUP_ID = "project:0";

	private static final Pattern PATH_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+$");

	private static final Pattern BASE_PATH_PATTERN = Pattern.compile("^/[a-zA-Z0-9_\\-/]+$");

	private final String basePathPrefix;

	private MagicResourceService magicResourceService;

	public ProjectInfoMagicResourceStorage(String basePathPrefix) {
		this.basePathPrefix = StringUtils.defaultIfBlank(basePathPrefix, "/p");
	}

	@Override
	public String folder() {
		return "project";
	}

	@Override
	public String suffix() {
		return ".json";
	}

	@Override
	public Class<ProjectInfo> magicClass() {
		return ProjectInfo.class;
	}

	@Override
	public boolean requirePath() {
		return false;
	}

	@Override
	public boolean requiredScript() {
		return false;
	}

	@Override
	public boolean allowRoot() {
		return true;
	}

	@Override
	public String buildMappingKey(ProjectInfo entity) {
		return StringUtils.trimToEmpty(entity.getPath());
	}

	@Override
	public void validate(ProjectInfo entity) {
		notBlank(entity.getName(), NAME_REQUIRED);
		String path = StringUtils.trimToEmpty(entity.getPath());
		notBlank(path, new JsonCode(-1, "项目编码不能为空"));
		isTrue(PATH_PATTERN.matcher(path).matches(), new JsonCode(-1, "项目编码只允许字母、数字、下划线和短横线"));
		entity.setPath(path);
		List<ProjectInfo> projects = magicResourceService == null ? List.of() : magicResourceService.listFiles(GROUP_ID);
		ProjectInfo self = null;
		if (entity.getId() != null) {
			self = projects.stream().filter(it -> Objects.equals(it.getId(), entity.getId())).findFirst().orElse(null);
			if (self != null) {
				isTrue(Objects.equals(StringUtils.trimToEmpty(self.getPath()), path), new JsonCode(-1, "项目编码创建后不允许修改"));
			}
		}
		final ProjectInfo selfRef = self;
		boolean pathUnique = projects.stream()
				.filter(it -> selfRef == null || !Objects.equals(it.getId(), selfRef.getId()))
				.noneMatch(it -> path.equals(StringUtils.trimToEmpty(it.getPath())));
		isTrue(pathUnique, new JsonCode(-1, "项目编码已被使用，请更换后在试"));

		String basePath = ProjectInfo.normalizeBasePath(entity.getBasePath(), path, basePathPrefix);
		isTrue(StringUtils.isNotBlank(basePath) && basePath.length() > 1, new JsonCode(-1, "路由前缀不能为空"));
		isTrue(BASE_PATH_PATTERN.matcher(basePath).matches(), new JsonCode(-1, "路由前缀只允许字母、数字、下划线、短横线和斜杠"));
		for (String segment : basePath.split("/")) {
			isTrue(!".".equals(segment) && !"..".equals(segment), new JsonCode(-1, "路由前缀不合法"));
		}
		final String normalizedBasePath = basePath;
		boolean basePathConflict = projects.stream()
				.filter(it -> selfRef == null || !Objects.equals(it.getId(), selfRef.getId()))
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

	@Override
	public void setMagicResourceService(MagicResourceService magicResourceService) {
		this.magicResourceService = magicResourceService;
	}

	@Override
	public ProjectInfo read(byte[] bytes) {
		return JsonUtils.readValue(bytes, ProjectInfo.class);
	}

	@Override
	public byte[] write(MagicEntity entity) {
		return JsonUtils.toJsonBytes(entity.copy());
	}
}

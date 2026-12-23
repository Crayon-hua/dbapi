package com.smartj.dbapi.core.service.impl;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.service.AbstractPathMagicResourceStorage;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.utils.PathUtils;

import java.util.Objects;

public class ApiInfoMagicResourceStorage extends AbstractPathMagicResourceStorage<ApiInfo> {

	private final String prefix;

	private final ProjectProvider projectProvider;

	public ApiInfoMagicResourceStorage(String prefix) {
		this(prefix, null);
	}

	public ApiInfoMagicResourceStorage(String prefix, ProjectProvider projectProvider) {
		this.prefix = StringUtils.defaultIfBlank(prefix, "") + "/";
		this.projectProvider = projectProvider;
	}

	@Override
	public String folder() {
		return "api";
	}

	@Override
	public Class<ApiInfo> magicClass() {
		return ApiInfo.class;
	}

	@Override
	public String buildMappingKey(ApiInfo info, String path) {
		return info.getMethod().toUpperCase() + ":" + super.buildMappingKey(info, path);
	}

	@Override
	public String buildMappingKey(ApiInfo info) {
		String projectBasePath = "";
		if (StringUtils.isNotBlank(info.getProjectCode()) && projectProvider != null) {
			String basePath = resolveBasePath(info.getProjectCode());
			if (StringUtils.isNotBlank(basePath)) {
				projectBasePath = basePath;
			}
		}
		String groupPath = Objects.toString(magicResourceService.getGroupPath(info.getGroupId()), "");
		return PathUtils.replaceSlash(buildMappingKey(info, this.prefix + projectBasePath + "/" + groupPath));
	}

	private String resolveBasePath(String projectCode) {
		ProjectContext project = projectProvider.getProject(projectCode);
		if (project != null) {
			return project.getBasePath();
		}
		return "/p/" + projectCode;
	}

	@Override
	public void validate(ApiInfo entity) {
		notBlank(entity.getMethod(), REQUEST_METHOD_REQUIRED);
		super.validate(entity);
	}
}

package com.smartj.dbapi.core.context;

import com.smartj.dbapi.ext.context.ProjectContext;

/**
 * 项目解析 SPI，由项目插件实现并注入。
 */
public interface ProjectProvider {

	ProjectContext getProject(String projectCode);

	default ProjectContext getProjectByBasePath(String basePath) {
		return null;
	}
}

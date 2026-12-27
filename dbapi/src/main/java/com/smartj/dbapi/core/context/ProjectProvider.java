package com.smartj.dbapi.core.context;

import com.smartj.dbapi.ext.context.ProjectContext;

import java.util.Collections;
import java.util.List;

/**
 * 项目解析 SPI，由项目插件实现并注入。
 */
public interface ProjectProvider {

	ProjectContext getProject(String projectCode);

	default ProjectContext getProjectByBasePath(String basePath) {
		return null;
	}

	default List<? extends ProjectContext> getProjects() {
		return Collections.emptyList();
	}
}

package com.smartj.dbapi.project.model;

import java.util.Map;

/**
 * 项目响应格式预览请求
 */
public class ProjectResponsePreviewRequest {

	private String projectCode;

	private ProjectResponseConfig responseConfig;

	/**
	 * 样例数据：{code, message, data, isPage}
	 */
	private Map<String, Object> sample;

	public String getProjectCode() {
		return projectCode;
	}

	public void setProjectCode(String projectCode) {
		this.projectCode = projectCode;
	}

	public ProjectResponseConfig getResponseConfig() {
		return responseConfig;
	}

	public void setResponseConfig(ProjectResponseConfig responseConfig) {
		this.responseConfig = responseConfig;
	}

	public Map<String, Object> getSample() {
		return sample;
	}

	public void setSample(Map<String, Object> sample) {
		this.sample = sample;
	}
}

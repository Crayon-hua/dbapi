package com.smartj.dbapi.project.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "dbapi.project")
public class MagicProjectConfig {

	/**
	 * 项目默认路由前缀（最终为 {basePathPrefix}/{path}）
	 */
	private String basePathPrefix = "/p";

	/**
	 * 是否允许调用响应格式预览接口
	 */
	private boolean enablePreview = true;

	public String getBasePathPrefix() {
		return basePathPrefix;
	}

	public void setBasePathPrefix(String basePathPrefix) {
		this.basePathPrefix = basePathPrefix;
	}

	public boolean isEnablePreview() {
		return enablePreview;
	}

	public void setEnablePreview(boolean enablePreview) {
		this.enablePreview = enablePreview;
	}
}

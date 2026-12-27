package com.smartj.dbapi.project.model;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.utils.PathUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 项目信息（持久化到 dbapi_project 表）
 */
public class ProjectInfo extends MagicEntity implements ProjectContext {

	/**
	 * 项目编码（URL 安全，唯一，创建后不可修改）
	 */
	private String path;

	/**
	 * 路由前缀，默认 /p/{path}
	 */
	private String basePath;

	/**
	 * 项目默认数据源 key，为空时回退全局默认数据源
	 */
	private String defaultDataSourceKey;

	/**
	 * 项目可用数据源 key 列表
	 */
	private List<String> dataSourceKeys = new ArrayList<>();

	/**
	 * 1 启用 / 0 禁用
	 */
	private Integer status = 1;

	/**
	 * 项目级统一响应格式
	 */
	private ProjectResponseConfig responseConfig;

	/**
	 * 备注
	 */
	private String description;

	@Override
	public String getCode() {
		return path;
	}

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
	}

	@Override
	public String getBasePath() {
		if (StringUtils.isBlank(basePath)) {
			return StringUtils.isBlank(path) ? "" : "/p/" + StringUtils.trim(path);
		}
		return normalizeBasePath(basePath, null, null);
	}

	public void setBasePath(String basePath) {
		this.basePath = basePath;
	}

	@Override
	public String getDefaultDataSourceKey() {
		return defaultDataSourceKey;
	}

	public void setDefaultDataSourceKey(String defaultDataSourceKey) {
		this.defaultDataSourceKey = defaultDataSourceKey;
	}

	public List<String> getDataSourceKeys() {
		return dataSourceKeys;
	}

	public void setDataSourceKeys(List<String> dataSourceKeys) {
		this.dataSourceKeys = dataSourceKeys;
	}

	@Override
	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}

	public ProjectResponseConfig getResponseConfig() {
		return responseConfig;
	}

	public void setResponseConfig(ProjectResponseConfig responseConfig) {
		this.responseConfig = responseConfig;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	@Override
	public ProjectInfo copy() {
		ProjectInfo copy = new ProjectInfo();
		copyTo(copy);
		return copy;
	}

	@Override
	public ProjectInfo simple() {
		ProjectInfo simple = new ProjectInfo();
		simple(simple);
		return simple;
	}

	@Override
	protected void copyTo(MagicEntity entity) {
		super.copyTo(entity);
		if (entity instanceof ProjectInfo) {
			ProjectInfo copy = (ProjectInfo) entity;
			copy.setPath(this.path);
			copy.setBasePath(this.basePath);
			copy.setDefaultDataSourceKey(this.defaultDataSourceKey);
			copy.setDataSourceKeys(this.dataSourceKeys == null ? null : new ArrayList<>(this.dataSourceKeys));
			copy.setStatus(this.status);
			copy.setResponseConfig(this.responseConfig == null ? null : this.responseConfig.copy());
			copy.setDescription(this.description);
		}
	}

	@Override
	protected void simple(MagicEntity entity) {
		super.simple(entity);
		if (entity instanceof ProjectInfo) {
			ProjectInfo simple = (ProjectInfo) entity;
			simple.setPath(this.path);
			simple.setBasePath(this.basePath);
			simple.setDefaultDataSourceKey(this.defaultDataSourceKey);
			simple.setDataSourceKeys(this.dataSourceKeys == null ? null : new ArrayList<>(this.dataSourceKeys));
			simple.setStatus(this.status);
			simple.setResponseConfig(this.responseConfig == null ? null : this.responseConfig.copy());
			simple.setDescription(this.description);
		}
	}

	public static String normalizeBasePath(String raw, String path, String prefix) {
		String value = StringUtils.trimToEmpty(raw);
		if (value.isEmpty()) {
			String p = StringUtils.trimToEmpty(path);
			if (p.isEmpty()) {
				return "";
			}
			String pre = StringUtils.trimToEmpty(prefix);
			if (pre.isEmpty()) {
				pre = "/p";
			}
			value = pre + "/" + p;
		}
		if (!value.startsWith("/")) {
			value = "/" + value;
		}
		value = PathUtils.replaceSlash(value);
		while (value.length() > 1 && value.endsWith("/")) {
			value = value.substring(0, value.length() - 1);
		}
		return value;
	}
}

package com.smartj.dbapi.ext.context;

/**
 * 当前请求所属项目的只读上下文。
 */
public interface ProjectContext {

	String getCode();

	String getName();

	String getBasePath();

	String getDefaultDataSourceKey();

	default java.util.List<String> getDataSourceKeys() {
		return null;
	}

	default Integer getStatus() {
		return 1;
	}

	default boolean isEnabled() {
		return getStatus() == null || getStatus() == 1;
	}

	default String projectCode() {
		return getCode();
	}
}

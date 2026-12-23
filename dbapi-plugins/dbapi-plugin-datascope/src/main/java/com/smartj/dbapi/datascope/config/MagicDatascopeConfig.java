package com.smartj.dbapi.datascope.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 数据权限配置。
 */
@ConfigurationProperties(prefix = "dbapi.datascope")
public class MagicDatascopeConfig {

	private boolean enable = false;

	/**
	 * 解析失败/不支持结构的处理：reject 拒绝，skip 跳过并审计
	 */
	private String failMode = "reject";

	/**
	 * 命中 deny 表/列时的处理：reject 拒绝，empty 返回空结果
	 */
	private String denyMode = "reject";

	/**
	 * 未配置策略的表是否放行
	 */
	private boolean allowAllUnconfigured = true;

	/**
	 * 策略/SQL 解析缓存上限
	 */
	private int cacheSize = 2048;

	/**
	 * 元数据定时刷新天数，<=0 表示不自动刷新
	 */
	private int metadataRefreshDays = 0;

	public boolean isEnable() {
		return enable;
	}

	public void setEnable(boolean enable) {
		this.enable = enable;
	}

	public String getFailMode() {
		return failMode;
	}

	public void setFailMode(String failMode) {
		this.failMode = failMode;
	}

	public String getDenyMode() {
		return denyMode;
	}

	public void setDenyMode(String denyMode) {
		this.denyMode = denyMode;
	}

	public boolean isAllowAllUnconfigured() {
		return allowAllUnconfigured;
	}

	public void setAllowAllUnconfigured(boolean allowAllUnconfigured) {
		this.allowAllUnconfigured = allowAllUnconfigured;
	}

	public int getCacheSize() {
		return cacheSize;
	}

	public void setCacheSize(int cacheSize) {
		this.cacheSize = cacheSize;
	}

	public int getMetadataRefreshDays() {
		return metadataRefreshDays;
	}

	public void setMetadataRefreshDays(int metadataRefreshDays) {
		this.metadataRefreshDays = metadataRefreshDays;
	}

	public boolean isRejectOnFail() {
		return !"skip".equalsIgnoreCase(failMode);
	}

	public boolean isRejectOnDeny() {
		return !"empty".equalsIgnoreCase(denyMode);
	}
}

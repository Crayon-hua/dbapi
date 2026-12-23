package com.smartj.dbapi.datasource.model;

import com.smartj.dbapi.core.model.MagicEntity;

import java.util.Map;

public class DataSourceInfo extends MagicEntity {

	/**
	 * URL
	 */
	private String url;

	/**
	 * 用户名
	 */
	private String username;

	/**
	 * 密码
	 */
	private String password;

	/**
	 * 数据源key
	 */
	private String key;

	/**
	 * 最多返回条数
	 */
	private int maxRows = -1;

	/**
	 * 驱动类
	 */
	private String driverClassName;

	/**
	 * 连接池类型
	 */
	private String type;

	/**
	 * 动态驱动类型编码（如 dm、kingbase）
	 */
	private String dbType;

	/**
	 * 动态驱动版本
	 */
	private String driverVersion;

	/**
	 * 额外连接属性
	 */
	private Map<String, Object> extraProps;

	public Map<String, Object> getExtraProps() {
		return extraProps;
	}

	public void setExtraProps(Map<String, Object> extraProps) {
		this.extraProps = extraProps;
	}

	public String getDbType() {
		return dbType;
	}

	public void setDbType(String dbType) {
		this.dbType = dbType;
	}

	public String getDriverVersion() {
		return driverVersion;
	}

	public void setDriverVersion(String driverVersion) {
		this.driverVersion = driverVersion;
	}

	public String getUrl() {
		return url;
	}

	public void setUrl(String url) {
		this.url = url;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getKey() {
		return key;
	}

	public void setKey(String key) {
		this.key = key;
	}

	public int getMaxRows() {
		return maxRows;
	}

	public void setMaxRows(int maxRows) {
		this.maxRows = maxRows;
	}

	public String getDriverClassName() {
		return driverClassName;
	}

	public void setDriverClassName(String driverClassName) {
		this.driverClassName = driverClassName;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	@Override
	public MagicEntity simple() {
		DataSourceInfo dataSourceInfo = new DataSourceInfo();
		super.simple(dataSourceInfo);
		dataSourceInfo.setKey(this.key);
		return dataSourceInfo;
	}

	@Override
	public MagicEntity copy() {
		DataSourceInfo dataSourceInfo = new DataSourceInfo();
		super.copyTo(dataSourceInfo);
		dataSourceInfo.setUsername(this.username);
		dataSourceInfo.setPassword(this.password);
		dataSourceInfo.setUrl(this.url);
		dataSourceInfo.setDriverClassName(this.driverClassName);
		dataSourceInfo.setType(this.type);
		dataSourceInfo.setMaxRows(this.maxRows);
		dataSourceInfo.setKey(this.key);
		dataSourceInfo.setDbType(this.dbType);
		dataSourceInfo.setDriverVersion(this.driverVersion);
		dataSourceInfo.setExtraProps(this.extraProps);
		return dataSourceInfo;
	}
}

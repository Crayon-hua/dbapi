package com.smartj.dbapi.datasource.spi;

import com.smartj.dbapi.datasource.model.DataSourceInfo;

import java.sql.Connection;

import javax.sql.DataSource;

/**
 * 动态数据源扩展点：允许外部插件（如动态驱动插件）接管数据源创建与连接测试。
 */
public interface DynamicDataSourceProvider {

	/**
	 * 尝试创建数据源，返回 null 表示不适用并回退到默认实现
	 */
	DataSource createDataSource(DataSourceInfo info);

	/**
	 * 尝试直接创建连接（用于连接测试等场景），返回 null 表示不适用
	 */
	Connection getConnection(DataSourceInfo info);
}

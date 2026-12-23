package com.smartj.dbapi.audit.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.audit.config.MagicAuditConfig;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 审计数据源解析：优先使用 dbapi.audit.datasource 指定的动态数据源，否则复用默认数据源。
 */
public class AuditDataSourceResolver {

	private final MagicAuditConfig config;

	private final ObjectProvider<DataSource> dataSourceProvider;

	private final ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider;

	private volatile String databaseProduct;

	public AuditDataSourceResolver(MagicAuditConfig config,
								   ObjectProvider<DataSource> dataSourceProvider,
								   ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider) {
		this.config = config;
		this.dataSourceProvider = dataSourceProvider;
		this.dynamicDataSourceProvider = dynamicDataSourceProvider;
	}

	public DataSource resolveDataSource() {
		MagicDynamicDataSource dynamicDataSource = dynamicDataSourceProvider.getIfAvailable();
		if (StringUtils.isNotBlank(config.getDatasource())) {
			String key = config.getDatasource().trim();
			if (dynamicDataSource != null && dynamicDataSource.containsDataSource(key)) {
				return dynamicDataSource.getDataSource(key).getDataSource();
			}
			throw new IllegalStateException("找不到审计数据源：" + key);
		}
		if (dynamicDataSource != null && !dynamicDataSource.isEmpty() && dynamicDataSource.containsDataSource("")) {
			return dynamicDataSource.getDataSource("").getDataSource();
		}
		DataSource dataSource = dataSourceProvider.getIfAvailable();
		if (dataSource != null) {
			return dataSource;
		}
		if (dynamicDataSource != null && !dynamicDataSource.isEmpty()) {
			try {
				return dynamicDataSource.getDataSource().getDataSource();
			} catch (Exception ignored) {
			}
		}
		throw new IllegalStateException("未配置审计数据源，请配置 spring.datasource 或 dbapi.audit.datasource");
	}

	public JdbcTemplate jdbcTemplate() {
		return new JdbcTemplate(resolveDataSource());
	}

	public String databaseProduct() {
		String product = databaseProduct;
		if (product == null) {
			synchronized (this) {
				product = databaseProduct;
				if (product == null) {
					try (java.sql.Connection connection = resolveDataSource().getConnection()) {
						product = connection.getMetaData().getDatabaseProductName();
					} catch (Exception e) {
						product = "";
					}
					if (product == null) {
						product = "";
					}
					databaseProduct = product;
				}
			}
		}
		return product;
	}

	public boolean hasDataSource() {
		try {
			resolveDataSource();
			return true;
		} catch (Exception e) {
			return false;
		}
	}
}

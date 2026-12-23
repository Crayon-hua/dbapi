package com.smartj.dbapi.driver.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.util.ClassUtils;
import com.smartj.dbapi.datasource.model.DataSourceInfo;
import com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider;
import com.smartj.dbapi.driver.core.ConnectionFactory;
import com.smartj.dbapi.driver.core.DriverBackedDataSource;
import com.smartj.dbapi.driver.store.DriverRegistry;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 使用动态驱动为 dbapi 数据源提供 DataSource 实现。
 */
public class DriverDataSourceProvider implements DynamicDataSourceProvider {

	private static final Logger logger = LoggerFactory.getLogger(DriverDataSourceProvider.class);

	private static final String[] POOL_TYPE_NAMES = new String[]{
			"com.zaxxer.hikari.HikariDataSource",
			"org.apache.tomcat.jdbc.pool.DataSource",
			"org.apache.commons.dbcp2.BasicDataSource"};

	private static final Set<String> RESERVED_PROPS = Set.of(
			"url", "jdbcUrl", "jdbc-url", "username", "user", "password",
			"driverClassName", "driver-class-name", "dataSource", "data-source", "type");

	private final DriverRegistry driverRegistry;

	private final ConnectionFactory connectionFactory;

	public DriverDataSourceProvider(DriverRegistry driverRegistry, ConnectionFactory connectionFactory) {
		this.driverRegistry = driverRegistry;
		this.connectionFactory = connectionFactory;
	}

	@Override
	public DataSource createDataSource(DataSourceInfo info) {
		DriverRegistry.DriverHandle handle = resolveHandle(info);
		if (handle == null) {
			return null;
		}
		DriverBackedDataSource base = new DriverBackedDataSource(
				handle.driver(), info.getUrl(), info.getUsername(), info.getPassword(), info.getExtraProps());
		return wrapPool(info, base);
	}

	@Override
	public Connection getConnection(DataSourceInfo info) {
		DriverRegistry.DriverHandle handle = resolveHandle(info);
		if (handle == null) {
			return null;
		}
		return connectionFactory.open(handle.descriptor().getDbType(), handle.descriptor().getDriverClass(),
				info.getUrl(), info.getUsername(), info.getPassword(), info.getExtraProps());
	}

	private DriverRegistry.DriverHandle resolveHandle(DataSourceInfo info) {
		if (info == null) {
			return null;
		}
		if (StringUtils.isNotBlank(info.getDbType())) {
			DriverRegistry.DriverHandle handle = driverRegistry.get(info.getDbType());
			if (handle != null) {
				return handle;
			}
		}
		if (StringUtils.isNotBlank(info.getDriverClassName())) {
			return driverRegistry.findByDriverClass(info.getDriverClassName().trim());
		}
		return null;
	}

	private DataSource wrapPool(DataSourceInfo info, DataSource base) {
		ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
		Class<?> poolClass = resolvePoolClass(info.getType(), classLoader);
		if (poolClass == null) {
			return base;
		}
		try {
			Object pool = BeanUtils.instantiateClass(poolClass);
			Method setter = findDataSourceSetter(poolClass);
			if (setter == null) {
				return base;
			}
			setter.invoke(pool, base);
			Map<String, Object> props = new HashMap<>();
			if (info.getProperties() != null) {
				info.getProperties().forEach((k, v) -> {
					if (k != null && v != null) {
						props.put(k, v);
					}
				});
			}
			if (info.getExtraProps() != null) {
				info.getExtraProps().forEach((k, v) -> {
					if (k != null && v != null) {
						props.put(k, v);
					}
				});
			}
			props.keySet().removeIf(RESERVED_PROPS::contains);
			if (StringUtils.isNotBlank(info.getKey()) && !props.containsKey("poolName")
					&& poolClass.getName().contains("Hikari")) {
				props.put("poolName", info.getKey());
			}
			if (!props.isEmpty()) {
				Binder binder = new Binder(new MapConfigurationPropertySource(props));
				binder.bind(ConfigurationPropertyName.EMPTY, Bindable.ofInstance(pool));
			}
			return (DataSource) pool;
		} catch (Exception e) {
			logger.warn("数据源[{}]创建连接池[{}]失败，回退为直连模式: {}",
					info.getName(), poolClass.getName(), e.getMessage());
			return base;
		}
	}

	private Class<?> resolvePoolClass(String type, ClassLoader classLoader) {
		if (StringUtils.isNotBlank(type)) {
			try {
				Class<?> clazz = ClassUtils.forName(type.trim(), classLoader);
				if (DataSource.class.isAssignableFrom(clazz)) {
					return clazz;
				}
			} catch (Exception ignored) {
				// 回退到默认连接池探测
			}
		}
		for (String name : POOL_TYPE_NAMES) {
			try {
				return ClassUtils.forName(name, classLoader);
			} catch (Exception ignored) {
				// try next
			}
		}
		return null;
	}

	private Method findDataSourceSetter(Class<?> poolClass) {
		try {
			return poolClass.getMethod("setDataSource", DataSource.class);
		} catch (NoSuchMethodException e) {
			return null;
		}
	}
}

package com.smartj.dbapi.driver.core;

import com.smartj.dbapi.driver.DriverException;
import com.smartj.dbapi.driver.store.DriverRegistry;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 连接工厂：解析动态/内置驱动并直接通过 Driver.connect 建立连接（绕开 DriverManager）。
 */
public class ConnectionFactory {

	private final DriverRegistry driverRegistry;

	private final Map<String, Driver> builtinDriverCache = new ConcurrentHashMap<>();

	public ConnectionFactory(DriverRegistry driverRegistry) {
		this.driverRegistry = driverRegistry;
	}

	public DriverRegistry driverRegistry() {
		return driverRegistry;
	}

	public Driver resolveDriver(String dbType, String driverClassName) {
		if (dbType != null && !dbType.isBlank()) {
			DriverRegistry.DriverHandle handle = driverRegistry.get(dbType);
			if (handle != null) {
				return handle.driver();
			}
		}
		if (driverClassName != null && !driverClassName.isBlank()) {
			DriverRegistry.DriverHandle handle = driverRegistry.findByDriverClass(driverClassName);
			if (handle != null) {
				return handle.driver();
			}
			return builtinDriverCache.computeIfAbsent(driverClassName.trim(), this::instantiateDriver);
		}
		throw new DriverException("未找到驱动，请安装驱动或检查 driverClassName");
	}

	public boolean hasDynamicDriver(String dbType, String driverClassName) {
		if (dbType != null && !dbType.isBlank() && driverRegistry.get(dbType) != null) {
			return true;
		}
		return driverClassName != null && !driverClassName.isBlank()
				&& driverRegistry.findByDriverClass(driverClassName) != null;
	}

	public Connection open(String dbType, String driverClassName, String url, String username, String password, Map<String, Object> extraProps) {
		Driver driver = resolveDriver(dbType, driverClassName);
		Properties props = new Properties();
		if (username != null) {
			props.setProperty("user", username);
		}
		if (password != null) {
			props.setProperty("password", password);
		}
		if (extraProps != null) {
			extraProps.forEach((k, v) -> {
				if (k != null && v != null) {
					props.setProperty(k, String.valueOf(v));
				}
			});
		}
		try {
			Connection connection = driver.connect(url, props);
			if (connection == null) {
				throw new DriverException("驱动拒绝连接: " + url);
			}
			return connection;
		} catch (SQLException e) {
			throw new DriverException("连接失败 [" + url + "]: " + e.getMessage(), e);
		}
	}

	public Map<String, String> buildProps(String username, String password, Map<String, Object> extraProps) {
		Map<String, String> merged = new LinkedHashMap<>();
		if (username != null) {
			merged.put("user", username);
		}
		if (password != null) {
			merged.put("password", password);
		}
		if (extraProps != null) {
			extraProps.forEach((k, v) -> {
				if (k != null && v != null) {
					merged.put(k, String.valueOf(v));
				}
			});
		}
		return merged;
	}

	private Driver instantiateDriver(String className) {
		try {
			Class<?> clazz = Class.forName(className, true, Thread.currentThread().getContextClassLoader());
			Object instance = clazz.getDeclaredConstructor().newInstance();
			if (!(instance instanceof Driver driver)) {
				throw new DriverException("类不是 java.sql.Driver: " + className);
			}
			return driver;
		} catch (ReflectiveOperationException e) {
			throw new DriverException("驱动类加载失败: " + className
					+ "（内置驱动请在应用中声明依赖，动态驱动请通过驱动管理安装）", e);
		}
	}
}

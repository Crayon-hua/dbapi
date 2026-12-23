package com.smartj.dbapi.driver.store;

import com.smartj.dbapi.driver.DriverException;
import com.smartj.dbapi.driver.model.DriverInfo;

import java.sql.Driver;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 动态驱动注册表：dbType -> 已加载的 Driver 实例（来自 DriverStore 的 child-first ClassLoader）。
 */
public class DriverRegistry {

	public record DriverHandle(DriverInfo descriptor, Driver driver, AutoCloseable loader) {
	}

	private final Map<String, DriverHandle> handles = new ConcurrentHashMap<>();

	public void register(DriverHandle handle) {
		DriverHandle old = handles.put(normalize(handle.descriptor().getDbType()), handle);
		closeQuietly(old);
	}

	public void unregister(String type) {
		closeQuietly(handles.remove(normalize(type)));
	}

	public DriverHandle get(String type) {
		return type == null ? null : handles.get(normalize(type));
	}

	public DriverHandle findByDriverClass(String driverClass) {
		if (driverClass == null) {
			return null;
		}
		for (DriverHandle handle : handles.values()) {
			if (driverClass.trim().equals(handle.descriptor().getDriverClass())) {
				return handle;
			}
		}
		return null;
	}

	public Set<String> types() {
		return Set.copyOf(handles.keySet());
	}

	public void clear() {
		handles.keySet().forEach(this::unregister);
	}

	private static void closeQuietly(DriverHandle handle) {
		if (handle != null && handle.loader() != null) {
			try {
				handle.loader().close();
			} catch (Exception ignored) {
				// ignore
			}
		}
	}

	private static String normalize(String type) {
		return type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
	}
}

package com.smartj.dbapi.driver.core;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * 基于动态驱动实例的 DataSource，直接调用 Driver.connect，不依赖 DriverManager 注册。
 */
public class DriverBackedDataSource implements DataSource {

	private final Driver driver;
	private final String url;
	private final String username;
	private final String password;
	private final Map<String, String> properties;

	private PrintWriter logWriter;
	private int loginTimeout;

	public DriverBackedDataSource(Driver driver, String url, String username, String password, Map<String, Object> extraProps) {
		this.driver = driver;
		this.url = url;
		this.username = username;
		this.password = password;
		this.properties = new LinkedHashMap<>();
		if (extraProps != null) {
			extraProps.forEach((k, v) -> {
				if (k != null && v != null) {
					this.properties.put(k, String.valueOf(v));
				}
			});
		}
	}

	@Override
	public Connection getConnection() throws SQLException {
		return connect(this.username, this.password);
	}

	@Override
	public Connection getConnection(String username, String password) throws SQLException {
		return connect(username, password);
	}

	private Connection connect(String username, String password) throws SQLException {
		Properties props = new Properties();
		props.putAll(this.properties);
		if (username != null) {
			props.setProperty("user", username);
		}
		if (password != null) {
			props.setProperty("password", password);
		}
		Connection connection;
		try {
			connection = driver.connect(url, props);
		} catch (SQLException e) {
			throw e;
		} catch (Throwable e) {
			throw new SQLException("驱动连接失败: " + e.getMessage(), e);
		}
		if (connection == null) {
			throw new SQLException("驱动拒绝连接: " + url);
		}
		return connection;
	}

	@Override
	public PrintWriter getLogWriter() {
		return logWriter;
	}

	@Override
	public void setLogWriter(PrintWriter out) {
		this.logWriter = out;
	}

	@Override
	public void setLoginTimeout(int seconds) {
		this.loginTimeout = seconds;
	}

	@Override
	public int getLoginTimeout() {
		return loginTimeout;
	}

	@Override
	public Logger getParentLogger() throws SQLFeatureNotSupportedException {
		throw new SQLFeatureNotSupportedException();
	}

	@Override
	public <T> T unwrap(Class<T> iface) throws SQLException {
		if (iface.isInstance(this)) {
			return iface.cast(this);
		}
		throw new SQLException("Not a wrapper for " + iface);
	}

	@Override
	public boolean isWrapperFor(Class<?> iface) {
		return iface.isInstance(this);
	}
}

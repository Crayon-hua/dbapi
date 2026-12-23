package com.smartj.dbapi.core.servlet;

public interface MagicHttpSession {

	Object getAttribute(String key);

	void setAttribute(String key, Object value);

	<T> T getSession();
}

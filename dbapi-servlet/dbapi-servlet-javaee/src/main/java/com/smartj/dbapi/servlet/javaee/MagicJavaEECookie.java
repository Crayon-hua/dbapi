package com.smartj.dbapi.servlet.javaee;

import com.smartj.dbapi.core.servlet.MagicCookie;

import javax.servlet.http.Cookie;

public class MagicJavaEECookie implements MagicCookie {

	private final Cookie cookie;

	public MagicJavaEECookie(Cookie cookie) {
		this.cookie = cookie;
	}

	@Override
	public String getName() {
		return cookie.getName();
	}

	@Override
	public String getValue() {
		return cookie.getValue();
	}

	@Override
	public <T> T getCookie() {
		return (T) cookie;
	}
}

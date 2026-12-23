package com.smartj.dbapi.mcp.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpInputMessage;
import org.springframework.web.multipart.MultipartRequest;
import com.smartj.dbapi.core.servlet.MagicCookie;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.core.servlet.MagicHttpSession;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.Principal;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

public class McpHttpServletRequest implements MagicHttpServletRequest {

	private final HttpServletRequest request;

	private final MagicHttpSession session = new SimpleSession();

	private final Map<String, Object> fallbackAttributes = new HashMap<>();

	public McpHttpServletRequest(HttpServletRequest request) {
		this.request = request;
	}

	@Override
	public String getHeader(String name) {
		if (request == null || isSensitiveHeader(name)) {
			return null;
		}
		return request.getHeader(name);
	}

	@Override
	public Enumeration<String> getHeaders(String name) {
		if (request == null || isSensitiveHeader(name)) {
			return null;
		}
		return request.getHeaders(name);
	}

	private boolean isSensitiveHeader(String name) {
		if (name == null) {
			return false;
		}
		String normalized = name.trim().toLowerCase();
		return normalized.equals("authorization")
				|| normalized.equals("cookie")
				|| normalized.equals("proxy-authorization")
				|| normalized.equals("x-api-key")
				|| normalized.equals("x-auth-token")
				|| normalized.equals("magic-token")
				|| normalized.equals("mcp-session-id");
	}

	@Override
	public String getRequestURI() {
		return request == null ? null : request.getRequestURI();
	}

	@Override
	public String getMethod() {
		return request == null ? "POST" : request.getMethod();
	}

	@Override
	public void setAttribute(String key, Object value) {
		if (request != null) {
			request.setAttribute(key, value);
		} else {
			fallbackAttributes.put(key, value);
		}
	}

	@Override
	public String[] getParameterValues(String name) {
		return request == null ? null : request.getParameterValues(name);
	}

	@Override
	public Object getAttribute(String name) {
		return request == null ? fallbackAttributes.get(name) : request.getAttribute(name);
	}

	@Override
	public HttpInputMessage getHttpInputMessage() {
		return null;
	}

	@Override
	public String getContentType() {
		return null;
	}

	@Override
	public MagicHttpSession getSession() {
		return session;
	}

	@Override
	public MagicCookie[] getCookies() {
		if (request == null) {
			return new MagicCookie[0];
		}
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return new MagicCookie[0];
		}
		return Arrays.stream(cookies).map(item -> new MagicCookie() {
			@Override
			public String getName() {
				return item.getName();
			}

			@Override
			public String getValue() {
				return item.getValue();
			}

			@Override
			public <T> T getCookie() {
				return (T) item;
			}
		}).toArray(MagicCookie[]::new);
	}

	@Override
	public InputStream getInputStream() throws IOException {
		if (request == null) {
			return new ByteArrayInputStream(new byte[0]);
		}
		return request.getInputStream();
	}

	@Override
	public boolean isMultipart() {
		return false;
	}

	@Override
	public String getRemoteAddr() {
		return request == null ? null : request.getRemoteAddr();
	}

	@Override
	public MultipartRequest resolveMultipart() {
		return null;
	}

	@Override
	public Principal getUserPrincipal() {
		return request == null ? null : request.getUserPrincipal();
	}

	@Override
	public <T> T getRequest() {
		return (T) request;
	}

	private static class SimpleSession implements MagicHttpSession {

		private final Map<String, Object> attributes = new HashMap<>();

		@Override
		public Object getAttribute(String key) {
			return attributes.get(key);
		}

		@Override
		public void setAttribute(String key, Object value) {
			attributes.put(key, value);
		}

		@Override
		public <T> T getSession() {
			return null;
		}
	}
}

package com.smartj.dbapi.mcp.web;

import com.smartj.dbapi.core.servlet.MagicCookie;
import com.smartj.dbapi.core.servlet.MagicHttpServletResponse;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class McpHttpServletResponse implements MagicHttpServletResponse {

	private final Map<String, String> headers = new LinkedHashMap<>();

	private final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

	private String contentType;

	private String characterEncoding;

	@Override
	public void setHeader(String name, String value) {
		headers.put(name, value);
	}

	@Override
	public void addHeader(String name, String value) {
		headers.put(name, value);
	}

	@Override
	public void sendRedirect(String location) throws IOException {
		headers.put("Location", location);
	}

	@Override
	public void addCookie(MagicCookie cookie) {
	}

	@Override
	public void setContentType(String contentType) {
		this.contentType = contentType;
	}

	@Override
	public void setCharacterEncoding(String characterEncoding) {
		this.characterEncoding = characterEncoding;
	}

	@Override
	public OutputStream getOutputStream() throws IOException {
		return outputStream;
	}

	@Override
	public Collection<String> getHeaderNames() {
		return headers.keySet();
	}

	@Override
	public <T> T getResponse() {
		return null;
	}

	public Map<String, String> getHeaders() {
		return headers;
	}

	public String getContentType() {
		return contentType;
	}

	public String getCharacterEncoding() {
		return characterEncoding;
	}

	public byte[] getBody() {
		return outputStream.toByteArray();
	}
}

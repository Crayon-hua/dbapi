package com.smartj.dbapi.datascope.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.datascope.exception.DataScopeDeniedException;
import com.smartj.dbapi.ext.context.Principal;
import com.smartj.dbapi.ext.context.ProjectContext;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 将 rowFilter 中的 #{principal.xxx}/#{project.xxx}/#{request.xxx} 解析为 JDBC 绑定参数。
 */
public class PolicyVariableResolver {

	private static final Pattern PLACEHOLDER = Pattern.compile("#\\{([^}]+)}");

	private final Map<String, Class<?>> classCache = new ConcurrentHashMap<>();

	public static class VariableContext {

		private final Principal principal;

		private final ProjectContext project;

		private final RequestEntity requestEntity;

		private final MagicHttpServletRequest request;

		public VariableContext(Principal principal, ProjectContext project, RequestEntity requestEntity, MagicHttpServletRequest request) {
			this.principal = principal;
			this.project = project;
			this.requestEntity = requestEntity;
			this.request = request;
		}

		public Principal getPrincipal() {
			return principal;
		}

		public ProjectContext getProject() {
			return project;
		}

		public RequestEntity getRequestEntity() {
			return requestEntity;
		}

		public MagicHttpServletRequest getRequest() {
			return request;
		}
	}

	public static class ResolvedFilter {

		private final String sql;

		private final List<Object> parameters;

		public ResolvedFilter(String sql, List<Object> parameters) {
			this.sql = sql;
			this.parameters = parameters;
		}

		public String getSql() {
			return sql;
		}

		public List<Object> getParameters() {
			return parameters;
		}
	}

	public ResolvedFilter resolve(String filter, VariableContext context) {
		if (StringUtils.isBlank(filter)) {
			return new ResolvedFilter("", Collections.emptyList());
		}
		if (filter.contains("${")) {
			throw new DataScopeDeniedException("数据权限过滤条件禁止使用 ${} 拼接");
		}
		Matcher matcher = PLACEHOLDER.matcher(filter);
		StringBuilder sql = new StringBuilder();
		List<Object> parameters = new ArrayList<>();
		int last = 0;
		while (matcher.find()) {
			sql.append(filter, last, matcher.start());
			String path = matcher.group(1).trim();
			Object value = resolveValue(path, context);
			appendValue(sql, parameters, path, value);
			last = matcher.end();
		}
		sql.append(filter.substring(last));
		return new ResolvedFilter(sql.toString(), parameters);
	}

	private void appendValue(StringBuilder sql, List<Object> parameters, String path, Object value) {
		if (value == null) {
			sql.append("NULL");
			return;
		}
		if (value instanceof Collection) {
			Collection<?> collection = (Collection<?>) value;
			if (collection.isEmpty()) {
				sql.append("NULL");
				return;
			}
			int i = 0;
			for (Object item : collection) {
				if (i++ > 0) {
					sql.append(", ");
				}
				sql.append('?');
				parameters.add(item);
			}
			return;
		}
		if (value.getClass().isArray()) {
			int length = Array.getLength(value);
			if (length == 0) {
				sql.append("NULL");
				return;
			}
			for (int i = 0; i < length; i++) {
				if (i > 0) {
					sql.append(", ");
				}
				sql.append('?');
				parameters.add(Array.get(value, i));
			}
			return;
		}
		sql.append('?');
		parameters.add(value);
	}

	private Object resolveValue(String path, VariableContext context) {
		if (StringUtils.isBlank(path)) {
			throw new DataScopeDeniedException("数据权限过滤条件变量不能为空");
		}
		String[] segments = path.split("\\.");
		String rootName = segments[0];
		Object current;
		switch (rootName) {
			case "principal":
				current = context.getPrincipal();
				break;
			case "project":
				current = context.getProject();
				break;
			case "request":
				current = context.getRequest();
				break;
			default:
				throw new DataScopeDeniedException("不支持的数据权限变量来源: " + rootName);
		}
		if (current == null) {
			throw new DataScopeDeniedException("数据权限变量无法解析: " + path);
		}
		for (int i = 1; i < segments.length; i++) {
			if (current == null) {
				throw new DataScopeDeniedException("数据权限变量无法解析: " + path);
			}
			current = readProperty(current, segments[i].trim());
			if (current == null) {
				throw new DataScopeDeniedException("数据权限变量无法解析: " + path);
			}
		}
		return current;
	}

	private Object readProperty(Object target, String name) {
		if (target instanceof Map) {
			Map<?, ?> map = (Map<?, ?>) target;
			if (map.containsKey(name)) {
				return map.get(name);
			}
			for (Map.Entry<?, ?> entry : map.entrySet()) {
				if (entry.getKey() != null && name.equalsIgnoreCase(String.valueOf(entry.getKey()))) {
					return entry.getValue();
				}
			}
			return null;
		}
		if (target instanceof RequestEntity) {
			RequestEntity entity = (RequestEntity) target;
			switch (name) {
				case "requestId":
					return entity.getRequestId();
				case "projectCode":
					return entity.getProjectCode();
				case "parameters":
					return entity.getParameters();
				case "pathVariables":
					return entity.getPathVariables();
				case "headers":
					return entity.getHeaders();
				case "attributes":
					return entity.getAttributes();
				case "method":
					return entity.getRequest() == null ? null : entity.getRequest().getMethod();
				case "uri":
					return entity.getRequest() == null ? null : entity.getRequest().getRequestURI();
				case "remoteAddr":
					return entity.getRequest() == null ? null : entity.getRequest().getRemoteAddr();
				default:
					break;
			}
		}
		if (target instanceof MagicHttpServletRequest) {
			MagicHttpServletRequest request = (MagicHttpServletRequest) target;
			switch (name) {
				case "method":
					return request.getMethod();
				case "uri":
					return request.getRequestURI();
				case "remoteAddr":
					return request.getRemoteAddr();
				case "headers":
					return extractHeaders(request);
				case "parameters":
					return extractParameters(request);
				default:
					if (name.startsWith("header:") || name.startsWith("header.")) {
						return request.getHeader(name.substring(name.indexOf(':') > 0 ? 7 : 7));
					}
					Object attribute = request.getAttribute(name);
					if (attribute != null) {
						return attribute;
					}
					break;
			}
		}
		if (target instanceof ProjectContext) {
			ProjectContext project = (ProjectContext) target;
			switch (name) {
				case "code":
					return project.getCode();
				case "name":
					return project.getName();
				case "basePath":
					return project.getBasePath();
				case "defaultDataSourceKey":
					return project.getDefaultDataSourceKey();
				case "status":
					return project.getStatus();
				default:
					break;
			}
		}
		if (target instanceof Principal) {
			Principal principal = (Principal) target;
			switch (name) {
				case "userId":
					return principal.getUserId();
				case "username":
					return principal.getUsername();
				case "roles":
					return principal.getRoles();
				case "deptIds":
					return principal.getDeptIds();
				case "tenantId":
					return principal.getTenantId();
				case "attributes":
					return principal.getAttributes();
				default:
					if (principal.getAttributes() != null && principal.getAttributes().containsKey(name)) {
						return principal.getAttribute(name);
					}
					break;
			}
		}
		return invokeGetter(target, name);
	}

	private Map<String, Object> extractHeaders(MagicHttpServletRequest request) {
		Map<String, Object> headers = new LinkedHashMap<>();
		try {
			Object raw = request.getRequest();
			if (raw instanceof jakarta.servlet.http.HttpServletRequest) {
				jakarta.servlet.http.HttpServletRequest servletRequest = (jakarta.servlet.http.HttpServletRequest) raw;
				java.util.Enumeration<String> names = servletRequest.getHeaderNames();
				while (names != null && names.hasMoreElements()) {
					String header = names.nextElement();
					headers.put(header, servletRequest.getHeader(header));
				}
			}
		} catch (Throwable ignored) {
		}
		return headers;
	}

	private Map<String, Object> extractParameters(MagicHttpServletRequest request) {
		Map<String, Object> parameters = new LinkedHashMap<>();
		try {
			Object raw = request.getRequest();
			if (raw instanceof jakarta.servlet.http.HttpServletRequest) {
				jakarta.servlet.http.HttpServletRequest servletRequest = (jakarta.servlet.http.HttpServletRequest) raw;
				for (Map.Entry<String, String[]> entry : servletRequest.getParameterMap().entrySet()) {
					String[] values = entry.getValue();
					if (values == null) {
						parameters.put(entry.getKey(), null);
					} else if (values.length == 1) {
						parameters.put(entry.getKey(), values[0]);
					} else {
						parameters.put(entry.getKey(), values);
					}
				}
			}
		} catch (Throwable ignored) {
		}
		return parameters;
	}

	private Object invokeGetter(Object target, String name) {
		String suffix = Character.toUpperCase(name.charAt(0)) + name.substring(1);
		String[] candidates = {"get" + suffix, "is" + suffix, name};
		for (String candidate : candidates) {
			try {
				Method method = findMethod(target.getClass(), candidate);
				if (method != null) {
					method.setAccessible(true);
					return method.invoke(target);
				}
			} catch (Exception e) {
				return null;
			}
		}
		return null;
	}

	private Method findMethod(Class<?> type, String name) {
		Class<?> current = type;
		while (current != null && current != Object.class) {
			for (Method method : current.getMethods()) {
				if (method.getName().equals(name) && method.getParameterCount() == 0) {
					return method;
				}
			}
			current = current.getSuperclass();
		}
		return null;
	}

	public static String normalizeKey(String name) {
		if (name == null) {
			return "";
		}
		return name.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").trim();
	}
}

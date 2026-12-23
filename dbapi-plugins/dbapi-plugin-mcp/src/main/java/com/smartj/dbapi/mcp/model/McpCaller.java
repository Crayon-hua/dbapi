package com.smartj.dbapi.mcp.model;

import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.ext.context.Principal;

import java.lang.reflect.Array;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class McpCaller {

	private final MagicUser magicUser;

	private final Principal principal;

	public McpCaller(MagicUser magicUser, Principal principal) {
		this.magicUser = magicUser;
		this.principal = principal;
	}

	public MagicUser getMagicUser() {
		return magicUser;
	}

	public Principal getPrincipal() {
		return principal;
	}

	public boolean isAuthenticated() {
		return magicUser != null || principal != null;
	}

	public boolean hasAnyRole(Collection<String> required) {
		if (required == null || required.isEmpty()) {
			return true;
		}
		Set<String> roles = principal == null || principal.getRoles() == null
				? Collections.emptySet() : principal.getRoles();
		for (String item : required) {
			if ("*".equals(item) || roles.contains(item)) {
				return true;
			}
		}
		return false;
	}

	public boolean hasAnyPermission(Collection<String> required) {
		if (required == null || required.isEmpty()) {
			return true;
		}
		Set<String> permissions = permissions();
		for (String item : required) {
			if ("*".equals(item) || permissions.contains(item)) {
				return true;
			}
		}
		return false;
	}

	private Set<String> permissions() {
		Set<String> result = new HashSet<>();
		if (principal == null || principal.getAttributes() == null) {
			return result;
		}
		Map<String, Object> attributes = principal.getAttributes();
		collect(attributes.get("permissions"), result);
		collect(attributes.get("permission"), result);
		return result;
	}

	private void collect(Object value, Set<String> result) {
		if (value == null) {
			return;
		}
		if (value instanceof Collection) {
			for (Object item : (Collection<?>) value) {
				if (item != null) {
					result.add(String.valueOf(item).trim());
				}
			}
		} else if (value.getClass().isArray()) {
			int length = Array.getLength(value);
			for (int i = 0; i < length; i++) {
				Object item = Array.get(value, i);
				if (item != null) {
					result.add(String.valueOf(item).trim());
				}
			}
		} else if (value instanceof Map) {
			for (Object item : ((Map<?, ?>) value).keySet()) {
				if (item != null) {
					result.add(String.valueOf(item).trim());
				}
			}
		} else if (value instanceof CharSequence) {
			for (String item : value.toString().split("[,;\\s]+")) {
				if (!item.trim().isEmpty()) {
					result.add(item.trim());
				}
			}
		}
	}
}

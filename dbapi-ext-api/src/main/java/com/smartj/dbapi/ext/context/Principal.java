package com.smartj.dbapi.ext.context;

import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 当前请求的登录主体信息。
 */
public class Principal implements Serializable {

	private String userId;
	private String username;
	private Set<String> roles = new HashSet<>();
	private Set<String> deptIds = new HashSet<>();
	private String tenantId;
	private Map<String, Object> attributes = new HashMap<>();

	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public Set<String> getRoles() {
		return roles;
	}

	public void setRoles(Set<String> roles) {
		this.roles = roles;
	}

	public Set<String> getDeptIds() {
		return deptIds;
	}

	public void setDeptIds(Set<String> deptIds) {
		this.deptIds = deptIds;
	}

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	public Map<String, Object> getAttributes() {
		return attributes;
	}

	public void setAttributes(Map<String, Object> attributes) {
		this.attributes = attributes;
	}

	public Object getAttribute(String name) {
		return attributes == null ? null : attributes.get(name);
	}

	public void setAttribute(String name, Object value) {
		if (attributes == null) {
			attributes = new HashMap<>();
		}
		attributes.put(name, value);
	}

	public boolean hasRole(String role) {
		return roles != null && roles.contains(role);
	}

	public boolean hasDept(String deptId) {
		return deptIds != null && deptIds.contains(deptId);
	}

	public static Principal system() {
		Principal principal = new Principal();
		principal.setUserId("system");
		principal.setUsername("system");
		return principal;
	}
}

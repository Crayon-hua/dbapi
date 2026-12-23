package com.smartj.dbapi.project.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 项目级统一响应格式配置
 */
public class ProjectResponseConfig {

	/**
	 * builtin / template / script
	 */
	private String mode = "builtin";

	private Integer successCode = 1;

	private Integer invalidCode = 0;

	private Integer errorCode = -1;

	/**
	 * 字段名 -> magic-script 表达式
	 */
	private Map<String, String> template;

	/**
	 * script 模式下的 magic-script 表达式
	 */
	private String script;

	/**
	 * 分页结构映射：字段名 -> 表达式（如 total -> data.total, rows -> data.list）
	 */
	private Map<String, String> page;

	public ProjectResponseConfig copy() {
		ProjectResponseConfig copy = new ProjectResponseConfig();
		copy.setMode(this.mode);
		copy.setSuccessCode(this.successCode);
		copy.setInvalidCode(this.invalidCode);
		copy.setErrorCode(this.errorCode);
		copy.setTemplate(this.template == null ? null : new LinkedHashMap<>(this.template));
		copy.setScript(this.script);
		copy.setPage(this.page == null ? null : new LinkedHashMap<>(this.page));
		return copy;
	}

	public String getMode() {
		return mode;
	}

	public void setMode(String mode) {
		this.mode = mode;
	}

	public Integer getSuccessCode() {
		return successCode;
	}

	public void setSuccessCode(Integer successCode) {
		this.successCode = successCode;
	}

	public Integer getInvalidCode() {
		return invalidCode;
	}

	public void setInvalidCode(Integer invalidCode) {
		this.invalidCode = invalidCode;
	}

	public Integer getErrorCode() {
		return errorCode;
	}

	public void setErrorCode(Integer errorCode) {
		this.errorCode = errorCode;
	}

	public Map<String, String> getTemplate() {
		return template;
	}

	public void setTemplate(Map<String, String> template) {
		this.template = template;
	}

	public String getScript() {
		return script;
	}

	public void setScript(String script) {
		this.script = script;
	}

	public Map<String, String> getPage() {
		return page;
	}

	public void setPage(Map<String, String> page) {
		this.page = page;
	}
}

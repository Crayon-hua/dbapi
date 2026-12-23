package com.smartj.dbapi.core.exception;

import com.smartj.dbapi.core.model.JsonCode;

/**
 * 接口验证异常
 *
 * @author mxd
 */
public class ValidateException extends RuntimeException {

	private final JsonCode jsonCode;

	public ValidateException(JsonCode jsonCode, String message) {
		super(message);
		this.jsonCode = jsonCode;
	}

	public JsonCode getJsonCode() {
		return jsonCode;
	}
}

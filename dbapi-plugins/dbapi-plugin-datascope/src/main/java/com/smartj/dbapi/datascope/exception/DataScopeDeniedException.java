package com.smartj.dbapi.datascope.exception;

import com.smartj.dbapi.core.exception.MagicAPIException;

/**
 * 数据权限拒绝/解析失败异常。
 */
public class DataScopeDeniedException extends MagicAPIException {

	public DataScopeDeniedException(String message) {
		super(message);
	}

	public DataScopeDeniedException(String message, Throwable cause) {
		super(message, cause);
	}
}

package com.smartj.dbapi.core.exception;

/**
 * dbapi异常对象
 *
 * @author mxd
 */
public class MagicAPIException extends RuntimeException {

	public MagicAPIException(String message) {
		super(message);
	}

	public MagicAPIException(String message, Throwable cause) {
		super(message, cause);
	}
}

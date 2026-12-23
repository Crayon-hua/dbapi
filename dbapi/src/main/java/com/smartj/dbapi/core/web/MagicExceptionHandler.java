package com.smartj.dbapi.core.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.JsonBean;

/**
 * dbapi接口异常处理器
 *
 * @author mxd
 */
public interface MagicExceptionHandler {

	Logger logger = LoggerFactory.getLogger(MagicExceptionHandler.class);

	/**
	 * dbapi中的接口异常处理
	 *
	 * @param e 异常对象
	 * @return 返回json对象
	 */
	@ExceptionHandler(Exception.class)
	@ResponseBody
	default Object exceptionHandler(Exception e) {
		logger.error("dbapi调用接口出错", e);
		return new JsonBean<>(-1, e.getMessage());
	}

	/**
	 * dbapi中的接口异常处理
	 *
	 * @param e 异常对象
	 * @return 返回json对象
	 */
	@ExceptionHandler(InvalidArgumentException.class)
	@ResponseBody
	default Object exceptionHandler(InvalidArgumentException e) {
		return new JsonBean<>(e.getCode(), e.getMessage());
	}
}

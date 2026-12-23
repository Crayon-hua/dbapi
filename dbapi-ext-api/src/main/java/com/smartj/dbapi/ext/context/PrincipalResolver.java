package com.smartj.dbapi.ext.context;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 请求主体解析 SPI。
 */
public interface PrincipalResolver {

	/**
	 * 解析当前请求的登录主体，无法解析时返回 null。
	 */
	Principal resolve(HttpServletRequest request);
}

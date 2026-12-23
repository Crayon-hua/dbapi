package com.smartj.dbapi.core.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import com.smartj.dbapi.core.annotation.Valid;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.core.servlet.MagicHttpServletResponse;

import java.util.Map;

/**
 * 请求入口处理
 *
 * @author mxd
 */
public class RequestHandler extends MagicController {

	private final ApiExecutor executor;

	public RequestHandler(MagicConfiguration configuration, RequestMagicDynamicRegistry requestMagicDynamicRegistry) {
		super(configuration);
		this.executor = new ApiExecutor(configuration, requestMagicDynamicRegistry);
	}

	/**
	 * 测试入口、实际请求入口
	 */
	@ResponseBody
	@Valid(requireLogin = false)
	public Object invoke(MagicHttpServletRequest request, MagicHttpServletResponse response,
						 @PathVariable(required = false) Map<String, Object> pathVariables,
						 @RequestHeader(required = false) Map<String, Object> defaultHeaders,
						 @RequestParam(required = false) Map<String, Object> parameters) throws Throwable {
		return executor.invoke(request, response, pathVariables, defaultHeaders, parameters);
	}

	public ApiExecutor getExecutor() {
		return executor;
	}
}

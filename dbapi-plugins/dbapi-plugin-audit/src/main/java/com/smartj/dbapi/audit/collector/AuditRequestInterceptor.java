package com.smartj.dbapi.audit.collector;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.audit.support.AuditActorUtils;
import com.smartj.dbapi.audit.support.AuditConstants;
import com.smartj.dbapi.audit.support.AuditSqlUtils;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.interceptor.RequestInterceptor;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;

/**
 * API 请求审计采集器（同时承接 MCP 调用复用 ApiExecutor 的链路）。
 */
public class AuditRequestInterceptor implements RequestInterceptor {

	private static final Logger logger = LoggerFactory.getLogger(AuditRequestInterceptor.class);

	private final AuditRecorder recorder;

	public AuditRequestInterceptor(AuditRecorder recorder) {
		this.recorder = recorder;
	}

	@Override
	public Object preHandle(RequestEntity requestEntity) {
		return null;
	}

	@Override
	public void afterCompletion(RequestEntity requestEntity, Object returnValue, Throwable throwable) {
		if (!recorder.isEnabled() || requestEntity == null) {
			return;
		}
		try {
			AuditEvent event = new AuditEvent();
			event.setTraceId(requestEntity.getRequestId());
			event.setProjectCode(requestEntity.getProjectCode());
			String source = attribute(requestEntity, AuditConstants.ATTR_SOURCE);
			if (StringUtils.isBlank(source)) {
				source = AuditConstants.SOURCE_API;
			}
			event.setSource(source);
			String category = attribute(requestEntity, AuditConstants.ATTR_CATEGORY);
			if (StringUtils.isBlank(category)) {
				category = AuditConstants.SOURCE_MCP.equals(source)
						? AuditConstants.CATEGORY_MCP : AuditConstants.CATEGORY_API;
			}
			event.setCategory(category);
			MagicHttpServletRequest request = requestEntity.getRequest();
			String method = attribute(requestEntity, AuditConstants.ATTR_METHOD);
			if (StringUtils.isBlank(method)) {
				method = request == null ? null : request.getMethod();
			}
			event.setMethod(method);
			event.setPath(request == null ? null : request.getRequestURI());
			String operation = attribute(requestEntity, AuditConstants.ATTR_OPERATION);
			if (StringUtils.isBlank(operation)) {
				operation = AuditConstants.SOURCE_MCP.equals(source) ? "CALL" : AuditSqlUtils.httpOperation(method);
			}
			event.setOperation(operation);
			ApiInfo info = requestEntity.getApiInfo();
			if (info != null) {
				event.setApiId(info.getId());
				event.setApiName(info.getName());
			}
			AuditActorUtils.applyActor(event, requestEntity);
			event.setClientIp(AuditSqlUtils.clientIp(request));
			event.setDurationMs(Math.max(0L, System.currentTimeMillis() - requestEntity.getRequestTime()));
			event.setStatus(throwable == null ? AuditConstants.STATUS_SUCCESS : AuditConstants.STATUS_FAIL);
			event.setErrorMessage(AuditSqlUtils.errorMessage(throwable));
			if (requestEntity.isRequestedFromTest()) {
				event.setDetailJson("{\"requestedFromTest\":true}");
			}
			recorder.record(event);
		} catch (Throwable e) {
			logger.warn("记录API请求审计事件失败", e);
		}
	}

	private String attribute(RequestEntity requestEntity, String key) {
		Object value = requestEntity.getAttribute(key);
		return value == null ? null : String.valueOf(value);
	}
}

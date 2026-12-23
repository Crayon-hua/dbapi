package com.smartj.dbapi.audit.collector;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;
import com.smartj.dbapi.audit.config.MagicAuditConfig;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.audit.support.AuditActorUtils;
import com.smartj.dbapi.audit.support.AuditConstants;
import com.smartj.dbapi.audit.support.AuditSqlUtils;
import com.smartj.dbapi.core.config.MagicAPIProperties;

import java.util.Locale;
import java.util.UUID;

/**
 * 工作台控制器操作审计采集器。
 */
public class AuditWorkbenchInterceptor implements HandlerInterceptor {

	private static final Logger logger = LoggerFactory.getLogger(AuditWorkbenchInterceptor.class);

	private static final String START_ATTRIBUTE = "MAGIC_AUDIT_WORKBENCH_START";

	private final AuditRecorder recorder;

	private final MagicAuditConfig config;

	private final MagicAPIProperties properties;

	public AuditWorkbenchInterceptor(AuditRecorder recorder, MagicAuditConfig config, MagicAPIProperties properties) {
		this.recorder = recorder;
		this.config = config;
		this.properties = properties;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (recorder.isEnabled()) {
			request.setAttribute(START_ATTRIBUTE, System.currentTimeMillis());
		}
		return true;
	}

	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
		if (!recorder.isEnabled()) {
			return;
		}
		try {
			String webBase = StringUtils.isBlank(properties.getWeb()) ? "/dbapi/web" : properties.getWeb();
			String path = request.getRequestURI();
			String contextPath = request.getContextPath();
			String requestPath = path;
			if (StringUtils.isNotBlank(contextPath) && requestPath.startsWith(contextPath)) {
				requestPath = requestPath.substring(contextPath.length());
			}
			if (!requestPath.startsWith(webBase + "/")) {
				return;
			}
			String relative = requestPath.substring(webBase.length());
			Action action = resolve(relative, request.getMethod());
			if (action == null) {
				return;
			}
			Object start = request.getAttribute(START_ATTRIBUTE);
			long startTime = start instanceof Long ? (Long) start : System.currentTimeMillis();
			AuditEvent event = new AuditEvent();
			event.setId(UUID.randomUUID().toString().replace("-", ""));
			event.setTraceId(UUID.randomUUID().toString().replace("-", ""));
			event.setCategory(action.category);
			event.setOperation(action.operation);
			event.setSource(AuditConstants.SOURCE_WORKBENCH);
			event.setMethod(request.getMethod());
			event.setPath(requestPath);
			event.setClientIp(AuditSqlUtils.clientIp(request));
			AuditActorUtils.applyActor(event, request);
			event.setDurationMs(Math.max(0L, System.currentTimeMillis() - startTime));
			int httpStatus = response == null ? 200 : response.getStatus();
			if (ex != null) {
				String message = AuditSqlUtils.errorMessage(ex);
				boolean denied = message != null && (message.contains("无权限") || message.contains("PERMISSION"));
				event.setStatus(denied ? AuditConstants.STATUS_DENIED : AuditConstants.STATUS_FAIL);
				event.setErrorMessage(message);
			} else if (httpStatus >= 400) {
				event.setStatus(AuditConstants.STATUS_FAIL);
				event.setErrorMessage("HTTP " + httpStatus);
			} else {
				event.setStatus(AuditConstants.STATUS_SUCCESS);
			}
			event.setDetailJson("{\"endpoint\":\"" + escapeJson(relative) + "\"}");
			recorder.record(event);
		} catch (Throwable e) {
			logger.warn("记录工作台审计事件失败", e);
		} finally {
			request.removeAttribute(START_ATTRIBUTE);
		}
	}

	private String escapeJson(String value) {
		if (value == null) {
			return "";
		}
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	private Action resolve(String relative, String method) {
		if (relative == null) {
			return null;
		}
		String upperMethod = method == null ? "" : method.toUpperCase(Locale.ROOT);
		if ("/login".equals(relative)) {
			return new Action(AuditConstants.CATEGORY_AUTH, "LOGIN");
		}
		if ("/logout".equals(relative)) {
			return new Action(AuditConstants.CATEGORY_AUTH, "LOGOUT");
		}
		if (relative.startsWith("/audit")) {
			return null;
		}
		if (relative.startsWith("/resource")) {
			if (relative.contains("/file/") && relative.endsWith("/save")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "SAVE");
			}
			if (relative.startsWith("/resource/folder/save")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "SAVE");
			}
			if (relative.startsWith("/resource/folder/copy")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "COPY");
			}
			if (relative.startsWith("/resource/delete")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "DELETE");
			}
			if (relative.startsWith("/resource/move")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "MOVE");
			}
			if (relative.startsWith("/resource/lock")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "LOCK");
			}
			if (relative.startsWith("/resource/unlock")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "UNLOCK");
			}
			if (!"GET".equals(upperMethod) && relative.endsWith("/save")) {
				return new Action(AuditConstants.CATEGORY_WORKBENCH, "SAVE");
			}
			return null;
		}
		if (relative.startsWith("/datasource")) {
			if (relative.contains("/jdbc/test") || relative.contains("/test")) {
				return new Action(AuditConstants.CATEGORY_CONFIG, "TEST");
			}
			if (relative.endsWith("/save")) {
				return new Action(AuditConstants.CATEGORY_CONFIG, "SAVE");
			}
			if (relative.endsWith("/delete")) {
				return new Action(AuditConstants.CATEGORY_CONFIG, "DELETE");
			}
			if (!"GET".equals(upperMethod) && relative.startsWith("/datasource/save")) {
				return new Action(AuditConstants.CATEGORY_CONFIG, "SAVE");
			}
			return null;
		}
		if (relative.startsWith("/project")) {
			if (relative.endsWith("/save")) {
				return new Action(AuditConstants.CATEGORY_CONFIG, "SAVE");
			}
			if (relative.endsWith("/delete")) {
				return new Action(AuditConstants.CATEGORY_CONFIG, "DELETE");
			}
			return null;
		}
		if (relative.startsWith("/driver")) {
			if ("DELETE".equals(upperMethod) && "/driver".equals(relative)) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "DELETE");
			}
			if (relative.endsWith("/enable")) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "ENABLE");
			}
			if (relative.endsWith("/disable")) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "DISABLE");
			}
			if (relative.endsWith("/download")) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "INSTALL");
			}
			if (relative.endsWith("/upload")) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "UPLOAD");
			}
			if (relative.endsWith("/update")) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "UPDATE");
			}
			if (relative.endsWith("/sync-catalog")) {
				return new Action(AuditConstants.CATEGORY_DRIVER, "SYNC");
			}
			return null;
		}
		if (relative.startsWith("/plugin") || relative.startsWith("/market")) {
			if ("GET".equals(upperMethod)) {
				return null;
			}
			String lower = relative.toLowerCase(Locale.ROOT);
			String operation = "UPDATE";
			if (lower.contains("install")) {
				operation = "INSTALL";
			} else if (lower.contains("uninstall")) {
				operation = "UNINSTALL";
			} else if (lower.contains("enable")) {
				operation = "ENABLE";
			} else if (lower.contains("disable")) {
				operation = "DISABLE";
			} else if (lower.contains("upgrade")) {
				operation = "UPGRADE";
			} else if (lower.contains("upload")) {
				operation = "UPLOAD";
			}
			return new Action(AuditConstants.CATEGORY_PLUGIN, operation);
		}
		if (relative.startsWith("/datascope") || relative.startsWith("/policy")) {
			if ("GET".equals(upperMethod)) {
				return null;
			}
			String lower = relative.toLowerCase(Locale.ROOT);
			String operation = "SAVE";
			if (lower.contains("delete")) {
				operation = "DELETE";
			} else if (lower.contains("test")) {
				operation = "TEST";
			} else if (lower.contains("refresh")) {
				operation = "REFRESH";
			} else if (lower.contains("enable")) {
				operation = "ENABLE";
			} else if (lower.contains("disable")) {
				operation = "DISABLE";
			}
			return new Action(AuditConstants.CATEGORY_DATASCOPE, operation);
		}
		if (relative.startsWith("/metadata")) {
			if ("GET".equals(upperMethod)) {
				return null;
			}
			String operation = relative.toLowerCase(Locale.ROOT).contains("refresh") ? "REFRESH" : "QUERY";
			return new Action(AuditConstants.CATEGORY_CONFIG, operation);
		}
		return null;
	}

	private static class Action {

		private final String category;

		private final String operation;

		private Action(String category, String operation) {
			this.category = category;
			this.operation = operation;
		}
	}
}

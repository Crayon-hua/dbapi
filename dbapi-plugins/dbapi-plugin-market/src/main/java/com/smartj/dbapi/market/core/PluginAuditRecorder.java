package com.smartj.dbapi.market.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.utils.JsonUtils;
import com.smartj.dbapi.utils.WebUtils;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 插件生命周期审计：审计插件可选，存在 auditRecorder Bean 时写入 PLUGIN 类别事件。
 */
public class PluginAuditRecorder {

	private static final Logger logger = LoggerFactory.getLogger(PluginAuditRecorder.class);

	private static final String CATEGORY_PLUGIN = "PLUGIN";

	private final ApplicationContext applicationContext;

	private volatile Object recorder;

	private volatile Method recordMethod;

	public PluginAuditRecorder(ApplicationContext applicationContext) {
		this.applicationContext = applicationContext;
	}

	public void record(String operation, String pluginId, String version, String source, String sha256,
					   boolean success, String errorMessage) {
		try {
			Object target = resolveRecorder();
			if (target == null) {
				return;
			}
			AuditEvent event = new AuditEvent();
			event.setCategory(CATEGORY_PLUGIN);
			event.setOperation(operation);
			event.setSource("WORKBENCH");
			event.setApiId(pluginId);
			event.setApiName(version);
			event.setStatus(success ? "SUCCESS" : "FAIL");
			event.setErrorMessage(errorMessage);
			Map<String, Object> detail = new LinkedHashMap<>();
			detail.put("id", pluginId);
			detail.put("version", version);
			detail.put("source", source);
			detail.put("sha256", sha256);
			event.setDetailJson(JsonUtils.toJsonStringWithoutPretty(detail));
			applyRequestContext(event);
			resolveRecordMethod().invoke(target, event);
		} catch (Throwable e) {
			logger.warn("记录插件审计事件失败：operation={}, id={}", operation, pluginId, e);
		}
	}

	private Object resolveRecorder() {
		Object current = recorder;
		if (current != null) {
			return current;
		}
		try {
			if (applicationContext.containsBean("auditRecorder")) {
				current = applicationContext.getBean("auditRecorder");
				recorder = current;
			}
		} catch (Exception e) {
			logger.debug("获取 auditRecorder 失败", e);
		}
		return current;
	}

	private Method resolveRecordMethod() throws NoSuchMethodException {
		Method current = recordMethod;
		if (current != null) {
			return current;
		}
		current = recorder.getClass().getMethod("record", AuditEvent.class);
		recordMethod = current;
		return current;
	}

	private void applyRequestContext(AuditEvent event) {
		try {
			if (WebUtils.magicRequestContextHolder == null) {
				return;
			}
			MagicHttpServletRequest request = WebUtils.magicRequestContextHolder.getRequest();
			if (request == null) {
				return;
			}
			event.setMethod(request.getMethod());
			event.setPath(request.getRequestURI());
			Object user = request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
			if (user instanceof MagicUser) {
				MagicUser magicUser = (MagicUser) user;
				event.setActorId(magicUser.getId());
				event.setActorName(magicUser.getUsername());
			}
		} catch (Throwable e) {
			logger.debug("解析插件审计请求上下文失败", e);
		}
	}
}

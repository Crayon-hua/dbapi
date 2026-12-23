package com.smartj.dbapi.audit.support;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.ext.context.Principal;

/**
 * 审计操作人解析工具。
 */
public final class AuditActorUtils {

	private AuditActorUtils() {
	}

	public static void applyActor(AuditEvent event, RequestEntity requestEntity) {
		if (requestEntity == null) {
			return;
		}
		Principal principal = requestEntity.getPrincipal();
		if (principal != null) {
			if (StringUtils.isNotBlank(principal.getUserId())) {
				event.setActorId(principal.getUserId());
			}
			if (StringUtils.isNotBlank(principal.getUsername())) {
				event.setActorName(principal.getUsername());
			}
		}
		if (StringUtils.isBlank(event.getActorId()) && StringUtils.isBlank(event.getActorName())) {
			MagicHttpServletRequest request = requestEntity.getRequest();
			if (request != null) {
				Object user = request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
				if (user instanceof MagicUser) {
					applyMagicUser(event, (MagicUser) user);
				}
			}
		}
	}

	public static void applyActor(AuditEvent event, MagicHttpServletRequest request) {
		if (request == null) {
			return;
		}
		Object user = request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
		if (user instanceof MagicUser) {
			applyMagicUser(event, (MagicUser) user);
		}
	}

	public static void applyActor(AuditEvent event, HttpServletRequest request) {
		if (request == null) {
			return;
		}
		Object user = request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
		if (user instanceof MagicUser) {
			applyMagicUser(event, (MagicUser) user);
			return;
		}
		String username = request.getParameter("username");
		if (StringUtils.isNotBlank(username)) {
			event.setActorName(username);
		}
	}

	private static void applyMagicUser(AuditEvent event, MagicUser user) {
		if (StringUtils.isNotBlank(user.getId())) {
			event.setActorId(user.getId());
		}
		if (StringUtils.isNotBlank(user.getUsername())) {
			event.setActorName(user.getUsername());
		}
	}
}

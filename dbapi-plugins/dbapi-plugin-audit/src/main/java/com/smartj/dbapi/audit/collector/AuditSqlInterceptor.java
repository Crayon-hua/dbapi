package com.smartj.dbapi.audit.collector;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.smartj.dbapi.audit.config.MagicAuditConfig;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.audit.support.AuditActorUtils;
import com.smartj.dbapi.audit.support.AuditConstants;
import com.smartj.dbapi.audit.support.AuditMaskUtils;
import com.smartj.dbapi.audit.support.AuditSqlUtils;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.modules.db.BoundSql;
import com.smartj.dbapi.modules.db.SQLModule;
import com.smartj.dbapi.modules.db.inteceptor.SQLInterceptor;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * SQL 级审计采集器。
 */
public class AuditSqlInterceptor implements SQLInterceptor {

	private static final Logger logger = LoggerFactory.getLogger(AuditSqlInterceptor.class);

	private final AuditRecorder recorder;

	private final MagicAuditConfig config;

	private final Map<BoundSql, Long> startTimes = Collections.synchronizedMap(new WeakHashMap<>());

	public AuditSqlInterceptor(AuditRecorder recorder, MagicAuditConfig config) {
		this.recorder = recorder;
		this.config = config;
	}

	@Override
	public void preHandle(BoundSql boundSql, RequestEntity requestEntity) {
		if (!recorder.isEnabled() || boundSql == null) {
			return;
		}
		startTimes.put(boundSql, System.currentTimeMillis());
	}

	@Override
	public Object postHandle(BoundSql boundSql, Object result, RequestEntity requestEntity) {
		record(boundSql, requestEntity, result, null, startTimes.remove(boundSql));
		return result;
	}

	@Override
	public void handleException(BoundSql boundSql, Throwable throwable, RequestEntity requestEntity) {
		record(boundSql, requestEntity, null, throwable, startTimes.remove(boundSql));
	}

	private void record(BoundSql boundSql, RequestEntity requestEntity, Object result, Throwable throwable, Long startTime) {
		if (!recorder.isEnabled() || boundSql == null) {
			return;
		}
		try {
			AuditEvent event = new AuditEvent();
			event.setCategory(AuditConstants.CATEGORY_SQL);
			String sql = boundSql.getSql();
			event.setSqlFingerprint(AuditSqlUtils.fingerprint(sql));
			event.setOperation(AuditSqlUtils.sqlOperation(sql));
			event.setTables(AuditSqlUtils.extractTables(sql));
			if (config.getSql().isRecord()) {
				event.setSqlText(AuditMaskUtils.truncate(sql, config.getSql().getMaxLength()));
			}
			SQLModule sqlModule = boundSql.getSqlModule();
			if (sqlModule != null) {
				String dataSourceKey = sqlModule.getDataSourceKey();
				event.setDatasourceKey(StringUtils.isNotBlank(dataSourceKey) ? dataSourceKey : sqlModule.getDataSourceName());
			}
			Object[] parameters = boundSql.getParameters();
			if (parameters != null && parameters.length > 0) {
				event.setParamsJson(AuditMaskUtils.toMaskedJson(parameters, config.getMaskKeys()));
			}
			if (requestEntity != null) {
				event.setTraceId(requestEntity.getRequestId());
				event.setProjectCode(requestEntity.getProjectCode());
				String source = attribute(requestEntity, AuditConstants.ATTR_SOURCE);
				event.setSource(StringUtils.isBlank(source) ? AuditConstants.SOURCE_API : source);
				MagicHttpServletRequest request = requestEntity.getRequest();
				if (request != null) {
					event.setMethod(request.getMethod());
					event.setPath(request.getRequestURI());
				}
				event.setClientIp(AuditSqlUtils.clientIp(request));
				ApiInfo info = requestEntity.getApiInfo();
				if (info != null) {
					event.setApiId(info.getId());
					event.setApiName(info.getName());
				}
				AuditActorUtils.applyActor(event, requestEntity);
			} else {
				event.setSource(AuditConstants.SOURCE_SYSTEM);
				if (sqlModule != null) {
					event.setProjectCode(sqlModule.getProjectCode());
				}
			}
			event.setAffectedRows(AuditSqlUtils.affectedRows(result));
			if (startTime != null) {
				event.setDurationMs(Math.max(0L, System.currentTimeMillis() - startTime));
			}
			event.setStatus(throwable == null ? AuditConstants.STATUS_SUCCESS : AuditConstants.STATUS_FAIL);
			event.setErrorMessage(AuditSqlUtils.errorMessage(throwable));
			recorder.record(event);
		} catch (Throwable e) {
			logger.warn("记录SQL审计事件失败", e);
		}
	}

	private String attribute(RequestEntity requestEntity, String key) {
		Object value = requestEntity.getAttribute(key);
		return value == null ? null : String.valueOf(value);
	}
}

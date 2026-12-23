package com.smartj.dbapi.datascope.collector;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.audit.support.AuditActorUtils;
import com.smartj.dbapi.audit.support.AuditConstants;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.datascope.config.MagicDatascopeConfig;
import com.smartj.dbapi.datascope.exception.DataScopeDeniedException;
import com.smartj.dbapi.datascope.service.DataScopeSqlRewriter;
import com.smartj.dbapi.datascope.service.MaskingService;
import com.smartj.dbapi.datascope.service.PolicyEngine;
import com.smartj.dbapi.datascope.service.PolicyVariableResolver;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.ext.context.Principal;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.modules.db.BoundSql;
import com.smartj.dbapi.modules.db.SQLModule;
import com.smartj.dbapi.modules.db.inteceptor.SQLInterceptor;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 数据权限 SQL 拦截器：preHandle 改写 SQL 并记录脱敏计划，postHandle 对结果脱敏。
 */
public class DataScopeSqlInterceptor implements SQLInterceptor {

	private static final Logger logger = LoggerFactory.getLogger(DataScopeSqlInterceptor.class);

	private final MagicDatascopeConfig config;

	private final PolicyEngine policyEngine;

	private final DataScopeSqlRewriter rewriter;

	private final MaskingService maskingService;

	private final ObjectProvider<AuditRecorder> recorderProvider;

	private final Map<BoundSql, MaskingService.MaskPlan> maskPlans = Collections.synchronizedMap(new WeakHashMap<>());

	public DataScopeSqlInterceptor(MagicDatascopeConfig config, PolicyEngine policyEngine, DataScopeSqlRewriter rewriter,
								   MaskingService maskingService, ObjectProvider<AuditRecorder> recorderProvider) {
		this.config = config;
		this.policyEngine = policyEngine;
		this.rewriter = rewriter;
		this.maskingService = maskingService;
		this.recorderProvider = recorderProvider;
	}

	@Override
	public void preHandle(BoundSql boundSql, RequestEntity requestEntity) {
		if (!config.isEnable() || boundSql == null) {
			return;
		}
		RequestEntity entity = requestEntity != null ? requestEntity : RequestContextHolder.current();
		SQLModule sqlModule = boundSql.getSqlModule();
		String projectCode = resolveProjectCode(entity, sqlModule);
		String datasourceKey = sqlModule == null ? "" : StringUtils.defaultString(sqlModule.getDataSourceKey());
		Principal principal = entity == null ? null : entity.getPrincipal();
		MagicHttpServletRequest request = entity == null ? null : entity.getRequest();
		PolicyEngine.PolicyTemplate template = policyEngine.template(projectCode, datasourceKey, principal, entity, request);
		if (template == null || !template.hasApplicablePolicies()) {
			return;
		}
		PolicyVariableResolver.VariableContext variables = new PolicyVariableResolver.VariableContext(
				principal,
				entity == null ? null : entity.getProject(),
				entity,
				request
		);
		Object[] rawParameters = boundSql.getParameters();
		List<Object> parameters = rawParameters == null ? new ArrayList<>()
				: new ArrayList<>(Arrays.asList(rawParameters));
		String originalSql = boundSql.getSql();
		boundSql.setCacheKeySuffix(template.getFingerprint());
		try {
			DataScopeSqlRewriter.RewriteResult result = rewriter.rewrite(originalSql, parameters, template, variables, config);
			if (result.isSkipped()) {
				maskPlans.remove(boundSql);
				audit(entity, projectCode, datasourceKey, template, originalSql, AuditConstants.STATUS_SUCCESS, "SKIP",
						result.getTables(), result.getHits(), result.getSkipReason(), null);
				return;
			}
			if (result.isModified()) {
				boundSql.setSql(result.getSql());
				boundSql.setParameters(result.getParameters());
			}
			if (!result.getMaskPlan().isEmpty()) {
				maskPlans.put(boundSql, result.getMaskPlan());
			} else {
				maskPlans.remove(boundSql);
			}
			if (result.isModified() || !result.getMaskPlan().isEmpty()) {
				audit(entity, projectCode, datasourceKey, template, originalSql, AuditConstants.STATUS_SUCCESS, "REWRITE",
						result.getTables(), result.getHits(), null, null);
			}
		} catch (DataScopeDeniedException e) {
			maskPlans.remove(boundSql);
			audit(entity, projectCode, datasourceKey, template, originalSql, AuditConstants.STATUS_DENIED, "DENY",
					null, null, null, e.getMessage());
			throw e;
		}
	}

	@Override
	public Object postHandle(BoundSql boundSql, Object result, RequestEntity requestEntity) {
		if (boundSql == null) {
			return result;
		}
		MaskingService.MaskPlan plan = maskPlans.remove(boundSql);
		if (plan == null || plan.isEmpty()) {
			return result;
		}
		RequestEntity entity = requestEntity != null ? requestEntity : RequestContextHolder.current();
		String projectCode = resolveProjectCode(entity, boundSql.getSqlModule());
		String datasourceKey = boundSql.getSqlModule() == null ? "" : StringUtils.defaultString(boundSql.getSqlModule().getDataSourceKey());
		try {
			return maskingService.applyMasking(result, plan);
		} catch (Throwable e) {
			logger.warn("数据脱敏失败，拒绝返回未脱敏结果：{}", e.getMessage(), e);
			try {
				audit(entity, projectCode, datasourceKey, null, boundSql.getSql(), AuditConstants.STATUS_DENIED,
						"MASK_FAIL", null, null, "MASKING_FAILED", e.getMessage());
			} catch (Throwable ignored) {
			}
			throw new DataScopeDeniedException("数据脱敏失败，已拒绝返回结果", e);
		}
	}

	@Override
	public void handleException(BoundSql boundSql, Throwable throwable, RequestEntity requestEntity) {
		if (boundSql != null) {
			maskPlans.remove(boundSql);
		}
	}

	private String resolveProjectCode(RequestEntity entity, SQLModule sqlModule) {
		if (entity != null && StringUtils.isNotBlank(entity.getProjectCode())) {
			return entity.getProjectCode();
		}
		ProjectContext project = entity == null ? null : entity.getProject();
		if (project != null && StringUtils.isNotBlank(project.getCode())) {
			return project.getCode();
		}
		if (sqlModule != null && StringUtils.isNotBlank(sqlModule.getProjectCode())) {
			return sqlModule.getProjectCode();
		}
		return null;
	}

	private void audit(RequestEntity entity, String projectCode, String datasourceKey, PolicyEngine.PolicyTemplate template,
					   String sql, String status, String operation, List<String> tables, List<String> hits,
					   String reason, String errorMessage) {
		try {
			AuditRecorder recorder = recorderProvider.getIfAvailable();
			if (recorder == null || !recorder.isEnabled()) {
				return;
			}
			AuditEvent event = new AuditEvent();
			event.setCategory(AuditConstants.CATEGORY_DATASCOPE);
			event.setOperation(operation);
			event.setStatus(status);
			event.setProjectCode(projectCode);
			event.setDatasourceKey(datasourceKey);
			event.setSqlText(StringUtils.abbreviate(sql, 4000));
			event.setSqlFingerprint(template == null ? null : template.getFingerprint());
			event.setErrorMessage(errorMessage);
			Map<String, Object> detail = new LinkedHashMap<>();
			if (template != null) {
				detail.put("fingerprint", template.getFingerprint());
			}
			if (tables != null && !tables.isEmpty()) {
				detail.put("tables", tables);
			}
			if (hits != null && !hits.isEmpty()) {
				detail.put("hits", hits);
			}
			if (StringUtils.isNotBlank(reason)) {
				detail.put("reason", reason);
			}
			event.setDetailJson(JsonUtils.toJsonStringWithoutLog(detail));
			if (entity != null) {
				event.setTraceId(entity.getRequestId());
				String source = attribute(entity, AuditConstants.ATTR_SOURCE);
				event.setSource(StringUtils.isBlank(source) ? AuditConstants.SOURCE_API : source);
				String method = attribute(entity, AuditConstants.ATTR_METHOD);
				MagicHttpServletRequest request = entity.getRequest();
				if (request != null) {
					event.setMethod(StringUtils.isBlank(method) ? request.getMethod() : method);
					event.setPath(request.getRequestURI());
					if (StringUtils.isBlank(event.getClientIp())) {
						event.setClientIp(request.getRemoteAddr());
					}
				} else if (StringUtils.isNotBlank(method)) {
					event.setMethod(method);
				}
				ApiInfo info = entity.getApiInfo();
				if (info != null) {
					event.setApiId(info.getId());
					event.setApiName(info.getName());
				}
				AuditActorUtils.applyActor(event, entity);
			} else {
				event.setSource(AuditConstants.SOURCE_SYSTEM);
			}
			recorder.record(event);
		} catch (Throwable e) {
			logger.warn("记录数据权限审计事件失败", e);
		}
	}

	private String attribute(RequestEntity entity, String key) {
		Object value = entity.getAttribute(key);
		return value == null ? null : String.valueOf(value);
	}

	private static final class RequestContextHolder {
		static RequestEntity current() {
			return com.smartj.dbapi.core.context.RequestContext.getRequestEntity();
		}
	}
}

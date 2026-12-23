package com.smartj.dbapi.datascope.web;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.interceptor.Authorization;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.core.web.MagicController;
import com.smartj.dbapi.core.web.MagicExceptionHandler;
import com.smartj.dbapi.datascope.exception.DataScopeDeniedException;
import com.smartj.dbapi.datascope.model.DataPermissionInfo;
import com.smartj.dbapi.datascope.model.MetadataSnapshot;
import com.smartj.dbapi.datascope.service.DataScopeSqlRewriter;
import com.smartj.dbapi.datascope.service.MetadataService;
import com.smartj.dbapi.datascope.service.PolicyEngine;
import com.smartj.dbapi.datascope.service.PolicyVariableResolver;
import com.smartj.dbapi.ext.context.Principal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 元数据与数据权限管理接口。
 */
public class MagicDatascopeController extends MagicController implements MagicExceptionHandler {

	private final MetadataService metadataService;

	private final PolicyEngine policyEngine;

	private final DataScopeSqlRewriter rewriter;

	private final PolicyVariableResolver variableResolver;

	private final com.smartj.dbapi.datascope.config.MagicDatascopeConfig config;

	public MagicDatascopeController(MagicConfiguration configuration, MetadataService metadataService,
									PolicyEngine policyEngine, DataScopeSqlRewriter rewriter,
									PolicyVariableResolver variableResolver,
									com.smartj.dbapi.datascope.config.MagicDatascopeConfig config) {
		super(configuration);
		this.metadataService = metadataService;
		this.policyEngine = policyEngine;
		this.rewriter = rewriter;
		this.variableResolver = variableResolver;
		this.config = config;
	}

	@PostMapping("/datascope/metadata/refresh")
	@ResponseBody
	public JsonBean<Map<String, Object>> refreshMetadata(
			@RequestParam(value = "datasourceKey", required = false, defaultValue = "") String datasourceKey,
			@RequestParam(value = "projectCode", required = false) String projectCode,
			MagicHttpServletRequest request) {
		checkPermission(request, Authorization.SAVE);
		MetadataSnapshot snapshot = metadataService.refresh(datasourceKey, projectCode);
		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("datasourceId", snapshot.getDatasourceId());
		summary.put("catalog", snapshot.getCatalog());
		summary.put("schema", snapshot.getSchema());
		summary.put("tableCount", snapshot.getTables() == null ? 0 : snapshot.getTables().size());
		summary.put("collectedAt", snapshot.getCollectedAt());
		return new JsonBean<>(summary);
	}

	@GetMapping("/datascope/metadata/tables")
	@ResponseBody
	public JsonBean<List<MetadataSnapshot.TableMeta>> tables(
			@RequestParam(value = "datasourceKey", required = false, defaultValue = "") String datasourceKey,
			@RequestParam(value = "projectCode", required = false) String projectCode,
			MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		return new JsonBean<>(metadataService.tables(datasourceKey, projectCode));
	}

	@GetMapping("/datascope/metadata/columns")
	@ResponseBody
	public JsonBean<List<MetadataSnapshot.ColumnMeta>> columns(
			@RequestParam(value = "datasourceKey", required = false, defaultValue = "") String datasourceKey,
			@RequestParam(value = "projectCode", required = false) String projectCode,
			@RequestParam("tableName") String tableName,
			MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		return new JsonBean<>(metadataService.columns(datasourceKey, projectCode, tableName));
	}

	@GetMapping("/datascope/policy/list")
	@ResponseBody
	public JsonBean<List<DataPermissionInfo>> policies(
			@RequestParam(value = "projectCode", required = false) String projectCode,
			@RequestParam(value = "datasourceKey", required = false) String datasourceKey,
			MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		List<DataPermissionInfo> all = policyEngine.listPolicies();
		List<DataPermissionInfo> result = new ArrayList<>();
		for (DataPermissionInfo policy : all) {
			if (StringUtils.isNotBlank(projectCode) && !projectCode.equals(policy.getProjectCode())) {
				continue;
			}
			if (StringUtils.isNotBlank(datasourceKey) && !datasourceKey.equals(policy.getDatasourceKey())) {
				continue;
			}
			result.add(policy);
		}
		return new JsonBean<>(result);
	}

	@PostMapping("/datascope/policy/test")
	@ResponseBody
	public JsonBean<Map<String, Object>> testPolicy(@RequestBody Map<String, Object> body,
													MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		Map<String, Object> payload = body == null ? new LinkedHashMap<>() : body;
		String projectCode = stringValue(payload.get("projectCode"));
		String datasourceKey = stringValue(payload.get("datasourceKey"));
		String sql = stringValue(payload.get("sql"));
		List<Object> parameters = toParameters(payload.get("params"));
		Principal principal = toPrincipal(payload.get("principal"));
		RequestEntity requestEntity = RequestEntity.create().request(request).principal(principal);
		PolicyEngine.PolicyTemplate template = policyEngine.template(projectCode, datasourceKey, principal,
				requestEntity, request);
		Map<String, Object> result = new LinkedHashMap<>();
		if (template == null || !template.hasApplicablePolicies()) {
			result.put("applicable", false);
			result.put("sql", sql);
			result.put("parameters", parameters);
			result.put("modified", false);
			result.put("skipped", false);
			result.put("tables", new ArrayList<>());
			result.put("hits", new ArrayList<>());
			return new JsonBean<>(result);
		}
		result.put("applicable", true);
		result.put("fingerprint", template.getFingerprint());
		PolicyVariableResolver.VariableContext variables = new PolicyVariableResolver.VariableContext(
				principal, null, requestEntity, request);
		try {
			DataScopeSqlRewriter.RewriteResult rewrite = rewriter.rewrite(sql, parameters, template, variables, config);
			result.put("denied", false);
			result.put("modified", rewrite.isModified());
			result.put("skipped", rewrite.isSkipped());
			result.put("skipReason", rewrite.getSkipReason());
			result.put("sql", rewrite.getSql());
			result.put("parameters", rewrite.getParameters());
			result.put("tables", rewrite.getTables());
			result.put("hits", rewrite.getHits());
			Map<String, Object> maskPlan = new LinkedHashMap<>();
			maskPlan.put("maskRules", rewrite.getMaskPlan().getMaskRules());
			maskPlan.put("deniedColumns", new ArrayList<>(rewrite.getMaskPlan().getDeniedColumns()));
			result.put("maskPlan", maskPlan);
		} catch (DataScopeDeniedException e) {
			result.put("denied", true);
			result.put("message", e.getMessage());
		}
		return new JsonBean<>(result);
	}

	private List<Object> toParameters(Object value) {
		List<Object> list = new ArrayList<>();
		if (value instanceof Collection) {
			list.addAll((Collection<?>) value);
		} else if (value instanceof Object[]) {
			for (Object item : (Object[]) value) {
				list.add(item);
			}
		}
		return list;
	}

	@SuppressWarnings("unchecked")
	private Principal toPrincipal(Object value) {
		if (!(value instanceof Map)) {
			return null;
		}
		Map<String, Object> map = (Map<String, Object>) value;
		Principal principal = new Principal();
		principal.setUserId(stringValue(map.get("userId")));
		principal.setUsername(stringValue(map.get("username")));
		principal.setTenantId(stringValue(map.get("tenantId")));
		if (map.get("roles") instanceof Collection) {
			List<String> roles = new ArrayList<>();
			for (Object role : (Collection<?>) map.get("roles")) {
				if (role != null) {
					roles.add(String.valueOf(role));
				}
			}
			principal.setRoles(new java.util.HashSet<>(roles));
		}
		if (map.get("deptIds") instanceof Collection) {
			List<String> deptIds = new ArrayList<>();
			for (Object dept : (Collection<?>) map.get("deptIds")) {
				if (dept != null) {
					deptIds.add(String.valueOf(dept));
				}
			}
			principal.setDeptIds(new java.util.HashSet<>(deptIds));
		}
		if (map.get("attributes") instanceof Map) {
			principal.setAttributes(new LinkedHashMap<>((Map<String, Object>) map.get("attributes")));
		}
		return principal;
	}

	private String stringValue(Object value) {
		return value == null ? null : String.valueOf(value);
	}

	private void checkPermission(MagicHttpServletRequest request, Authorization authorization) {
		if (request == null) {
			return;
		}
		MagicUser magicUser = (MagicUser) request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
		isTrue(configuration.getAuthorizationInterceptor().allowVisit(magicUser, request, authorization), PERMISSION_INVALID);
	}
}

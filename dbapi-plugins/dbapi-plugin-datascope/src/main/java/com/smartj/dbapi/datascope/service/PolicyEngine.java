package com.smartj.dbapi.datascope.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.event.EventAction;
import com.smartj.dbapi.core.event.MagicEvent;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.datascope.config.MagicDatascopeConfig;
import com.smartj.dbapi.datascope.model.DataPermissionInfo;
import com.smartj.dbapi.ext.context.Principal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 数据权限策略引擎：策略加载、主体匹配、多策略合并与决策缓存。
 */
public class PolicyEngine {

	private static final Logger logger = LoggerFactory.getLogger(PolicyEngine.class);

	private final MagicDatascopeConfig config;

	private final ObjectProvider<MagicResourceService> magicResourceServiceProvider;

	private final Map<String, PolicyTemplate> templateCache = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, PolicyTemplate> eldest) {
			return size() > Math.max(16, config.getCacheSize());
		}
	});

	private volatile List<DataPermissionInfo> policySnapshot;

	public PolicyEngine(MagicDatascopeConfig config, ObjectProvider<MagicResourceService> magicResourceServiceProvider) {
		this.config = config;
		this.magicResourceServiceProvider = magicResourceServiceProvider;
	}

	@EventListener
	public void onMagicEvent(MagicEvent event) {
		if (event == null) {
			return;
		}
		String type = event.getType();
		if ("clear".equalsIgnoreCase(type) || DataPermissionMagicResourceStorage.FOLDER.equalsIgnoreCase(type)
				|| event.getAction() == EventAction.CLEAR) {
			invalidate();
		}
	}

	public void invalidate() {
		this.policySnapshot = null;
		synchronized (templateCache) {
			templateCache.clear();
		}
	}

	public List<DataPermissionInfo> listPolicies() {
		return new ArrayList<>(loadPolicies());
	}

	private List<DataPermissionInfo> loadPolicies() {
		List<DataPermissionInfo> snapshot = this.policySnapshot;
		if (snapshot != null) {
			return snapshot;
		}
		synchronized (this) {
			if (this.policySnapshot != null) {
				return this.policySnapshot;
			}
			List<DataPermissionInfo> loaded = new ArrayList<>();
			MagicResourceService service = magicResourceServiceProvider.getIfAvailable();
			if (service != null) {
				try {
					List<DataPermissionInfo> files = service.listFiles(DataPermissionMagicResourceStorage.ROOT_GROUP_ID);
					if (files != null) {
						loaded.addAll(files);
					}
				} catch (Exception e) {
					try {
						List<DataPermissionInfo> files = service.files(DataPermissionMagicResourceStorage.FOLDER);
						if (files != null) {
							loaded.addAll(files);
						}
					} catch (Exception ex) {
						logger.warn("加载数据权限策略失败：{}", ex.getMessage());
					}
				}
			}
			this.policySnapshot = loaded;
			return loaded;
		}
	}

	public PolicyTemplate template(String projectCode, String datasourceKey, Principal principal,
								   RequestEntity requestEntity, com.smartj.dbapi.core.servlet.MagicHttpServletRequest request) {
		String project = normalizeProject(projectCode);
		String datasource = StringUtils.trimToEmpty(datasourceKey);
		String subjectHash = subjectHash(principal);
		String cacheKey = project + "|" + datasource + "|" + subjectHash;
		PolicyTemplate template;
		synchronized (templateCache) {
			template = templateCache.get(cacheKey);
		}
		if (template != null) {
			return template;
		}
		List<DataPermissionInfo> policies = loadPolicies();
		List<DataPermissionInfo> applicable = new ArrayList<>();
		for (DataPermissionInfo policy : policies) {
			if (policy == null || !policy.enabledValue()) {
				continue;
			}
			if (!projectMatches(policy.getProjectCode(), project)) {
				continue;
			}
			if (!datasourceMatches(policy.getDatasourceKey(), datasource)) {
				continue;
			}
			applicable.add(policy);
		}
		if (applicable.isEmpty()) {
			return null;
		}
		applicable.sort(Comparator.comparingInt(DataPermissionInfo::priorityValue));
		Set<String> knownTables = new HashSet<>();
		for (DataPermissionInfo policy : applicable) {
			if (policy.getTables() == null) {
				continue;
			}
			for (DataPermissionInfo.TableRule rule : policy.getTables()) {
				if (rule != null && StringUtils.isNotBlank(rule.getTable())) {
					knownTables.add(normalizeTable(rule.getTable()));
				}
			}
		}
		List<DataPermissionInfo> subjectPolicies = applicable.stream()
				.filter(policy -> subjectMatches(policy.getSubject(), principal))
				.collect(Collectors.toList());
		String signature = applicable.stream()
				.map(this::policySignature)
				.sorted()
				.collect(Collectors.joining("|"));
		String fingerprint = sha256(subjectHash + "|" + signature + "|" + config.isAllowAllUnconfigured()).substring(0, 16);
		template = new PolicyTemplate(project, datasource, subjectHash, fingerprint, subjectPolicies, knownTables, config);
		synchronized (templateCache) {
			templateCache.put(cacheKey, template);
		}
		return template;
	}

	private String policySignature(DataPermissionInfo policy) {
		return StringUtils.defaultString(policy.getId()) + "#" + StringUtils.defaultString(policy.getName())
				+ "#" + policy.priorityValue() + "#" + policy.enabledValue()
				+ "#" + (policy.getUpdateTime() == null ? "" : policy.getUpdateTime());
	}

	private boolean projectMatches(String policyProject, String project) {
		String configured = normalizeProject(policyProject);
		if (configured.isEmpty()) {
			return true;
		}
		return configured.equals(project);
	}

	private boolean datasourceMatches(String policyDatasource, String datasource) {
		String configured = StringUtils.trimToEmpty(policyDatasource);
		if (configured.isEmpty()) {
			return true;
		}
		String node = StringUtils.trimToEmpty(datasource);
		if (configured.equalsIgnoreCase(node)) {
			return true;
		}
		String base = node.contains("::") ? node.substring(node.lastIndexOf("::") + 2) : node;
		if (configured.equalsIgnoreCase(base)) {
			return true;
		}
		return "default".equalsIgnoreCase(configured) && base.isEmpty();
	}

	private boolean subjectMatches(DataPermissionInfo.Subject subject, Principal principal) {
		if (subject == null || StringUtils.isBlank(subject.getType()) || "all".equalsIgnoreCase(subject.getType())) {
			return true;
		}
		if (principal == null) {
			return false;
		}
		List<String> values = subject.getValues() == null ? Collections.emptyList()
				: subject.getValues().stream().filter(StringUtils::isNotBlank).map(String::trim).collect(Collectors.toList());
		if (values.isEmpty()) {
			return false;
		}
		switch (subject.getType().trim().toLowerCase(Locale.ROOT)) {
			case "user":
				return values.stream().anyMatch(value -> value.equals(principal.getUserId())
						|| value.equals(principal.getUsername()));
			case "role":
				return principal.getRoles() != null && values.stream().anyMatch(principal::hasRole);
			case "dept":
				return principal.getDeptIds() != null && values.stream().anyMatch(principal::hasDept);
			default:
				return false;
		}
	}

	private String subjectHash(Principal principal) {
		if (principal == null) {
			return "anonymous";
		}
		StringBuilder builder = new StringBuilder();
		builder.append(StringUtils.defaultString(principal.getUserId())).append('|')
				.append(StringUtils.defaultString(principal.getUsername())).append('|')
				.append(StringUtils.defaultString(principal.getTenantId())).append('|');
		if (principal.getRoles() != null) {
			principal.getRoles().stream().filter(Objects::nonNull).sorted().forEach(role -> builder.append(role).append(','));
		}
		builder.append('|');
		if (principal.getDeptIds() != null) {
			principal.getDeptIds().stream().filter(Objects::nonNull).sorted().forEach(dept -> builder.append(dept).append(','));
		}
		return sha256(builder.toString()).substring(0, 16);
	}

	private static String sha256(String text) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] bytes = digest.digest(StringUtils.defaultString(text).getBytes(StandardCharsets.UTF_8));
			StringBuilder builder = new StringBuilder(bytes.length * 2);
			for (byte b : bytes) {
				builder.append(String.format("%02x", b));
			}
			return builder.toString();
		} catch (Exception e) {
			return Integer.toHexString(text == null ? 0 : text.hashCode());
		}
	}

	public static String normalizeProject(String projectCode) {
		String value = StringUtils.trimToEmpty(projectCode);
		return "default".equalsIgnoreCase(value) ? "" : value;
	}

	public static String normalizeTable(String tableName) {
		if (tableName == null) {
			return "";
		}
		String value = tableName.trim();
		value = value.replace("\"", "").replace("`", "").replace("[", "").replace("]", "");
		if (value.contains(".")) {
			value = value.substring(value.lastIndexOf('.') + 1);
		}
		return value.trim().toLowerCase(Locale.ROOT);
	}

	public static String normalizeSqlColumn(String columnName) {
		if (columnName == null) {
			return "";
		}
		String value = columnName.trim();
		value = value.replace("\"", "").replace("`", "").replace("[", "").replace("]", "");
		if (value.contains(".")) {
			value = value.substring(value.lastIndexOf('.') + 1);
		}
		return value.trim().toLowerCase(Locale.ROOT);
	}

	public static class PolicyTemplate {

		private final String projectCode;

		private final String datasourceKey;

		private final String subjectHash;

		private final String fingerprint;

		private final List<DataPermissionInfo> subjectPolicies;

		private final Set<String> knownTables;

		private final MagicDatascopeConfig config;

		private final Map<String, TableDecision> decisions = new ConcurrentHashMap<>();

		PolicyTemplate(String projectCode, String datasourceKey, String subjectHash, String fingerprint,
					   List<DataPermissionInfo> subjectPolicies, Set<String> knownTables, MagicDatascopeConfig config) {
			this.projectCode = projectCode;
			this.datasourceKey = datasourceKey;
			this.subjectHash = subjectHash;
			this.fingerprint = fingerprint;
			this.subjectPolicies = subjectPolicies;
			this.knownTables = knownTables;
			this.config = config;
		}

		public String getProjectCode() {
			return projectCode;
		}

		public String getDatasourceKey() {
			return datasourceKey;
		}

		public String getSubjectHash() {
			return subjectHash;
		}

		public String getFingerprint() {
			return fingerprint;
		}

		public List<DataPermissionInfo> getSubjectPolicies() {
			return subjectPolicies;
		}

		public Set<String> getKnownTables() {
			return knownTables;
		}

		public boolean hasApplicablePolicies() {
			return subjectPolicies != null && !subjectPolicies.isEmpty() || knownTables != null && !knownTables.isEmpty();
		}

		public TableDecision decisionFor(String tableName) {
			String normalized = normalizeTable(tableName);
			TableDecision cached = decisions.get(normalized);
			if (cached != null) {
				return cached;
			}
			TableDecision decision = computeDecision(normalized);
			decisions.put(normalized, decision);
			return decision;
		}

		private TableDecision computeDecision(String table) {
			TableDecision decision = new TableDecision();
			List<DataPermissionInfo.TableRule> matched = new ArrayList<>();
			if (subjectPolicies != null) {
				for (DataPermissionInfo policy : subjectPolicies) {
					if (policy.getTables() == null) {
						continue;
					}
					for (DataPermissionInfo.TableRule rule : policy.getTables()) {
						if (rule != null && table.equals(normalizeTable(rule.getTable()))) {
							matched.add(rule);
						}
					}
				}
			}
			boolean known = knownTables != null && knownTables.contains(table);
			decision.setConfigured(known);
			if (matched.isEmpty()) {
				if (known || !config.isAllowAllUnconfigured()) {
					decision.setDenied(true);
				} else {
					decision.setAllowAllRows(true);
				}
				return decision;
			}
			boolean hasAllow = false;
			boolean allowAllRows = false;
			for (DataPermissionInfo.TableRule rule : matched) {
				boolean deny = "deny".equalsIgnoreCase(rule.getEffect());
				boolean blankFilter = StringUtils.isBlank(rule.getRowFilter());
				if (deny) {
					if (blankFilter) {
						decision.setDenied(true);
					} else {
						decision.getDenyFilters().add(rule.getRowFilter().trim());
					}
				} else {
					hasAllow = true;
					if (rule.isAllowAll() || blankFilter) {
						allowAllRows = true;
					} else {
						decision.getAllowFilters().add(rule.getRowFilter().trim());
					}
				}
				if (rule.getColumns() != null) {
					for (DataPermissionInfo.ColumnRule columnRule : rule.getColumns()) {
						if (columnRule == null || StringUtils.isBlank(columnRule.getColumn())) {
							continue;
						}
						boolean columnDeny = "deny".equalsIgnoreCase(columnRule.getAction());
						String maskRule = columnDeny ? null : columnRule.getMaskRule();
						if (!columnDeny && StringUtils.isBlank(maskRule)) {
							continue;
						}
						TableDecision.ColumnPolicy policy = new TableDecision.ColumnPolicy(columnRule.getColumn().trim(),
								columnDeny, maskRule == null ? null : maskRule.trim().toLowerCase(Locale.ROOT));
						mergeColumn(decision.getSqlColumns(), normalizeSqlColumn(columnRule.getColumn()), policy);
						mergeColumn(decision.getResultColumns(), PolicyVariableResolver.normalizeKey(columnRule.getColumn()), policy);
					}
				}
			}
			if (decision.isDenied()) {
				return decision;
			}
			if (hasAllow) {
				decision.setAllowAllRows(allowAllRows || decision.getAllowFilters().isEmpty());
			} else {
				decision.setAllowAllRows(true);
			}
			return decision;
		}

		private void mergeColumn(Map<String, TableDecision.ColumnPolicy> target, String key, TableDecision.ColumnPolicy incoming) {
			if (key == null || key.isEmpty()) {
				return;
			}
			TableDecision.ColumnPolicy existing = target.get(key);
			if (existing == null) {
				target.put(key, incoming);
				return;
			}
			if (existing.isDeny() || incoming.isDeny()) {
				target.put(key, new TableDecision.ColumnPolicy(existing.getColumn(), true, null));
			} else if (StringUtils.isBlank(existing.getMaskRule()) && StringUtils.isNotBlank(incoming.getMaskRule())) {
				target.put(key, incoming);
			}
		}
	}
}

package com.smartj.dbapi.datascope.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.datascope.model.DataPermissionInfo;
import com.smartj.dbapi.ext.mask.MaskFunction;
import com.smartj.dbapi.modules.db.model.PageResult;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 查询结果列脱敏与剔除。
 */
public class MaskingService {

	private final Map<String, MaskFunction> functions = new LinkedHashMap<>();

	public MaskingService(List<MaskFunction> customFunctions) {
		registerBuiltins();
		if (customFunctions != null) {
			for (MaskFunction function : customFunctions) {
				if (function != null && StringUtils.isNotBlank(function.name())) {
					functions.put(function.name().trim().toLowerCase(), function);
				}
			}
		}
	}

	private void register(String name, java.util.function.BiFunction<Object, Map<String, Object>, Object> handler) {
		functions.put(name, new MaskFunction() {
			@Override
			public String name() {
				return name;
			}

			@Override
			public Object mask(Object value, Map<String, Object> context) {
				return handler.apply(value, context);
			}
		});
	}

	private void registerBuiltins() {
		register("phone", (value, ctx) -> {
			String text = stringValue(value);
			if (text == null || text.length() <= 7) {
				return "***";
			}
			return text.substring(0, 3) + "****" + text.substring(text.length() - 4);
		});
		register("idcard", (value, ctx) -> {
			String text = stringValue(value);
			if (text == null || text.length() <= 10) {
				return "***";
			}
			return text.substring(0, 6) + "********" + text.substring(text.length() - 4);
		});
		register("bankcard", (value, ctx) -> {
			String text = stringValue(value);
			if (text == null || text.length() <= 4) {
				return "***";
			}
			return "**** **** **** " + text.substring(text.length() - 4);
		});
		register("email", (value, ctx) -> {
			String text = stringValue(value);
			if (text == null || !text.contains("@")) {
				return "***";
			}
			int index = text.indexOf('@');
			String prefix = text.substring(0, index);
			if (prefix.isEmpty()) {
				return "***" + text.substring(index);
			}
			return prefix.charAt(0) + "***" + text.substring(index);
		});
		register("name", (value, ctx) -> {
			String text = stringValue(value);
			if (text == null || text.isEmpty()) {
				return text;
			}
			return text.charAt(0) + "*";
		});
		register("hash", (value, ctx) -> value == null ? null : sha256(String.valueOf(value)));
	}

	private String stringValue(Object value) {
		return value == null ? null : String.valueOf(value);
	}

	private String sha256(String text) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
			StringBuilder builder = new StringBuilder(bytes.length * 2);
			for (byte b : bytes) {
				builder.append(String.format("%02x", b));
			}
			return builder.toString();
		} catch (Exception e) {
			return "***";
		}
	}

	public Object mask(String rule, Object value, Map<String, Object> context) {
		if (value == null) {
			return null;
		}
		String name = StringUtils.defaultIfBlank(rule, "hash").trim().toLowerCase();
		MaskFunction function = functions.get(name);
		if (function == null) {
			function = functions.get("hash");
		}
		try {
			return function.mask(value, context == null ? Collections.emptyMap() : context);
		} catch (Exception e) {
			return "***";
		}
	}

	public static class MaskPlan {

		private final Map<String, String> maskRules = new LinkedHashMap<>();

		private final Set<String> deniedColumns = new java.util.LinkedHashSet<>();

		public void addMask(String column, String rule) {
			String key = PolicyVariableResolver.normalizeKey(column);
			if (!key.isEmpty() && StringUtils.isNotBlank(rule)) {
				maskRules.putIfAbsent(key, rule);
			}
		}

		public void addDenied(String column) {
			String key = PolicyVariableResolver.normalizeKey(column);
			if (!key.isEmpty()) {
				deniedColumns.add(key);
				maskRules.remove(key);
			}
		}

		public boolean isEmpty() {
			return maskRules.isEmpty() && deniedColumns.isEmpty();
		}

		public Map<String, String> getMaskRules() {
			return maskRules;
		}

		public Set<String> getDeniedColumns() {
			return deniedColumns;
		}

		public void mergeFrom(TableDecision decision) {
			for (TableDecision.ColumnPolicy policy : decision.getResultColumns().values()) {
				if (policy.isDeny()) {
					addDenied(policy.getColumn());
				} else if (StringUtils.isNotBlank(policy.getMaskRule())) {
					addMask(policy.getColumn(), policy.getMaskRule());
				}
			}
		}
	}

	public Object applyMasking(Object result, MaskPlan plan) {
		if (result == null || plan == null || plan.isEmpty()) {
			return result;
		}
		if (result instanceof PageResult) {
			PageResult<?> pageResult = (PageResult<?>) result;
			pageResult.setList((List) maskList(pageResult.getList(), plan));
			return pageResult;
		}
		if (result instanceof List) {
			return maskList((List<?>) result, plan);
		}
		if (result instanceof Map) {
			maskMap((Map<String, Object>) result, plan);
			return result;
		}
		return result;
	}

	private List<Object> maskList(List<?> list, MaskPlan plan) {
		if (list == null) {
			return null;
		}
		List<Object> masked = new ArrayList<>(list.size());
		for (Object item : list) {
			if (item instanceof Map) {
				masked.add(maskMap((Map<String, Object>) item, plan));
			} else if (item instanceof List) {
				masked.add(maskList((List<?>) item, plan));
			} else {
				masked.add(item);
			}
		}
		return masked;
	}

	private Map<String, Object> maskMap(Map<String, Object> row, MaskPlan plan) {
		if (row == null || row.isEmpty()) {
			return row;
		}
		Map<String, Object> context = new HashMap<>();
		List<String> removeKeys = new ArrayList<>();
		for (Map.Entry<String, Object> entry : row.entrySet()) {
			String key = entry.getKey();
			String normalized = PolicyVariableResolver.normalizeKey(key);
			if (plan.getDeniedColumns().contains(normalized)) {
				removeKeys.add(key);
				continue;
			}
			String rule = plan.getMaskRules().get(normalized);
			if (rule != null) {
				context.clear();
				context.put("column", key);
				Map<String, Object> next = new HashMap<>();
				next.putAll(row);
				context.put("row", next);
				entry.setValue(mask(rule, entry.getValue(), context));
			} else if (entry.getValue() instanceof Map) {
				maskMap((Map<String, Object>) entry.getValue(), plan);
			}
		}
		for (String key : removeKeys) {
			row.remove(key);
		}
		return row;
	}
}

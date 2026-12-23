package com.smartj.dbapi.audit.support;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.utils.JsonUtils;

import java.lang.reflect.Array;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计脱敏与哈希工具。
 */
public final class AuditMaskUtils {

	private static final String MASK = "***";

	private AuditMaskUtils() {
	}

	public static boolean isSensitiveKey(String key, Collection<String> sensitiveKeys) {
		if (key == null || sensitiveKeys == null || sensitiveKeys.isEmpty()) {
			return false;
		}
		String lower = key.toLowerCase();
		for (String sensitive : sensitiveKeys) {
			if (StringUtils.isNotBlank(sensitive) && lower.contains(sensitive.trim().toLowerCase())) {
				return true;
			}
		}
		return false;
	}

	public static Object mask(Object value, Collection<String> sensitiveKeys) {
		return maskInternal(value, sensitiveKeys, 0);
	}

	private static Object maskInternal(Object value, Collection<String> sensitiveKeys, int depth) {
		if (value == null) {
			return null;
		}
		if (depth > 8) {
			return MASK;
		}
		if (value instanceof Map) {
			Map<?, ?> source = (Map<?, ?>) value;
			Map<Object, Object> masked = new LinkedHashMap<>();
			for (Map.Entry<?, ?> entry : source.entrySet()) {
				String key = String.valueOf(entry.getKey());
				if (isSensitiveKey(key, sensitiveKeys)) {
					masked.put(entry.getKey(), MASK);
				} else {
					masked.put(entry.getKey(), maskInternal(entry.getValue(), sensitiveKeys, depth + 1));
				}
			}
			return masked;
		}
		if (value instanceof Collection) {
			List<Object> masked = new ArrayList<>();
			for (Object item : (Collection<?>) value) {
				masked.add(maskInternal(item, sensitiveKeys, depth + 1));
			}
			return masked;
		}
		if (value.getClass().isArray()) {
			int length = Array.getLength(value);
			List<Object> masked = new ArrayList<>(length);
			for (int i = 0; i < length; i++) {
				masked.add(maskInternal(Array.get(value, i), sensitiveKeys, depth + 1));
			}
			return masked;
		}
		if (isSimpleValue(value.getClass())) {
			return value;
		}
		return String.valueOf(value);
	}

	private static boolean isSimpleValue(Class<?> type) {
		return type.isPrimitive()
				|| type == String.class
				|| Number.class.isAssignableFrom(type)
				|| type == Boolean.class
				|| type == Character.class
				|| java.util.Date.class.isAssignableFrom(type)
				|| java.time.temporal.Temporal.class.isAssignableFrom(type)
				|| type.isEnum()
				|| Modifier.isFinal(type.getModifiers());
	}

	public static String toMaskedJson(Object value, Collection<String> sensitiveKeys) {
		try {
			Object masked = mask(value, sensitiveKeys == null ? Collections.<String>emptyList() : sensitiveKeys);
			String json = JsonUtils.toJsonStringWithoutLog(masked);
			return json == null ? "null" : json;
		} catch (Exception e) {
			return "\"***\"";
		}
	}

	public static String sha256(String content) {
		if (content == null) {
			return null;
		}
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] bytes = digest.digest(content.getBytes(StandardCharsets.UTF_8));
			StringBuilder builder = new StringBuilder(bytes.length * 2);
			for (byte b : bytes) {
				builder.append(Character.forDigit((b >> 4) & 0xF, 16));
				builder.append(Character.forDigit(b & 0xF, 16));
			}
			return builder.toString();
		} catch (Exception e) {
			return Integer.toHexString(content.hashCode());
		}
	}

	public static String truncate(String value, int maxLength) {
		if (value == null || maxLength <= 0 || value.length() <= maxLength) {
			return value;
		}
		return value.substring(0, maxLength);
	}
}

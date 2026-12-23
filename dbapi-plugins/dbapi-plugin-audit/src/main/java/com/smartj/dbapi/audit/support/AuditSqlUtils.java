package com.smartj.dbapi.audit.support;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 审计 SQL 与请求信息解析工具。
 */
public final class AuditSqlUtils {

	private static final Pattern WHITESPACE = Pattern.compile("\\s+");

	private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

	private static final Pattern LINE_COMMENT = Pattern.compile("--[^\\r\\n]*");

	private static final Pattern TABLE_PATTERN = Pattern.compile(
			"(?i)\\b(?:from|join|update|into|delete\\s+from|truncate\\s+table)\\s+([`\"\\w.$]+)");

	private AuditSqlUtils() {
	}

	public static String normalizeSql(String sql) {
		if (StringUtils.isBlank(sql)) {
			return "";
		}
		String value = BLOCK_COMMENT.matcher(sql).replaceAll(" ");
		value = LINE_COMMENT.matcher(value).replaceAll(" ");
		value = WHITESPACE.matcher(value.trim()).replaceAll(" ");
		return value.toLowerCase(Locale.ROOT);
	}

	public static String fingerprint(String sql) {
		String normalized = normalizeSql(sql);
		return normalized.isEmpty() ? null : AuditMaskUtils.sha256(normalized);
	}

	public static String firstKeyword(String sql) {
		String normalized = normalizeSql(sql);
		if (normalized.isEmpty()) {
			return "";
		}
		int index = normalized.indexOf(' ');
		return (index > 0 ? normalized.substring(0, index) : normalized).toUpperCase(Locale.ROOT);
	}

	public static String sqlOperation(String sql) {
		String keyword = firstKeyword(sql);
		switch (keyword) {
			case "SELECT":
			case "WITH":
			case "SHOW":
			case "DESCRIBE":
			case "DESC":
			case "EXPLAIN":
			case "VALUES":
				return "QUERY";
			case "INSERT":
			case "UPDATE":
			case "REPLACE":
			case "MERGE":
				return "UPDATE";
			case "DELETE":
				return "DELETE";
			case "CREATE":
			case "ALTER":
			case "DROP":
			case "TRUNCATE":
			case "RENAME":
			case "COMMENT":
			case "GRANT":
			case "REVOKE":
				return "DDL";
			default:
				return "QUERY";
		}
	}

	public static String httpOperation(String method) {
		if (StringUtils.isBlank(method)) {
			return "QUERY";
		}
		switch (method.toUpperCase(Locale.ROOT)) {
			case "DELETE":
				return "DELETE";
			case "POST":
			case "PUT":
			case "PATCH":
				return "UPDATE";
			default:
				return "QUERY";
		}
	}

	public static String extractTables(String sql) {
		if (StringUtils.isBlank(sql)) {
			return null;
		}
		Set<String> tables = new LinkedHashSet<>();
		Matcher matcher = TABLE_PATTERN.matcher(sql);
		while (matcher.find()) {
			String table = matcher.group(1);
			if (table == null) {
				continue;
			}
			table = table.replace("`", "").replace("\"", "").trim();
			if (table.isEmpty() || table.startsWith("(") || table.contains("(")) {
				continue;
			}
			if (table.endsWith(".")) {
				table = table.substring(0, table.length() - 1);
			}
			if (!table.isEmpty() && !isKeyword(table)) {
				tables.add(table);
			}
		}
		if (tables.isEmpty()) {
			return null;
		}
		String joined = StringUtils.join(tables, ",");
		return AuditMaskUtils.truncate(joined, 512);
	}

	private static boolean isKeyword(String value) {
		String upper = value.toUpperCase(Locale.ROOT);
		return "SELECT".equals(upper) || "LATERAL".equals(upper) || "UNNEST".equals(upper) || "ONLY".equals(upper);
	}

	public static Long affectedRows(Object result) {
		if (result instanceof Number) {
			return ((Number) result).longValue();
		}
		if (result instanceof Collection) {
			return (long) ((Collection<?>) result).size();
		}
		if (result instanceof Map) {
			return 1L;
		}
		if (result != null && result.getClass().isArray()) {
			return (long) java.lang.reflect.Array.getLength(result);
		}
		return null;
	}

	public static String clientIp(MagicHttpServletRequest request) {
		if (request == null) {
			return null;
		}
		String ip = firstHeader(request, "X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP");
		if (StringUtils.isBlank(ip)) {
			ip = request.getRemoteAddr();
		}
		return normalizeIp(ip);
	}

	public static String clientIp(jakarta.servlet.http.HttpServletRequest request) {
		if (request == null) {
			return null;
		}
		String ip = null;
		String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP"};
		for (String header : headers) {
			String value = request.getHeader(header);
			if (StringUtils.isNotBlank(value) && !"unknown".equalsIgnoreCase(value)) {
				ip = value;
				break;
			}
		}
		if (StringUtils.isBlank(ip)) {
			ip = request.getRemoteAddr();
		}
		return normalizeIp(ip);
	}

	private static String firstHeader(MagicHttpServletRequest request, String... names) {
		for (String name : names) {
			String value = request.getHeader(name);
			if (StringUtils.isNotBlank(value) && !"unknown".equalsIgnoreCase(value)) {
				return value;
			}
		}
		return null;
	}

	private static String normalizeIp(String ip) {
		if (StringUtils.isBlank(ip)) {
			return null;
		}
		int comma = ip.indexOf(',');
		if (comma > 0) {
			ip = ip.substring(0, comma);
		}
		return ip.trim();
	}

	public static String errorMessage(Throwable throwable) {
		if (throwable == null) {
			return null;
		}
		Throwable root = throwable;
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		String message = root.getMessage();
		if (StringUtils.isBlank(message)) {
			message = root.getClass().getName();
		}
		return AuditMaskUtils.truncate(message, 1024);
	}

	public static List<String> maskKeysCopy(Collection<String> keys) {
		return keys == null ? new ArrayList<>() : new ArrayList<>(keys);
	}
}

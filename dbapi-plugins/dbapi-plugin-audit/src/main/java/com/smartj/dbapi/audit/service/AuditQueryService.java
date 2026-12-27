package com.smartj.dbapi.audit.service;

import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计日志查询与导出服务。
 */
public class AuditQueryService {

	private static final String[] COLUMNS = {
			"id", "traceId", "projectCode", "category", "operation", "actorId", "actorName", "clientIp",
			"source", "method", "path", "apiId", "apiName", "datasourceKey", "sqlText", "sqlFingerprint",
			"tables", "paramsJson", "affectedRows", "durationMs", "status", "errorMessage", "detailJson",
			"eventTime", "prevHash", "eventHash"
	};

	private static final String[] DB_COLUMNS = {
			"id", "trace_id", "project_code", "category", "operation", "actor_id", "actor_name", "client_ip",
			"source", "method", "path", "api_id", "api_name", "datasource_key", "sql_text", "sql_fingerprint",
			"tables", "params_json", "affected_rows", "duration_ms", "status", "error_message", "detail_json",
			"event_time", "prev_hash", "event_hash"
	};

	private final AuditDataSourceResolver resolver;

	public AuditQueryService(AuditDataSourceResolver resolver) {
		this.resolver = resolver;
	}

	public Map<String, Object> page(String projectCode, Long startTime, Long endTime, String actor,
									String category, String status, String keyword, int current, int size) {
		int page = Math.max(1, current);
		int pageSize = Math.min(200, Math.max(1, size));
		QueryCondition condition = buildCondition(projectCode, startTime, endTime, actor, category, status, keyword);
		JdbcTemplate jdbcTemplate = resolver.jdbcTemplate();
		Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM dbapi_audit_log" + condition.where,
				Long.class, condition.args.toArray());
		String product = resolver.databaseProduct().toLowerCase(java.util.Locale.ROOT);
		String orderBy = " ORDER BY event_time DESC, id DESC";
		String fromWhere = "SELECT * FROM dbapi_audit_log" + condition.where + orderBy;
		List<Object> pageArgs = new ArrayList<>(condition.args);
		long offset = (long) (page - 1) * pageSize;
		String sql;
		if (isFetchDialect(product)) {
			sql = fromWhere + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
			pageArgs.add(offset);
			pageArgs.add(pageSize);
		} else {
			sql = fromWhere + " LIMIT ? OFFSET ?";
			pageArgs.add(pageSize);
			pageArgs.add(offset);
		}
		List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, pageArgs.toArray());
		List<Map<String, Object>> records = new ArrayList<>(rows.size());
		for (Map<String, Object> row : rows) {
			records.add(toEventMap(row));
		}
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("records", records);
		result.put("total", total == null ? 0L : total);
		result.put("current", page);
		result.put("size", pageSize);
		return result;
	}

	public Map<String, Object> detail(String id) {
		if (id == null || id.trim().isEmpty()) {
			return null;
		}
		List<Map<String, Object>> rows = resolver.jdbcTemplate()
				.queryForList("SELECT * FROM dbapi_audit_log WHERE id = ?", id.trim());
		if (rows.isEmpty()) {
			return null;
		}
		return toEventMap(rows.get(0));
	}

	public List<Map<String, Object>> listForExport(String projectCode, Long startTime, Long endTime, String actor,
												   String category, String status, String keyword, int limit) {
		QueryCondition condition = buildCondition(projectCode, startTime, endTime, actor, category, status, keyword);
		int limitValue = Math.min(50000, Math.max(1, limit));
		List<Object> args = new ArrayList<>(condition.args);
		String product = resolver.databaseProduct().toLowerCase(java.util.Locale.ROOT);
		String fromWhere = "SELECT * FROM dbapi_audit_log" + condition.where + " ORDER BY event_time DESC, id DESC";
		String sql;
		if (isFetchDialect(product)) {
			sql = fromWhere + " OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY";
		} else {
			sql = fromWhere + " LIMIT ?";
		}
		args.add(limitValue);
		List<Map<String, Object>> rows = resolver.jdbcTemplate().queryForList(sql, args.toArray());
		List<Map<String, Object>> records = new ArrayList<>(rows.size());
		for (Map<String, Object> row : rows) {
			records.add(toEventMap(row));
		}
		return records;
	}

	public byte[] exportCsv(List<Map<String, Object>> records) {
		StringBuilder builder = new StringBuilder();
		builder.append('\uFEFF');
		for (int i = 0; i < COLUMNS.length; i++) {
			if (i > 0) {
				builder.append(',');
			}
			builder.append(csvCell(COLUMNS[i]));
		}
		builder.append("\r\n");
		for (Map<String, Object> record : records) {
			for (int i = 0; i < COLUMNS.length; i++) {
				if (i > 0) {
					builder.append(',');
				}
				builder.append(csvCell(record.get(COLUMNS[i])));
			}
			builder.append("\r\n");
		}
		return builder.toString().getBytes(StandardCharsets.UTF_8);
	}

	public byte[] exportExcel(List<Map<String, Object>> records) {
		StringBuilder builder = new StringBuilder();
		builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\r\n");
		builder.append("<?mso-application progid=\"Excel.Sheet\"?>\r\n");
		builder.append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" ")
				.append("xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\r\n");
		builder.append("<Worksheet ss:Name=\"audit_log\"><Table>\r\n");
		builder.append("<Row>");
		for (String column : COLUMNS) {
			appendExcelCell(builder, column);
		}
		builder.append("</Row>\r\n");
		for (Map<String, Object> record : records) {
			builder.append("<Row>");
			for (String column : COLUMNS) {
				appendExcelCell(builder, record.get(column) == null ? "" : String.valueOf(record.get(column)));
			}
			builder.append("</Row>\r\n");
		}
		builder.append("</Table></Worksheet></Workbook>");
		return builder.toString().getBytes(StandardCharsets.UTF_8);
	}

	private void appendExcelCell(StringBuilder builder, String value) {
		builder.append("<Cell><Data ss:Type=\"String\">").append(xmlEscape(value)).append("</Data></Cell>");
	}

	private String xmlEscape(String value) {
		if (value == null) {
			return "";
		}
		return value.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&apos;");
	}

	private boolean isFetchDialect(String product) {
		return product.contains("oracle") || product.contains("sql server");
	}

	private String csvCell(Object value) {
		if (value == null) {
			return "";
		}
		String text = String.valueOf(value);
		if (!text.isEmpty() && isFormulaTrigger(text.charAt(0))) {
			text = "'" + text;
		}
		if (text.indexOf(',') >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
			return "\"" + text.replace("\"", "\"\"") + "\"";
		}
		return text;
	}

	private boolean isFormulaTrigger(char first) {
		return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
	}

	private QueryCondition buildCondition(String projectCode, Long startTime, Long endTime, String actor,
										  String category, String status, String keyword) {
		QueryCondition condition = new QueryCondition();
		addEquals(condition, "project_code", projectCode);
		addEquals(condition, "category", category);
		addEquals(condition, "status", status);
		if (startTime != null) {
			condition.add("event_time >= ?", startTime);
		}
		if (endTime != null) {
			condition.add("event_time <= ?", endTime);
		}
		if (actor != null && !actor.trim().isEmpty()) {
			condition.add("(actor_id = ? OR actor_name LIKE ?)", actor.trim(), "%" + actor.trim() + "%");
		}
		if (keyword != null && !keyword.trim().isEmpty()) {
			String like = "%" + keyword.trim() + "%";
			condition.add("(api_name LIKE ? OR path LIKE ? OR sql_text LIKE ? OR error_message LIKE ? OR actor_name LIKE ? OR tables LIKE ? OR detail_json LIKE ?)",
					like, like, like, like, like, like, like);
		}
		return condition;
	}

	private void addEquals(QueryCondition condition, String column, String value) {
		if (value != null && !value.trim().isEmpty()) {
			condition.add(column + " = ?", value.trim());
		}
	}

	private Map<String, Object> toEventMap(Map<String, Object> row) {
		Map<String, Object> result = new LinkedHashMap<>();
		for (int i = 0; i < COLUMNS.length; i++) {
			result.put(COLUMNS[i], readValue(row, DB_COLUMNS[i]));
		}
		return result;
	}

	private Object readValue(Map<String, Object> row, String column) {
		if (row == null) {
			return null;
		}
		if (row.containsKey(column)) {
			return row.get(column);
		}
		for (Map.Entry<String, Object> entry : row.entrySet()) {
			if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(column)) {
				return entry.getValue();
			}
		}
		return null;
	}

	private static class QueryCondition {

		private final StringBuilder where = new StringBuilder();

		private final List<Object> args = new ArrayList<>();

		void add(String clause, Object... values) {
			where.append(where.length() == 0 ? " WHERE " : " AND ").append(clause);
			for (Object value : values) {
				args.add(value);
			}
		}
	}
}

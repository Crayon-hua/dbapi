package com.smartj.dbapi.datascope.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 单表在特定主体下的数据权限决策结果。
 */
public class TableDecision {

	private boolean denied;

	private boolean allowAllRows;

	private boolean configured;

	private final List<String> allowFilters = new ArrayList<>();

	private final List<String> denyFilters = new ArrayList<>();

	private final Map<String, ColumnPolicy> sqlColumns = new LinkedHashMap<>();

	private final Map<String, ColumnPolicy> resultColumns = new LinkedHashMap<>();

	public boolean isDenied() {
		return denied;
	}

	public void setDenied(boolean denied) {
		this.denied = denied;
	}

	public boolean isAllowAllRows() {
		return allowAllRows;
	}

	public void setAllowAllRows(boolean allowAllRows) {
		this.allowAllRows = allowAllRows;
	}

	public boolean isConfigured() {
		return configured;
	}

	public void setConfigured(boolean configured) {
		this.configured = configured;
	}

	public List<String> getAllowFilters() {
		return allowFilters;
	}

	public List<String> getDenyFilters() {
		return denyFilters;
	}

	public Map<String, ColumnPolicy> getSqlColumns() {
		return sqlColumns;
	}

	public Map<String, ColumnPolicy> getResultColumns() {
		return resultColumns;
	}

	public boolean hasRowFilter() {
		return !allowAllRows || !denyFilters.isEmpty();
	}

	public boolean hasDeniedColumns() {
		for (ColumnPolicy policy : sqlColumns.values()) {
			if (policy.isDeny()) {
				return true;
			}
		}
		return false;
	}

	public static class ColumnPolicy {

		private final String column;

		private final boolean deny;

		private final String maskRule;

		public ColumnPolicy(String column, boolean deny, String maskRule) {
			this.column = column;
			this.deny = deny;
			this.maskRule = maskRule;
		}

		public String getColumn() {
			return column;
		}

		public boolean isDeny() {
			return deny;
		}

		public String getMaskRule() {
			return maskRule;
		}
	}
}

package com.smartj.dbapi.datascope.model;

import com.smartj.dbapi.core.model.MagicEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * 数据权限策略（data-permission/ 目录）。
 */
public class DataPermissionInfo extends MagicEntity {

	private String datasourceKey;

	private Subject subject;

	private List<TableRule> tables = new ArrayList<>();

	private Integer priority = 100;

	private Boolean enabled = true;

	private String remark;

	public String getDatasourceKey() {
		return datasourceKey;
	}

	public void setDatasourceKey(String datasourceKey) {
		this.datasourceKey = datasourceKey;
	}

	public Subject getSubject() {
		return subject;
	}

	public void setSubject(Subject subject) {
		this.subject = subject;
	}

	public List<TableRule> getTables() {
		return tables;
	}

	public void setTables(List<TableRule> tables) {
		this.tables = tables;
	}

	public Integer getPriority() {
		return priority;
	}

	public void setPriority(Integer priority) {
		this.priority = priority;
	}

	public Boolean getEnabled() {
		return enabled;
	}

	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	public String getRemark() {
		return remark;
	}

	public void setRemark(String remark) {
		this.remark = remark;
	}

	public int priorityValue() {
		return priority == null ? 100 : priority;
	}

	public boolean enabledValue() {
		return enabled == null || enabled;
	}

	public static class Subject {

		/**
		 * all / user / role / dept
		 */
		private String type;

		private List<String> values = new ArrayList<>();

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public List<String> getValues() {
			return values;
		}

		public void setValues(List<String> values) {
			this.values = values;
		}
	}

	public static class TableRule {

		private String table;

		private String aliasMode = "all";

		/**
		 * allow / deny
		 */
		private String effect = "allow";

		private boolean allowAll;

		private String rowFilter;

		private List<ColumnRule> columns = new ArrayList<>();

		public String getTable() {
			return table;
		}

		public void setTable(String table) {
			this.table = table;
		}

		public String getAliasMode() {
			return aliasMode;
		}

		public void setAliasMode(String aliasMode) {
			this.aliasMode = aliasMode;
		}

		public String getEffect() {
			return effect;
		}

		public void setEffect(String effect) {
			this.effect = effect;
		}

		public boolean isAllowAll() {
			return allowAll;
		}

		public void setAllowAll(boolean allowAll) {
			this.allowAll = allowAll;
		}

		public String getRowFilter() {
			return rowFilter;
		}

		public void setRowFilter(String rowFilter) {
			this.rowFilter = rowFilter;
		}

		public List<ColumnRule> getColumns() {
			return columns;
		}

		public void setColumns(List<ColumnRule> columns) {
			this.columns = columns;
		}
	}

	public static class ColumnRule {

		private String column;

		/**
		 * deny / mask
		 */
		private String action;

		private String maskRule;

		public String getColumn() {
			return column;
		}

		public void setColumn(String column) {
			this.column = column;
		}

		public String getAction() {
			return action;
		}

		public void setAction(String action) {
			this.action = action;
		}

		public String getMaskRule() {
			return maskRule;
		}

		public void setMaskRule(String maskRule) {
			this.maskRule = maskRule;
		}
	}
}

package com.smartj.dbapi.datascope.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 数据源元数据快照。
 */
public class MetadataSnapshot {

	private String datasourceId;

	private String catalog;

	private String schema;

	private List<TableMeta> tables = new ArrayList<>();

	private Long collectedAt;

	public String getDatasourceId() {
		return datasourceId;
	}

	public void setDatasourceId(String datasourceId) {
		this.datasourceId = datasourceId;
	}

	public String getCatalog() {
		return catalog;
	}

	public void setCatalog(String catalog) {
		this.catalog = catalog;
	}

	public String getSchema() {
		return schema;
	}

	public void setSchema(String schema) {
		this.schema = schema;
	}

	public List<TableMeta> getTables() {
		return tables;
	}

	public void setTables(List<TableMeta> tables) {
		this.tables = tables;
	}

	public Long getCollectedAt() {
		return collectedAt;
	}

	public void setCollectedAt(Long collectedAt) {
		this.collectedAt = collectedAt;
	}

	public static class TableMeta {

		private String catalog;

		private String schema;

		private String tableName;

		private String tableComment;

		private List<ColumnMeta> columns = new ArrayList<>();

		public String getCatalog() {
			return catalog;
		}

		public void setCatalog(String catalog) {
			this.catalog = catalog;
		}

		public String getSchema() {
			return schema;
		}

		public void setSchema(String schema) {
			this.schema = schema;
		}

		public String getTableName() {
			return tableName;
		}

		public void setTableName(String tableName) {
			this.tableName = tableName;
		}

		public String getTableComment() {
			return tableComment;
		}

		public void setTableComment(String tableComment) {
			this.tableComment = tableComment;
		}

		public List<ColumnMeta> getColumns() {
			return columns;
		}

		public void setColumns(List<ColumnMeta> columns) {
			this.columns = columns;
		}
	}

	public static class ColumnMeta {

		private String name;

		private String type;

		private Boolean nullable;

		private String defaultValue;

		private String comment;

		private Boolean primaryKey;

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public Boolean getNullable() {
			return nullable;
		}

		public void setNullable(Boolean nullable) {
			this.nullable = nullable;
		}

		public String getDefaultValue() {
			return defaultValue;
		}

		public void setDefaultValue(String defaultValue) {
			this.defaultValue = defaultValue;
		}

		public String getComment() {
			return comment;
		}

		public void setComment(String comment) {
			this.comment = comment;
		}

		public Boolean getPrimaryKey() {
			return primaryKey;
		}

		public void setPrimaryKey(Boolean primaryKey) {
			this.primaryKey = primaryKey;
		}
	}
}

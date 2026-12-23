package com.smartj.dbapi.datascope.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import com.smartj.dbapi.core.exception.MagicAPIException;
import com.smartj.dbapi.core.resource.Resource;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.datascope.model.MetadataSnapshot;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.utils.JsonUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据源元数据采集与快照管理。
 */
public class MetadataService {

	private static final Logger logger = LoggerFactory.getLogger(MetadataService.class);

	private static final String METADATA_DIR = "metadata";

	private static final Set<String> SYSTEM_SCHEMAS = new HashSet<>(Arrays.asList(
			"information_schema", "performance_schema", "mysql", "sys",
			"pg_catalog", "pg_toast", "pg_temp_1", "pg_toast_temp_1"
	));

	private final ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider;

	private final ObjectProvider<MagicResourceService> magicResourceServiceProvider;

	private final Map<String, MetadataSnapshot> cache = new ConcurrentHashMap<>();

	public MetadataService(ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider,
						   ObjectProvider<MagicResourceService> magicResourceServiceProvider) {
		this.dynamicDataSourceProvider = dynamicDataSourceProvider;
		this.magicResourceServiceProvider = magicResourceServiceProvider;
	}

	public MetadataSnapshot refresh(String datasourceKey, String projectCode) {
		String key = StringUtils.trimToEmpty(datasourceKey);
		String project = StringUtils.trimToEmpty(projectCode);
		try {
			MetadataSnapshot snapshot = collect(key, project);
			cache.put(cacheKey(project, key), snapshot);
			persist(snapshot);
			return snapshot;
		} catch (Exception e) {
			MetadataSnapshot old = getSnapshot(key, project);
			logger.warn("刷新元数据失败，保留旧快照：datasource={}, project={}, error={}",
					key, project, e.getMessage());
			if (old != null) {
				cache.putIfAbsent(cacheKey(project, key), old);
			}
			throw new MagicAPIException("元数据采集失败：" + e.getMessage(), e);
		}
	}

	public void refreshAll() {
		MagicDynamicDataSource dynamicDataSource = dynamicDataSourceProvider.getIfAvailable();
		if (dynamicDataSource == null) {
			return;
		}
		for (MagicDynamicDataSource.DataSourceNode node : dynamicDataSource.datasourceNodes()) {
			try {
				refresh(node.getKey(), null);
			} catch (Exception e) {
				logger.warn("定时刷新元数据失败：{}", e.getMessage());
			}
		}
	}

	public List<MetadataSnapshot.TableMeta> tables(String datasourceKey, String projectCode) {
		MetadataSnapshot snapshot = requireSnapshot(datasourceKey, projectCode);
		return snapshot.getTables();
	}

	public List<MetadataSnapshot.ColumnMeta> columns(String datasourceKey, String projectCode, String tableName) {
		if (StringUtils.isBlank(tableName)) {
			throw new MagicAPIException("表名不能为空");
		}
		MetadataSnapshot snapshot = requireSnapshot(datasourceKey, projectCode);
		String target = tableName.trim();
		for (MetadataSnapshot.TableMeta table : snapshot.getTables()) {
			if (table.getTableName() != null && table.getTableName().equalsIgnoreCase(target)) {
				return table.getColumns();
			}
		}
		throw new MagicAPIException("未找到表：" + tableName);
	}

	public MetadataSnapshot getSnapshot(String datasourceKey, String projectCode) {
		String key = StringUtils.trimToEmpty(datasourceKey);
		String project = StringUtils.trimToEmpty(projectCode);
		String cacheKey = cacheKey(project, key);
		MetadataSnapshot snapshot = cache.get(cacheKey);
		if (snapshot != null) {
			return snapshot;
		}
		snapshot = load(datasourceId(key, project));
		if (snapshot != null) {
			cache.put(cacheKey, snapshot);
		}
		return snapshot;
	}

	private MetadataSnapshot requireSnapshot(String datasourceKey, String projectCode) {
		MetadataSnapshot snapshot = getSnapshot(datasourceKey, projectCode);
		if (snapshot == null) {
			snapshot = refresh(datasourceKey, projectCode);
		}
		return snapshot;
	}

	private String cacheKey(String project, String datasourceKey) {
		return project + "|" + datasourceKey;
	}

	private String datasourceId(String datasourceKey, String projectCode) {
		MagicDynamicDataSource dynamicDataSource = dynamicDataSourceProvider.getIfAvailable();
		String id = null;
		if (dynamicDataSource != null) {
			try {
				MagicDynamicDataSource.DataSourceNode node = dynamicDataSource.getDataSource(datasourceKey, projectCode);
				if (node != null) {
					id = node.getId();
				}
			} catch (Exception ignored) {
			}
		}
		if (StringUtils.isBlank(id)) {
			id = StringUtils.isBlank(datasourceKey) ? "default" : datasourceKey;
		}
		return sanitizeFileId(id);
	}

	private String sanitizeFileId(String id) {
		String normalized = id.replace("::", "_").replace('/', '_').replace('\\', '_');
		return StringUtils.isBlank(normalized) ? "default" : normalized;
	}

	private MetadataSnapshot collect(String datasourceKey, String projectCode) throws SQLException {
		MagicDynamicDataSource dynamicDataSource = dynamicDataSourceProvider.getIfAvailable();
		if (dynamicDataSource == null) {
			throw new MagicAPIException("未找到动态数据源");
		}
		MagicDynamicDataSource.DataSourceNode node = dynamicDataSource.getDataSource(datasourceKey, projectCode);
		DataSource dataSource = node.getDataSource();
		MetadataSnapshot snapshot = new MetadataSnapshot();
		snapshot.setDatasourceId(datasourceId(datasourceKey, projectCode));
		snapshot.setCollectedAt(System.currentTimeMillis());
		try (Connection connection = dataSource.getConnection()) {
			DatabaseMetaData metaData = connection.getMetaData();
			String catalog = null;
			String schema = null;
			try {
				catalog = connection.getCatalog();
			} catch (Throwable ignored) {
			}
			try {
				schema = connection.getSchema();
			} catch (Throwable ignored) {
			}
			snapshot.setCatalog(catalog);
			snapshot.setSchema(schema);
			List<MetadataSnapshot.TableMeta> tables = new ArrayList<>();
			try (ResultSet rs = metaData.getTables(catalog, schema, "%", new String[]{"TABLE", "VIEW"})) {
				while (rs.next()) {
					String tableCatalog = rs.getString("TABLE_CAT");
					String tableSchema = rs.getString("TABLE_SCHEM");
					String tableName = rs.getString("TABLE_NAME");
					if (StringUtils.isBlank(tableName)) {
						continue;
					}
					if (tableSchema != null && SYSTEM_SCHEMAS.contains(tableSchema.toLowerCase(Locale.ROOT))) {
						continue;
					}
					if (tableName.contains("$") || tableName.contains(" ")) {
						continue;
					}
					MetadataSnapshot.TableMeta table = new MetadataSnapshot.TableMeta();
					table.setCatalog(tableCatalog);
					table.setSchema(tableSchema);
					table.setTableName(tableName);
					try {
						table.setTableComment(rs.getString("REMARKS"));
					} catch (Throwable ignored) {
					}
					tables.add(table);
				}
			}
			tables.sort(Comparator.comparing(t -> StringUtils.defaultString(t.getTableName())));
			for (MetadataSnapshot.TableMeta table : tables) {
				fillColumns(metaData, catalog, schema, table);
			}
			snapshot.setTables(tables);
		}
		return snapshot;
	}

	private void fillColumns(DatabaseMetaData metaData, String catalog, String schema, MetadataSnapshot.TableMeta table)
			throws SQLException {
		Set<String> primaryKeys = new HashSet<>();
		try (ResultSet pk = metaData.getPrimaryKeys(catalog, table.getSchema(), table.getTableName())) {
			while (pk.next()) {
				String columnName = pk.getString("COLUMN_NAME");
				if (columnName != null) {
					primaryKeys.add(columnName.toLowerCase(Locale.ROOT));
				}
			}
		} catch (Throwable ignored) {
		}
		List<MetadataSnapshot.ColumnMeta> columns = new ArrayList<>();
		try (ResultSet rs = metaData.getColumns(catalog, table.getSchema(), table.getTableName(), "%")) {
			while (rs.next()) {
				MetadataSnapshot.ColumnMeta column = new MetadataSnapshot.ColumnMeta();
				String name = rs.getString("COLUMN_NAME");
				column.setName(name);
				column.setType(rs.getString("TYPE_NAME"));
				try {
					column.setNullable(rs.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls);
				} catch (Throwable ignored) {
				}
				try {
					column.setDefaultValue(rs.getString("COLUMN_DEF"));
				} catch (Throwable ignored) {
				}
				try {
					column.setComment(rs.getString("REMARKS"));
				} catch (Throwable ignored) {
				}
				column.setPrimaryKey(name != null && primaryKeys.contains(name.toLowerCase(Locale.ROOT)));
				columns.add(column);
			}
		}
		columns.sort(Comparator.comparing(c -> StringUtils.defaultString(c.getName())));
		table.setColumns(columns);
	}

	private void persist(MetadataSnapshot snapshot) {
		MagicResourceService service = magicResourceServiceProvider.getIfAvailable();
		if (service == null || StringUtils.isBlank(snapshot.getDatasourceId())) {
			return;
		}
		try {
			Resource root = service.getResource();
			if (root == null || root.readonly()) {
				return;
			}
			Resource dir = root.getResource(METADATA_DIR);
			if (!dir.exists()) {
				dir.mkdir();
			}
			Resource file = dir.getResource(snapshot.getDatasourceId() + ".json");
			file.write(JsonUtils.toJsonBytes(snapshot));
		} catch (Exception e) {
			logger.warn("保存元数据快照失败：{}", e.getMessage());
		}
	}

	private MetadataSnapshot load(String datasourceId) {
		MagicResourceService service = magicResourceServiceProvider.getIfAvailable();
		if (service == null) {
			return null;
		}
		try {
			Resource root = service.getResource();
			if (root == null) {
				return null;
			}
			Resource dir = root.getResource(METADATA_DIR);
			if (!dir.exists()) {
				return null;
			}
			Resource file = dir.getResource(datasourceId + ".json");
			if (!file.exists() || file.isDirectory()) {
				return null;
			}
			byte[] bytes = file.read();
			if (bytes == null || bytes.length == 0) {
				return null;
			}
			return JsonUtils.readValue(bytes, MetadataSnapshot.class);
		} catch (Exception e) {
			logger.warn("读取元数据快照失败：{}", e.getMessage());
			return null;
		}
	}
}

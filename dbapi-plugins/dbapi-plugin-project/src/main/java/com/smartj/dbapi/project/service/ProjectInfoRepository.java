package com.smartj.dbapi.project.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.project.model.ProjectInfo;
import com.smartj.dbapi.project.model.ProjectResponseConfig;
import com.smartj.dbapi.utils.JsonUtils;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 项目信息存储（dbapi_project 表）
 */
public class ProjectInfoRepository {

	private static final Logger logger = LoggerFactory.getLogger(ProjectInfoRepository.class);

	private static final String GROUP_ID = "project:0";

	private static final long RETRY_INTERVAL_MS = 60_000L;

	private static final String COLUMNS = "id, name, path, base_path, default_data_source_key, data_source_keys, "
			+ "status, response_config, description, create_time, create_by, update_time, update_by";

	private static final String CREATE_TABLE_SQL = "CREATE TABLE IF NOT EXISTS dbapi_project ("
			+ "id varchar(64) NOT NULL,"
			+ "name varchar(128) NOT NULL,"
			+ "path varchar(64) NOT NULL,"
			+ "base_path varchar(255) NOT NULL,"
			+ "default_data_source_key varchar(128) DEFAULT NULL,"
			+ "data_source_keys text,"
			+ "status int NOT NULL DEFAULT 1,"
			+ "response_config text,"
			+ "description varchar(1024) DEFAULT NULL,"
			+ "create_time bigint DEFAULT NULL,"
			+ "create_by varchar(64) DEFAULT NULL,"
			+ "update_time bigint DEFAULT NULL,"
			+ "update_by varchar(64) DEFAULT NULL,"
			+ "PRIMARY KEY (id),"
			+ "UNIQUE KEY uk_project_path (path))";

	private static final String INSERT_SQL = "INSERT INTO dbapi_project (" + COLUMNS
			+ ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

	private static final String UPDATE_SQL = "UPDATE dbapi_project SET name = ?, path = ?, base_path = ?, "
			+ "default_data_source_key = ?, data_source_keys = ?, status = ?, response_config = ?, description = ?, "
			+ "update_time = ?, update_by = ? WHERE id = ?";

	private static final RowMapper<ProjectInfo> ROW_MAPPER = (rs, rowNum) -> mapRow(rs);

	private final ObjectProvider<DataSource> dataSourceProvider;

	private final ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider;

	private final ObjectProvider<MagicAPIProperties> propertiesProvider;

	private volatile boolean tableChecked;

	private volatile long retryAt;

	public ProjectInfoRepository(ObjectProvider<DataSource> dataSourceProvider,
								 ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider,
								 ObjectProvider<MagicAPIProperties> propertiesProvider) {
		this.dataSourceProvider = dataSourceProvider;
		this.dynamicDataSourceProvider = dynamicDataSourceProvider;
		this.propertiesProvider = propertiesProvider;
	}

	public List<ProjectInfo> list() {
		JdbcTemplate template = jdbcTemplate();
		return template.query("SELECT " + COLUMNS + " FROM dbapi_project ORDER BY name, id", ROW_MAPPER);
	}

	public ProjectInfo findById(String id) {
		if (StringUtils.isBlank(id)) {
			return null;
		}
		return queryOne("SELECT " + COLUMNS + " FROM dbapi_project WHERE id = ?", id.trim());
	}

	public ProjectInfo findByPath(String path) {
		if (StringUtils.isBlank(path)) {
			return null;
		}
		return queryOne("SELECT " + COLUMNS + " FROM dbapi_project WHERE path = ?", path.trim());
	}

	private ProjectInfo queryOne(String sql, Object arg) {
		List<ProjectInfo> result = jdbcTemplate().query(sql, ROW_MAPPER, arg);
		return result.isEmpty() ? null : result.get(0);
	}

	public boolean insert(ProjectInfo project) {
		Object[] args = new Object[]{
				project.getId(),
				project.getName(),
				project.getPath(),
				project.getBasePath(),
				project.getDefaultDataSourceKey(),
				jsonList(project.getDataSourceKeys()),
				project.getStatus() == null ? 1 : project.getStatus(),
				jsonConfig(project.getResponseConfig()),
				project.getDescription(),
				project.getCreateTime(),
				project.getCreateBy(),
				project.getUpdateTime(),
				project.getUpdateBy()
		};
		return jdbcTemplate().update(INSERT_SQL, args) > 0;
	}

	public boolean update(ProjectInfo project) {
		Object[] args = new Object[]{
				project.getName(),
				project.getPath(),
				project.getBasePath(),
				project.getDefaultDataSourceKey(),
				jsonList(project.getDataSourceKeys()),
				project.getStatus() == null ? 1 : project.getStatus(),
				jsonConfig(project.getResponseConfig()),
				project.getDescription(),
				project.getUpdateTime(),
				project.getUpdateBy(),
				project.getId()
		};
		return jdbcTemplate().update(UPDATE_SQL, args) > 0;
	}

	public boolean delete(String id) {
		if (StringUtils.isBlank(id)) {
			return false;
		}
		return jdbcTemplate().update("DELETE FROM dbapi_project WHERE id = ?", id.trim()) > 0;
	}

	private static ProjectInfo mapRow(ResultSet rs) throws SQLException {
		ProjectInfo info = new ProjectInfo();
		info.setId(rs.getString("id"));
		info.setName(rs.getString("name"));
		info.setPath(rs.getString("path"));
		info.setBasePath(rs.getString("base_path"));
		info.setDefaultDataSourceKey(rs.getString("default_data_source_key"));
		String dataSourceKeys = rs.getString("data_source_keys");
		if (StringUtils.isNotBlank(dataSourceKeys)) {
			List<String> keys = JsonUtils.readValue(dataSourceKeys, new TypeReference<List<String>>() {
			});
			info.setDataSourceKeys(keys == null ? new ArrayList<>() : new ArrayList<>(keys));
		} else {
			info.setDataSourceKeys(new ArrayList<>());
		}
		info.setStatus(rs.getInt("status"));
		String responseConfig = rs.getString("response_config");
		if (StringUtils.isNotBlank(responseConfig)) {
			info.setResponseConfig(JsonUtils.readValue(responseConfig, ProjectResponseConfig.class));
		}
		info.setDescription(rs.getString("description"));
		info.setCreateTime(getLong(rs, "create_time"));
		info.setCreateBy(rs.getString("create_by"));
		info.setUpdateTime(getLong(rs, "update_time"));
		info.setUpdateBy(rs.getString("update_by"));
		info.setGroupId(GROUP_ID);
		return info;
	}

	private static Long getLong(ResultSet rs, String column) throws SQLException {
		long value = rs.getLong(column);
		return rs.wasNull() ? null : value;
	}

	private String jsonList(List<String> list) {
		String json = JsonUtils.toJsonStringWithoutPretty(list == null ? Collections.emptyList() : list);
		return json == null ? "[]" : json;
	}

	private String jsonConfig(ProjectResponseConfig config) {
		if (config == null) {
			return null;
		}
		return JsonUtils.toJsonStringWithoutPretty(config);
	}

	private JdbcTemplate jdbcTemplate() {
		JdbcTemplate template = new JdbcTemplate(resolveDataSource());
		ensureTable(template);
		return template;
	}

	private DataSource resolveDataSource() {
		MagicDynamicDataSource dynamicDataSource = dynamicDataSourceProvider.getIfAvailable();
		MagicAPIProperties properties = propertiesProvider.getIfAvailable();
		String key = properties == null ? null : properties.getResource().getDatasource();
		if (StringUtils.isNotBlank(key)) {
			if (dynamicDataSource != null && dynamicDataSource.containsDataSource(key)) {
				return dynamicDataSource.getDataSource(key).getDataSource();
			}
			throw new IllegalStateException("找不到项目数据源：" + key);
		}
		if (dynamicDataSource != null && !dynamicDataSource.isEmpty()) {
			try {
				return dynamicDataSource.getDataSource().getDataSource();
			} catch (Exception ignored) {
			}
		}
		DataSource dataSource = dataSourceProvider.getIfAvailable();
		if (dataSource != null) {
			return dataSource;
		}
		throw new IllegalStateException("未配置项目数据源，请配置 spring.datasource 或 dbapi.resource.datasource");
	}

	private void ensureTable(JdbcTemplate template) {
		if (tableChecked) {
			return;
		}
		if (System.currentTimeMillis() < retryAt) {
			return;
		}
		synchronized (this) {
			if (tableChecked) {
				return;
			}
			try {
				template.execute(CREATE_TABLE_SQL);
				tableChecked = true;
			} catch (Exception e) {
				retryAt = System.currentTimeMillis() + RETRY_INTERVAL_MS;
				logger.warn("自动创建项目表 dbapi_project 失败：{}", e.getMessage());
			}
		}
	}
}

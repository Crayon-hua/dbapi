package com.smartj.dbapi.audit.sink;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import com.smartj.dbapi.audit.config.MagicAuditConfig;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.ext.audit.AuditSink;
import com.smartj.dbapi.audit.service.AuditDataSourceResolver;
import com.smartj.dbapi.audit.support.AuditMaskUtils;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 默认数据库审计 Sink，写入 magic_audit_log 表。
 */
public class JdbcAuditSink implements AuditSink {

	private static final Logger logger = LoggerFactory.getLogger(JdbcAuditSink.class);

	private static final String INSERT_SQL = "INSERT INTO magic_audit_log ("
			+ "id, trace_id, project_code, category, operation, actor_id, actor_name, client_ip, source, method, path, "
			+ "api_id, api_name, datasource_key, sql_text, sql_fingerprint, tables, params_json, affected_rows, duration_ms, "
			+ "status, error_message, detail_json, event_time, prev_hash, event_hash"
			+ ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";

	private static final String CREATE_TABLE_SQL = "CREATE TABLE IF NOT EXISTS magic_audit_log ("
			+ "id varchar(64) NOT NULL,"
			+ "trace_id varchar(64) DEFAULT NULL,"
			+ "project_code varchar(64) DEFAULT NULL,"
			+ "category varchar(32) NOT NULL,"
			+ "operation varchar(32) NOT NULL,"
			+ "actor_id varchar(64) DEFAULT NULL,"
			+ "actor_name varchar(128) DEFAULT NULL,"
			+ "client_ip varchar(64) DEFAULT NULL,"
			+ "source varchar(32) DEFAULT NULL,"
			+ "method varchar(16) DEFAULT NULL,"
			+ "path varchar(512) DEFAULT NULL,"
			+ "api_id varchar(64) DEFAULT NULL,"
			+ "api_name varchar(128) DEFAULT NULL,"
			+ "datasource_key varchar(128) DEFAULT NULL,"
			+ "sql_text text,"
			+ "sql_fingerprint varchar(64) DEFAULT NULL,"
			+ "tables varchar(512) DEFAULT NULL,"
			+ "params_json text,"
			+ "affected_rows bigint DEFAULT NULL,"
			+ "duration_ms bigint DEFAULT NULL,"
			+ "status varchar(16) NOT NULL,"
			+ "error_message varchar(1024) DEFAULT NULL,"
			+ "detail_json text,"
			+ "event_time bigint NOT NULL,"
			+ "prev_hash varchar(64) DEFAULT NULL,"
			+ "event_hash varchar(64) DEFAULT NULL,"
			+ "PRIMARY KEY (id))";

	private static final List<String> INDEX_SQLS = Arrays.asList(
			"CREATE INDEX idx_audit_time ON magic_audit_log(event_time)",
			"CREATE INDEX idx_audit_project ON magic_audit_log(project_code, event_time)",
			"CREATE INDEX idx_audit_actor ON magic_audit_log(actor_id, event_time)",
			"CREATE INDEX idx_audit_api ON magic_audit_log(api_id, event_time)");

	private final MagicAuditConfig config;

	private final AuditDataSourceResolver resolver;

	private final AtomicBoolean tableChecked = new AtomicBoolean(false);

	private static final long RETRY_INTERVAL_MS = 60_000L;

	private final java.util.concurrent.atomic.AtomicLong retryAt = new java.util.concurrent.atomic.AtomicLong();

	private ScheduledExecutorService cleaner;

	public JdbcAuditSink(MagicAuditConfig config, AuditDataSourceResolver resolver) {
		this.config = config;
		this.resolver = resolver;
	}

	@Override
	public String name() {
		return "database";
	}

	@PostConstruct
	public void startCleaner() {
		if (config.isEnable() && config.getRetainDays() > 0) {
			cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
				Thread thread = new Thread(r, "dbapi-audit-cleaner");
				thread.setDaemon(true);
				return thread;
			});
			cleaner.scheduleAtFixedRate(this::cleanExpired, 1, 1, TimeUnit.HOURS);
		}
	}

	@PreDestroy
	public void stopCleaner() {
		if (cleaner != null) {
			cleaner.shutdownNow();
		}
	}

	@Override
	public void write(List<AuditEvent> events) {
		if (events == null || events.isEmpty()) {
			return;
		}
		JdbcTemplate jdbcTemplate = resolver.jdbcTemplate();
		ensureTable(jdbcTemplate);
		int configuredMaxLength = config.getSql().getMaxLength();
		int maxTextLength = configuredMaxLength > 0 ? configuredMaxLength : 4000;
		jdbcTemplate.batchUpdate(INSERT_SQL, events, events.size(), (ps, event) -> setParameters(ps, event, maxTextLength));
	}

	@Override
	public String lastHash() {
		if (!config.isEnable() || !config.isHashChain()) {
			return null;
		}
		try {
			return resolver.jdbcTemplate().query(connection -> {
				PreparedStatement ps = connection.prepareStatement(
						"SELECT event_hash FROM magic_audit_log WHERE event_hash IS NOT NULL ORDER BY event_time DESC, id DESC");
				ps.setMaxRows(1);
				return ps;
			}, rs -> rs.next() ? rs.getString(1) : null);
		} catch (Exception e) {
			logger.warn("恢复审计哈希链失败：{}", e.getMessage());
			return null;
		}
	}

	private void ensureTable(JdbcTemplate jdbcTemplate) {
		if (!config.getJdbc().isAutoCreate() || tableChecked.get()) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now < retryAt.get()) {
			return;
		}
		if (tableChecked.compareAndSet(false, true)) {
			try {
				jdbcTemplate.execute(CREATE_TABLE_SQL);
				for (String indexSql : INDEX_SQLS) {
					try {
						jdbcTemplate.execute(indexSql);
					} catch (Exception ignored) {
					}
				}
			} catch (Exception e) {
				tableChecked.set(false);
				retryAt.set(System.currentTimeMillis() + RETRY_INTERVAL_MS);
				logger.warn("自动创建审计表 magic_audit_log 失败：{}", e.getMessage());
			}
		}
	}

	private void setParameters(PreparedStatement ps, AuditEvent event, int maxTextLength) throws SQLException {
		setString(ps, 1, event.getId(), 64);
		setString(ps, 2, event.getTraceId(), 64);
		setString(ps, 3, event.getProjectCode(), 64);
		setString(ps, 4, event.getCategory(), 32);
		setString(ps, 5, event.getOperation(), 32);
		setString(ps, 6, event.getActorId(), 64);
		setString(ps, 7, event.getActorName(), 128);
		setString(ps, 8, event.getClientIp(), 64);
		setString(ps, 9, event.getSource(), 32);
		setString(ps, 10, event.getMethod(), 16);
		setString(ps, 11, event.getPath(), 512);
		setString(ps, 12, event.getApiId(), 64);
		setString(ps, 13, event.getApiName(), 128);
		setString(ps, 14, event.getDatasourceKey(), 128);
		setString(ps, 15, AuditMaskUtils.truncate(event.getSqlText(), maxTextLength), maxTextLength);
		setString(ps, 16, event.getSqlFingerprint(), 64);
		setString(ps, 17, event.getTables(), 512);
		setString(ps, 18, AuditMaskUtils.truncate(event.getParamsJson(), maxTextLength), maxTextLength);
		setLong(ps, 19, event.getAffectedRows());
		setLong(ps, 20, event.getDurationMs());
		setString(ps, 21, event.getStatus(), 16);
		setString(ps, 22, event.getErrorMessage(), 1024);
		setString(ps, 23, AuditMaskUtils.truncate(event.getDetailJson(), maxTextLength), maxTextLength);
		setLong(ps, 24, event.getEventTime() == null ? System.currentTimeMillis() : event.getEventTime());
		setString(ps, 25, event.getPrevHash(), 64);
		setString(ps, 26, event.getEventHash(), 64);
	}

	private void setString(PreparedStatement ps, int index, String value, int maxLength) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.VARCHAR);
		} else {
			ps.setString(index, AuditMaskUtils.truncate(value, maxLength));
		}
	}

	private void setLong(PreparedStatement ps, int index, Long value) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.BIGINT);
		} else {
			ps.setLong(index, value);
		}
	}

	private void cleanExpired() {
		try {
			int retainDays = config.getRetainDays();
			if (retainDays <= 0) {
				return;
			}
			long cutoff = System.currentTimeMillis() - retainDays * 86400000L;
			JdbcTemplate jdbcTemplate = resolver.jdbcTemplate();
			int count = jdbcTemplate.update("DELETE FROM magic_audit_log WHERE event_time < ?", cutoff);
			if (count > 0) {
				logger.info("已清理过期审计日志{}条", count);
			}
		} catch (Exception e) {
			logger.warn("清理过期审计日志失败：{}", e.getMessage());
		}
	}
}

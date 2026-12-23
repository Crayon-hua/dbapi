package com.smartj.dbapi.audit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 审计日志配置。
 */
@ConfigurationProperties(prefix = "dbapi.audit")
public class MagicAuditConfig {

	private boolean enable = false;

	private String sinks = "database";

	private String datasource;

	private int batchSize = 200;

	private long flushInterval = 1000;

	private int queueCapacity = 10000;

	private int maxRetries = 3;

	private int retainDays = 180;

	private boolean hashChain = false;

	private List<String> maskKeys = new ArrayList<>(Arrays.asList(
			"password", "passwd", "pwd", "token", "secret", "secretkey", "accesskey", "credential"));

	private Sql sql = new Sql();

	private Jdbc jdbc = new Jdbc();

	public boolean isEnable() {
		return enable;
	}

	public void setEnable(boolean enable) {
		this.enable = enable;
	}

	public String getSinks() {
		return sinks;
	}

	public void setSinks(String sinks) {
		this.sinks = sinks;
	}

	public List<String> sinkNames() {
		List<String> names = new ArrayList<>();
		if (sinks != null) {
			for (String name : sinks.split(",")) {
				if (name != null && !name.trim().isEmpty()) {
					names.add(name.trim());
				}
			}
		}
		if (names.isEmpty()) {
			names.add("database");
		}
		return names;
	}

	public String getDatasource() {
		return datasource;
	}

	public void setDatasource(String datasource) {
		this.datasource = datasource;
	}

	public int getBatchSize() {
		return batchSize;
	}

	public void setBatchSize(int batchSize) {
		this.batchSize = batchSize;
	}

	public long getFlushInterval() {
		return flushInterval;
	}

	public void setFlushInterval(long flushInterval) {
		this.flushInterval = flushInterval;
	}

	public int getQueueCapacity() {
		return queueCapacity;
	}

	public void setQueueCapacity(int queueCapacity) {
		this.queueCapacity = queueCapacity;
	}

	public int getMaxRetries() {
		return maxRetries;
	}

	public void setMaxRetries(int maxRetries) {
		this.maxRetries = maxRetries;
	}

	public int getRetainDays() {
		return retainDays;
	}

	public void setRetainDays(int retainDays) {
		this.retainDays = retainDays;
	}

	public boolean isHashChain() {
		return hashChain;
	}

	public void setHashChain(boolean hashChain) {
		this.hashChain = hashChain;
	}

	public List<String> getMaskKeys() {
		return maskKeys;
	}

	public void setMaskKeys(List<String> maskKeys) {
		this.maskKeys = maskKeys;
	}

	public Sql getSql() {
		return sql;
	}

	public void setSql(Sql sql) {
		this.sql = sql;
	}

	public Jdbc getJdbc() {
		return jdbc;
	}

	public void setJdbc(Jdbc jdbc) {
		this.jdbc = jdbc;
	}

	public static class Sql {

		private boolean record = true;

		private int maxLength = 4000;

		public boolean isRecord() {
			return record;
		}

		public void setRecord(boolean record) {
			this.record = record;
		}

		public int getMaxLength() {
			return maxLength;
		}

		public void setMaxLength(int maxLength) {
			this.maxLength = maxLength;
		}
	}

	public static class Jdbc {

		private boolean autoCreate = false;

		public boolean isAutoCreate() {
			return autoCreate;
		}

		public void setAutoCreate(boolean autoCreate) {
			this.autoCreate = autoCreate;
		}
	}
}

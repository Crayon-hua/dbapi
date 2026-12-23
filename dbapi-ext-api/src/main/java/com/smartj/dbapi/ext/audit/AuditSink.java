package com.smartj.dbapi.ext.audit;

import java.util.List;

/**
 * 审计日志存储 SPI。实现需线程安全，异常不应影响业务。
 */
public interface AuditSink {

	/**
	 * 唯一名称，用于配置 dbapi.audit.sinks=database,file
	 */
	String name();

	/**
	 * 批量写入
	 */
	void write(List<AuditEvent> events);

	default void flush() {
	}

	default void close() {
	}

	default String lastHash() {
		return null;
	}
}

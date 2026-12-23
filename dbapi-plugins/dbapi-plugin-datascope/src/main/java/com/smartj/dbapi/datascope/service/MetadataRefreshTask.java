package com.smartj.dbapi.datascope.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import com.smartj.dbapi.datascope.config.MagicDatascopeConfig;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 元数据定时刷新任务，仅在 metadataRefreshDays > 0 时启动。
 */
public class MetadataRefreshTask implements InitializingBean, DisposableBean {

	private static final Logger logger = LoggerFactory.getLogger(MetadataRefreshTask.class);

	private final MetadataService metadataService;

	private final MagicDatascopeConfig config;

	private ScheduledExecutorService executor;

	public MetadataRefreshTask(MetadataService metadataService, MagicDatascopeConfig config) {
		this.metadataService = metadataService;
		this.config = config;
	}

	@Override
	public void afterPropertiesSet() {
		int days = config.getMetadataRefreshDays();
		if (days <= 0) {
			return;
		}
		long periodHours = Math.max(1, days) * 24L;
		executor = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread thread = new Thread(r, "dbapi-metadata-refresh");
			thread.setDaemon(true);
			return thread;
		});
		executor.scheduleAtFixedRate(() -> {
			try {
				metadataService.refreshAll();
			} catch (Throwable e) {
				logger.warn("元数据定时刷新异常：{}", e.getMessage());
			}
		}, periodHours, periodHours, TimeUnit.HOURS);
	}

	@Override
	public void destroy() {
		if (executor != null) {
			executor.shutdownNow();
		}
	}
}

package com.smartj.dbapi.audit.recorder;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import com.smartj.dbapi.audit.config.MagicAuditConfig;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.ext.audit.AuditSink;
import com.smartj.dbapi.audit.support.AuditMaskUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 审计记录门面：有界队列 + 独立线程批量投递到已启用的 Sink。
 */
public class AuditRecorder implements DisposableBean {

	private static final Logger logger = LoggerFactory.getLogger(AuditRecorder.class);

	private final MagicAuditConfig config;

	private final ObjectProvider<List<AuditSink>> sinkProvider;

	private final AtomicLong droppedCount = new AtomicLong();

	private final AtomicLong failedCount = new AtomicLong();

	private BlockingQueue<AuditEvent> queue;

	private final java.util.List<AuditSink> enabledSinks = new java.util.concurrent.CopyOnWriteArrayList<>();

	private ExecutorService executor;

	private volatile boolean running = false;

	private String lastHash;

	public AuditRecorder(MagicAuditConfig config, ObjectProvider<List<AuditSink>> sinkProvider) {
		this.config = config;
		this.sinkProvider = sinkProvider;
	}

	@PostConstruct
	public void start() {
		if (!config.isEnable()) {
			logger.info("审计日志未启用（dbapi.audit.enable=false）");
			return;
		}
		this.queue = new ArrayBlockingQueue<>(Math.max(1, config.getQueueCapacity()));
		resolveSinks();
		if (config.isHashChain()) {
			for (AuditSink sink : enabledSinks) {
				String restored = sink.lastHash();
				if (restored != null && !restored.isEmpty()) {
					this.lastHash = restored;
					break;
				}
			}
		}
		this.running = true;
		this.executor = Executors.newSingleThreadExecutor(r -> {
			Thread thread = new Thread(r, "dbapi-audit-writer");
			thread.setDaemon(true);
			return thread;
		});
		this.executor.submit(this::runLoop);
		logger.info("审计日志已启用，sinks={}", enabledSinks.stream().map(AuditSink::name).reduce((a, b) -> a + "," + b).orElse("无"));
	}

	private void resolveSinks() {
		List<AuditSink> all = sinkProvider.getIfAvailable(Collections::emptyList);
		List<String> configured = config.sinkNames();
		List<AuditSink> matched = new ArrayList<>();
		for (String name : configured) {
			AuditSink found = null;
			for (AuditSink sink : all) {
				if (name.equals(sink.name())) {
					found = sink;
					break;
				}
			}
			if (found == null) {
				logger.warn("未找到配置的审计 Sink：{}", name);
			} else {
				matched.add(found);
			}
		}
		this.enabledSinks.clear();
		this.enabledSinks.addAll(matched);
	}

	public void registerSink(AuditSink sink) {
		if (sink != null && !enabledSinks.contains(sink)) {
			enabledSinks.add(sink);
		}
	}

	public void unregisterSink(AuditSink sink) {
		if (sink != null && enabledSinks.remove(sink)) {
			try {
				sink.flush();
			} catch (Throwable e) {
				logger.warn("刷新审计 Sink[{}]失败：{}", sink.name(), e.getMessage());
			}
		}
	}

	public boolean isEnabled() {
		return config.isEnable();
	}

	public long getDroppedCount() {
		return droppedCount.get();
	}

	public long getFailedCount() {
		return failedCount.get();
	}

	public void record(AuditEvent event) {
		if (!config.isEnable() || event == null) {
			return;
		}
		try {
			if (event.getId() == null) {
				event.setId(UUID.randomUUID().toString().replace("-", ""));
			}
			if (event.getEventTime() == null) {
				event.setEventTime(System.currentTimeMillis());
			}
			if (event.getStatus() == null) {
				event.setStatus("SUCCESS");
			}
			if (event.getCategory() == null) {
				event.setCategory("SYSTEM");
			}
			if (event.getOperation() == null) {
				event.setOperation("UNKNOWN");
			}
			BlockingQueue<AuditEvent> targetQueue = this.queue;
			if (targetQueue == null || !targetQueue.offer(event)) {
				long count = droppedCount.incrementAndGet();
				if (count == 1 || count % 100 == 0) {
					logger.warn("审计事件队列已满，已丢弃{}条审计事件", count);
				}
			}
		} catch (Throwable e) {
			logger.warn("记录审计事件失败", e);
		}
	}

	private void runLoop() {
		int batchSize = Math.max(1, config.getBatchSize());
		long flushInterval = Math.max(10, config.getFlushInterval());
		while (running || !queue.isEmpty()) {
			try {
				AuditEvent first = queue.poll(flushInterval, TimeUnit.MILLISECONDS);
				if (first == null) {
					flushSinks();
					continue;
				}
				List<AuditEvent> batch = new ArrayList<>(batchSize);
				batch.add(first);
				if (batchSize > 1) {
					queue.drainTo(batch, batchSize - 1);
				}
				flushBatch(batch);
			} catch (InterruptedException e) {
				if (!running) {
					break;
				}
			} catch (Throwable e) {
				logger.error("审计写入线程出现异常", e);
			}
		}
		flushSinks();
	}

	private void flushBatch(List<AuditEvent> batch) {
		if (batch == null || batch.isEmpty()) {
			return;
		}
		if (config.isHashChain()) {
			applyHashChain(batch);
		}
		for (AuditSink sink : enabledSinks) {
			int attempts = Math.max(1, config.getMaxRetries());
			for (int attempt = 1; attempt <= attempts; attempt++) {
				try {
					sink.write(batch);
					break;
				} catch (Throwable e) {
					if (attempt >= attempts) {
						failedCount.addAndGet(batch.size());
						logger.error("写入审计 Sink[{}]失败，已重试{}次，丢失{}条事件：{}", sink.name(), attempts, batch.size(), e.getMessage());
					} else {
						try {
							Thread.sleep(200L * attempt);
						} catch (InterruptedException interrupted) {
							Thread.currentThread().interrupt();
							break;
						}
					}
				}
			}
		}
	}

	private void applyHashChain(List<AuditEvent> batch) {
		String previous = lastHash;
		for (AuditEvent event : batch) {
			event.setPrevHash(previous);
			event.setEventHash(computeHash(event));
			previous = event.getEventHash();
		}
		lastHash = previous;
	}

	private String computeHash(AuditEvent event) {
		StringBuilder builder = new StringBuilder(512);
		append(builder, event.getId());
		append(builder, event.getTraceId());
		append(builder, event.getProjectCode());
		append(builder, event.getCategory());
		append(builder, event.getOperation());
		append(builder, event.getActorId());
		append(builder, event.getActorName());
		append(builder, event.getClientIp());
		append(builder, event.getSource());
		append(builder, event.getMethod());
		append(builder, event.getPath());
		append(builder, event.getApiId());
		append(builder, event.getApiName());
		append(builder, event.getDatasourceKey());
		append(builder, event.getSqlText());
		append(builder, event.getSqlFingerprint());
		append(builder, event.getTables());
		append(builder, event.getParamsJson());
		append(builder, event.getAffectedRows());
		append(builder, event.getDurationMs());
		append(builder, event.getStatus());
		append(builder, event.getErrorMessage());
		append(builder, event.getDetailJson());
		append(builder, event.getEventTime());
		append(builder, event.getPrevHash());
		return AuditMaskUtils.sha256(builder.toString());
	}

	private void append(StringBuilder builder, Object value) {
		builder.append(value == null ? "" : value).append('\u0001');
	}

	private void flushSinks() {
		for (AuditSink sink : enabledSinks) {
			try {
				sink.flush();
			} catch (Throwable e) {
				logger.warn("刷新审计 Sink[{}]失败：{}", sink.name(), e.getMessage());
			}
		}
	}

	@Override
	public void destroy() {
		if (!config.isEnable()) {
			return;
		}
		running = false;
		if (executor != null) {
			executor.shutdown();
			try {
				if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
					executor.shutdownNow();
					executor.awaitTermination(2, TimeUnit.SECONDS);
				}
			} catch (InterruptedException e) {
				executor.shutdownNow();
				Thread.currentThread().interrupt();
			}
		}
		if (queue != null && !queue.isEmpty()) {
			List<AuditEvent> remaining = new ArrayList<>();
			queue.drainTo(remaining);
			flushBatch(remaining);
		}
		for (AuditSink sink : enabledSinks) {
			try {
				sink.flush();
			} catch (Throwable ignored) {
			}
			try {
				sink.close();
			} catch (Throwable ignored) {
			}
		}
	}
}

package com.smartj.dbapi.market.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.smartj.dbapi.core.plugin.MagicExtensionRegistry;
import com.smartj.dbapi.ext.audit.AuditSink;
import com.smartj.dbapi.ext.plugin.PluginContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 插件运行时上下文实现，记录所有注册项并在卸载时反向清理。
 */
public class PluginContextImpl implements PluginContext {

	private static final Logger logger = LoggerFactory.getLogger(PluginContextImpl.class);

	private final MagicExtensionRegistry registry;

	private final ClassLoader pluginClassLoader;

	private final Map<String, Object> attributes = new ConcurrentHashMap<>();

	private final List<AutoCloseable> cleanups = new ArrayList<>();

	private boolean closed = false;

	public PluginContextImpl(MagicExtensionRegistry registry, ClassLoader pluginClassLoader) {
		this.registry = registry;
		this.pluginClassLoader = pluginClassLoader;
	}

	private void track(AutoCloseable closeable) {
		if (closeable != null) {
			cleanups.add(closeable);
		}
	}

	@Override
	public void registerScriptModule(String name, Object module, boolean autoImport) {
		track(registry.registerScriptModule(name, module, autoImport));
	}

	@Override
	public void registerFunction(Object function) {
		track(registry.registerFunction(function));
	}

	@Override
	public void registerExtension(Object extension) {
		track(registry.registerExtension(extension));
	}

	@Override
	public void registerResourceType(Object storage, Object registry) {
		track(this.registry.registerResourceType(storage, registry));
	}

	@Override
	public AutoCloseable registerController(Object controller) {
		AutoCloseable closeable = registry.registerController(controller);
		track(closeable);
		return closeable;
	}

	@Override
	public void registerRequestInterceptor(Object interceptor) {
		track(registry.registerRequestInterceptor(interceptor));
	}

	@Override
	public void registerSqlInterceptor(Object interceptor) {
		track(registry.registerSqlInterceptor(interceptor));
	}

	@Override
	public void registerDialect(Object dialect) {
		track(registry.registerDialect(dialect));
	}

	@Override
	public void registerDriverDescriptor(Object info) {
		track(registry.registerDriverDescriptor(info));
	}

	@Override
	public void registerAuditSink(AuditSink sink) {
		track(registry.registerAuditSink(sink));
	}

	@Override
	public Map<String, Object> attributes() {
		return attributes;
	}

	@Override
	public ClassLoader pluginClassLoader() {
		return pluginClassLoader;
	}

	public synchronized void close() {
		if (closed) {
			return;
		}
		closed = true;
		for (int i = cleanups.size() - 1; i >= 0; i--) {
			try {
				cleanups.get(i).close();
			} catch (Throwable e) {
				logger.warn("清理插件注册项失败", e);
			}
		}
		cleanups.clear();
		this.registry.purgeClassLoader(pluginClassLoader);
	}
}

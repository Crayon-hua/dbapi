package com.smartj.dbapi.ext.plugin;

import com.smartj.dbapi.ext.audit.AuditSink;

import java.util.Map;

/**
 * 插件运行时上下文。接口参数保持 Object 以避免 ext-api 依赖 core。
 */
public interface PluginContext {

	void registerScriptModule(String name, Object module, boolean autoImport);

	void registerFunction(Object function);

	void registerExtension(Object extension);

	void registerResourceType(Object storage, Object registry);

	AutoCloseable registerController(Object controller);

	void registerRequestInterceptor(Object interceptor);

	void registerSqlInterceptor(Object interceptor);

	void registerDialect(Object dialect);

	void registerDriverDescriptor(Object info);

	void registerAuditSink(AuditSink sink);

	Map<String, Object> attributes();

	ClassLoader pluginClassLoader();
}

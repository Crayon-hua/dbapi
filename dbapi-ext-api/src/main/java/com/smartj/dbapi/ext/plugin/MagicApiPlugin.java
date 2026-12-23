package com.smartj.dbapi.ext.plugin;

/**
 * 插件运行接口。
 */
public interface MagicApiPlugin {

	PluginDescriptor descriptor();

	void start(PluginContext context) throws Exception;

	void stop() throws Exception;
}

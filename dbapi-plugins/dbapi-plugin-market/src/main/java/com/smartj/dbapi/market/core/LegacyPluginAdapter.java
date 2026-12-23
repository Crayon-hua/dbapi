package com.smartj.dbapi.market.core;

import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.market.model.InstalledPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 将编译期集成的插件包装为只读列表项。
 */
public class LegacyPluginAdapter {

	private final List<MagicPluginConfiguration> configurations;

	private final Class<?> excludeType;

	private final String coreVersion;

	public LegacyPluginAdapter(List<MagicPluginConfiguration> configurations, Class<?> excludeType, String coreVersion) {
		this.configurations = configurations == null ? Collections.emptyList() : configurations;
		this.excludeType = excludeType;
		this.coreVersion = coreVersion;
	}

	public List<InstalledPlugin> list() {
		List<InstalledPlugin> result = new ArrayList<>();
		for (MagicPluginConfiguration configuration : configurations) {
			if (excludeType != null && excludeType.isInstance(configuration)) {
				continue;
			}
			Plugin plugin;
			try {
				plugin = configuration.plugin();
			} catch (Exception e) {
				plugin = null;
			}
			if (plugin == null) {
				continue;
			}
			InstalledPlugin item = new InstalledPlugin();
			item.setId("legacy:" + configuration.getClass().getName());
			item.setName(plugin.getName());
			item.setVersion(coreVersion);
			item.setStatus("enabled");
			item.setLifecycle("STARTED");
			item.setEnabled(true);
			item.setSource("classpath");
			item.setDescription("编译期内置插件");
			item.setLegacy(true);
			item.setUninstallable(false);
			result.add(item);
		}
		return result;
	}
}

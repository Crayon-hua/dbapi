package com.smartj.dbapi.market.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 插件状态文件。
 */
public class PluginStateFile {

	private List<PluginState> plugins = new ArrayList<>();

	public List<PluginState> getPlugins() {
		return plugins;
	}

	public void setPlugins(List<PluginState> plugins) {
		this.plugins = plugins == null ? new ArrayList<>() : plugins;
	}
}

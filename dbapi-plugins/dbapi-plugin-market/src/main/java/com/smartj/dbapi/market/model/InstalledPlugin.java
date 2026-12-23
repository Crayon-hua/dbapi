package com.smartj.dbapi.market.model;

import com.smartj.dbapi.ext.plugin.PluginDependency;

import java.util.ArrayList;
import java.util.List;

/**
 * 插件列表展示模型。
 */
public class InstalledPlugin {

	private String id;

	private String name;

	private String version;

	private String apiVersion;

	private String minCoreVersion;

	private String author;

	private String description;

	private List<PluginDependency> dependencies = new ArrayList<>();

	private String entryClass;

	private String editorJs;

	private int[] permissions;

	private String sha256;

	/**
	 * enabled/disabled/failed/missing
	 */
	private String status;

	/**
	 * INSTALLED/LOADED/STARTED/STOPPED/FAILED/UNINSTALLED
	 */
	private String lifecycle;

	private boolean enabled;

	private String error;

	private String source;

	private long installTime;

	private long updateTime;

	private String path;

	private boolean legacy;

	private boolean uninstallable = true;

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getVersion() {
		return version;
	}

	public void setVersion(String version) {
		this.version = version;
	}

	public String getApiVersion() {
		return apiVersion;
	}

	public void setApiVersion(String apiVersion) {
		this.apiVersion = apiVersion;
	}

	public String getMinCoreVersion() {
		return minCoreVersion;
	}

	public void setMinCoreVersion(String minCoreVersion) {
		this.minCoreVersion = minCoreVersion;
	}

	public String getAuthor() {
		return author;
	}

	public void setAuthor(String author) {
		this.author = author;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public List<PluginDependency> getDependencies() {
		return dependencies;
	}

	public void setDependencies(List<PluginDependency> dependencies) {
		this.dependencies = dependencies == null ? new ArrayList<>() : dependencies;
	}

	public String getEntryClass() {
		return entryClass;
	}

	public void setEntryClass(String entryClass) {
		this.entryClass = entryClass;
	}

	public String getEditorJs() {
		return editorJs;
	}

	public void setEditorJs(String editorJs) {
		this.editorJs = editorJs;
	}

	public int[] getPermissions() {
		return permissions;
	}

	public void setPermissions(int[] permissions) {
		this.permissions = permissions;
	}

	public String getSha256() {
		return sha256;
	}

	public void setSha256(String sha256) {
		this.sha256 = sha256;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getLifecycle() {
		return lifecycle;
	}

	public void setLifecycle(String lifecycle) {
		this.lifecycle = lifecycle;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getError() {
		return error;
	}

	public void setError(String error) {
		this.error = error;
	}

	public String getSource() {
		return source;
	}

	public void setSource(String source) {
		this.source = source;
	}

	public long getInstallTime() {
		return installTime;
	}

	public void setInstallTime(long installTime) {
		this.installTime = installTime;
	}

	public long getUpdateTime() {
		return updateTime;
	}

	public void setUpdateTime(long updateTime) {
		this.updateTime = updateTime;
	}

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
	}

	public boolean isLegacy() {
		return legacy;
	}

	public void setLegacy(boolean legacy) {
		this.legacy = legacy;
	}

	public boolean isUninstallable() {
		return uninstallable;
	}

	public void setUninstallable(boolean uninstallable) {
		this.uninstallable = uninstallable;
	}
}

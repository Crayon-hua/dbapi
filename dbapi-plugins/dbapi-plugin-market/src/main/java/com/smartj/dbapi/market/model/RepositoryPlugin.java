package com.smartj.dbapi.market.model;

import com.smartj.dbapi.ext.plugin.PluginDependency;

import java.util.ArrayList;
import java.util.List;

/**
 * 插件仓库条目。
 */
public class RepositoryPlugin {

	private String id;

	private String name;

	private String version;

	private String apiVersion;

	private String minCoreVersion;

	private String author;

	private String description;

	private String url;

	private String sha256;

	private List<PluginDependency> dependencies = new ArrayList<>();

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

	public String getUrl() {
		return url;
	}

	public void setUrl(String url) {
		this.url = url;
	}

	public String getSha256() {
		return sha256;
	}

	public void setSha256(String sha256) {
		this.sha256 = sha256;
	}

	public List<PluginDependency> getDependencies() {
		return dependencies;
	}

	public void setDependencies(List<PluginDependency> dependencies) {
		this.dependencies = dependencies == null ? new ArrayList<>() : dependencies;
	}
}

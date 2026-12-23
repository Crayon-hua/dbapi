package com.smartj.dbapi.ext.plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * 插件描述符。
 */
public class PluginDescriptor {

	private String id;
	private String name;
	private String version;
	private String apiVersion = "1.0";
	private String minCoreVersion;
	private String author;
	private String description;
	private List<PluginDependency> dependencies = new ArrayList<>();
	private String entryClass;
	private String editorJs;
	private int[] permissions;
	private String sha256;
	private String signature;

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
		this.dependencies = dependencies;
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

	public String getSignature() {
		return signature;
	}

	public void setSignature(String signature) {
		this.signature = signature;
	}
}

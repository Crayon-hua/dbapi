package com.smartj.dbapi.market.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * 插件市场配置。
 */
@ConfigurationProperties(prefix = "dbapi.plugin")
public class MagicPluginMarketConfig {

	/**
	 * 是否启用插件市场
	 */
	private boolean enable = true;

	/**
	 * 插件安装根目录
	 */
	private String root;

	/**
	 * 插件仓库地址（http(s) 地址或以 plugins.json 结尾的本地路径/目录）
	 */
	private String repository;

	/**
	 * 是否校验插件签名
	 */
	private boolean verifySignature = false;

	public boolean isEnable() {
		return enable;
	}

	public void setEnable(boolean enable) {
		this.enable = enable;
	}

	public String getRoot() {
		return root;
	}

	public void setRoot(String root) {
		this.root = root;
	}

	public String getRepository() {
		return repository;
	}

	public void setRepository(String repository) {
		this.repository = repository;
	}

	public boolean isVerifySignature() {
		return verifySignature;
	}

	public void setVerifySignature(boolean verifySignature) {
		this.verifySignature = verifySignature;
	}

	public Path getRootPath() {
		if (root == null || root.isBlank()) {
			return Path.of(System.getProperty("user.home"), ".dbapi", "plugins");
		}
		return Path.of(root);
	}
}

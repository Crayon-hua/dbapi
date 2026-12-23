package com.smartj.dbapi.driver.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "dbapi.driver")
public class MagicDriverConfig {

	/**
	 * 驱动仓库根目录，空则 {user.home}/.dbapi/drivers
	 */
	private String root;

	/**
	 * 允许在线下载的 Maven 仓库白名单
	 */
	private List<String> repos = new ArrayList<>();

	private boolean allowUpload = true;

	private boolean allowDownload = true;

	private boolean verifySha256 = true;

	private DataSize maxSize = DataSize.ofMegabytes(100);

	public String getRoot() {
		return root;
	}

	public void setRoot(String root) {
		this.root = root;
	}

	public List<String> getRepos() {
		return repos;
	}

	public void setRepos(List<String> repos) {
		this.repos = repos;
	}

	public boolean isAllowUpload() {
		return allowUpload;
	}

	public void setAllowUpload(boolean allowUpload) {
		this.allowUpload = allowUpload;
	}

	public boolean isAllowDownload() {
		return allowDownload;
	}

	public void setAllowDownload(boolean allowDownload) {
		this.allowDownload = allowDownload;
	}

	public boolean isVerifySha256() {
		return verifySha256;
	}

	public void setVerifySha256(boolean verifySha256) {
		this.verifySha256 = verifySha256;
	}

	public DataSize getMaxSize() {
		return maxSize;
	}

	public void setMaxSize(DataSize maxSize) {
		this.maxSize = maxSize;
	}
}

package com.smartj.dbapi.driver.web;

import com.smartj.dbapi.driver.model.DriverInfo;

public class DriverDownloadRequest {

	private String dbType;

	private String mavenCoord;

	private String sha256;

	private boolean withDependencies = true;

	private String displayName;

	private String driverClass;

	private String urlTemplate;

	private int defaultPort;

	private String identifierQuote;

	private String validationQuery;

	private String systemSchemas;

	private String dialect;

	private String remark;

	public String getDbType() {
		return dbType;
	}

	public void setDbType(String dbType) {
		this.dbType = dbType;
	}

	public String getMavenCoord() {
		return mavenCoord;
	}

	public void setMavenCoord(String mavenCoord) {
		this.mavenCoord = mavenCoord;
	}

	public String getSha256() {
		return sha256;
	}

	public void setSha256(String sha256) {
		this.sha256 = sha256;
	}

	public boolean isWithDependencies() {
		return withDependencies;
	}

	public void setWithDependencies(boolean withDependencies) {
		this.withDependencies = withDependencies;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getDriverClass() {
		return driverClass;
	}

	public void setDriverClass(String driverClass) {
		this.driverClass = driverClass;
	}

	public String getUrlTemplate() {
		return urlTemplate;
	}

	public void setUrlTemplate(String urlTemplate) {
		this.urlTemplate = urlTemplate;
	}

	public int getDefaultPort() {
		return defaultPort;
	}

	public void setDefaultPort(int defaultPort) {
		this.defaultPort = defaultPort;
	}

	public String getIdentifierQuote() {
		return identifierQuote;
	}

	public void setIdentifierQuote(String identifierQuote) {
		this.identifierQuote = identifierQuote;
	}

	public String getValidationQuery() {
		return validationQuery;
	}

	public void setValidationQuery(String validationQuery) {
		this.validationQuery = validationQuery;
	}

	public String getSystemSchemas() {
		return systemSchemas;
	}

	public void setSystemSchemas(String systemSchemas) {
		this.systemSchemas = systemSchemas;
	}

	public String getDialect() {
		return dialect;
	}

	public void setDialect(String dialect) {
		this.dialect = dialect;
	}

	public String getRemark() {
		return remark;
	}

	public void setRemark(String remark) {
		this.remark = remark;
	}
}

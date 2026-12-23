package com.smartj.dbapi.driver.model;

import com.smartj.dbapi.core.model.MagicEntity;

import java.util.List;

/**
 * 动态数据源驱动描述符（资源目录 driver/）
 */
public class DriverInfo extends MagicEntity {

	/**
	 * 数据库类型编码（如 mysql、dm、kingbase）
	 */
	private String dbType;

	/**
	 * 显示名称
	 */
	private String displayName;

	/**
	 * java.sql.Driver 实现类全名
	 */
	private String driverClass;

	/**
	 * JDBC URL 模板
	 */
	private String urlTemplate;

	/**
	 * 默认端口
	 */
	private int defaultPort;

	/**
	 * 标识符引用符
	 */
	private String identifierQuote;

	/**
	 * 连接校验 SQL
	 */
	private String validationQuery;

	/**
	 * 系统 schema（逗号分隔）
	 */
	private String systemSchemas;

	/**
	 * Maven 坐标
	 */
	private String mavenCoord;

	/**
	 * 驱动版本
	 */
	private String driverVersion;

	/**
	 * 相对驱动仓库根目录的安装目录
	 */
	private String filePath;

	/**
	 * SHA-256
	 */
	private String sha256;

	/**
	 * 来源：0=内置目录 1=在线下载 2=手动上传
	 */
	private int source;

	/**
	 * 关联方言编码
	 */
	private String dialect;

	/**
	 * 是否禁用
	 */
	private boolean disabled;

	/**
	 * 备注
	 */
	private String remark;

	/**
	 * 运行时状态：是否已加载
	 */
	private transient Boolean loaded;

	/**
	 * 运行时状态：内置驱动是否在类路径存在
	 */
	private transient Boolean builtinOnClasspath;

	/**
	 * 运行时状态：安装目录内的 jar 列表
	 */
	private transient List<String> jars;

	public String getDbType() {
		return dbType;
	}

	public void setDbType(String dbType) {
		this.dbType = dbType;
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

	public String getMavenCoord() {
		return mavenCoord;
	}

	public void setMavenCoord(String mavenCoord) {
		this.mavenCoord = mavenCoord;
	}

	public String getDriverVersion() {
		return driverVersion;
	}

	public void setDriverVersion(String driverVersion) {
		this.driverVersion = driverVersion;
	}

	public String getFilePath() {
		return filePath;
	}

	public void setFilePath(String filePath) {
		this.filePath = filePath;
	}

	public String getSha256() {
		return sha256;
	}

	public void setSha256(String sha256) {
		this.sha256 = sha256;
	}

	public int getSource() {
		return source;
	}

	public void setSource(int source) {
		this.source = source;
	}

	public String getDialect() {
		return dialect;
	}

	public void setDialect(String dialect) {
		this.dialect = dialect;
	}

	public boolean isDisabled() {
		return disabled;
	}

	public void setDisabled(boolean disabled) {
		this.disabled = disabled;
	}

	public String getRemark() {
		return remark;
	}

	public void setRemark(String remark) {
		this.remark = remark;
	}

	public Boolean getLoaded() {
		return loaded;
	}

	public void setLoaded(Boolean loaded) {
		this.loaded = loaded;
	}

	public Boolean getBuiltinOnClasspath() {
		return builtinOnClasspath;
	}

	public void setBuiltinOnClasspath(Boolean builtinOnClasspath) {
		this.builtinOnClasspath = builtinOnClasspath;
	}

	public List<String> getJars() {
		return jars;
	}

	public void setJars(List<String> jars) {
		this.jars = jars;
	}

	@Override
	public MagicEntity simple() {
		DriverInfo info = new DriverInfo();
		super.simple(info);
		return info;
	}

	@Override
	public MagicEntity copy() {
		DriverInfo info = new DriverInfo();
		super.copyTo(info);
		info.setDbType(this.dbType);
		info.setDisplayName(this.displayName);
		info.setDriverClass(this.driverClass);
		info.setUrlTemplate(this.urlTemplate);
		info.setDefaultPort(this.defaultPort);
		info.setIdentifierQuote(this.identifierQuote);
		info.setValidationQuery(this.validationQuery);
		info.setSystemSchemas(this.systemSchemas);
		info.setMavenCoord(this.mavenCoord);
		info.setDriverVersion(this.driverVersion);
		info.setFilePath(this.filePath);
		info.setSha256(this.sha256);
		info.setSource(this.source);
		info.setDialect(this.dialect);
		info.setDisabled(this.disabled);
		info.setRemark(this.remark);
		return info;
	}
}

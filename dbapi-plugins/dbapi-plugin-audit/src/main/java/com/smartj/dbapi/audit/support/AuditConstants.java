package com.smartj.dbapi.audit.support;

/**
 * 审计相关常量。
 */
public final class AuditConstants {

	public static final String CATEGORY_API = "API";

	public static final String CATEGORY_SQL = "SQL";

	public static final String CATEGORY_WORKBENCH = "WORKBENCH";

	public static final String CATEGORY_AUTH = "AUTH";

	public static final String CATEGORY_CONFIG = "CONFIG";

	public static final String CATEGORY_DATASCOPE = "DATASCOPE";

	public static final String CATEGORY_MCP = "MCP";

	public static final String CATEGORY_PLUGIN = "PLUGIN";

	public static final String CATEGORY_DRIVER = "DRIVER";

	public static final String SOURCE_API = "API";

	public static final String SOURCE_WORKBENCH = "WORKBENCH";

	public static final String SOURCE_MCP = "MCP";

	public static final String SOURCE_JOB = "JOB";

	public static final String SOURCE_SYSTEM = "SYSTEM";

	public static final String STATUS_SUCCESS = "SUCCESS";

	public static final String STATUS_FAIL = "FAIL";

	public static final String STATUS_DENIED = "DENIED";

	/**
	 * RequestEntity attribute：覆盖请求审计的 source（例如 MCP 复用 API 执行链路）。
	 */
	public static final String ATTR_SOURCE = "MAGIC_AUDIT_SOURCE";

	/**
	 * RequestEntity attribute：覆盖请求审计的 method（例如 MCP 工具名）。
	 */
	public static final String ATTR_METHOD = "MAGIC_AUDIT_METHOD";

	/**
	 * RequestEntity attribute：覆盖请求审计的 category。
	 */
	public static final String ATTR_CATEGORY = "MAGIC_AUDIT_CATEGORY";

	/**
	 * RequestEntity attribute：覆盖请求审计的 operation。
	 */
	public static final String ATTR_OPERATION = "MAGIC_AUDIT_OPERATION";

	private AuditConstants() {
	}
}

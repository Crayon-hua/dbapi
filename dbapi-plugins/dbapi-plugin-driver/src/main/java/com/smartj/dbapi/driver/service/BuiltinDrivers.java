package com.smartj.dbapi.driver.service;

import com.smartj.dbapi.driver.model.DriverInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * 内置方言/驱动描述目录（source=0），通过 sync-catalog 幂等写入资源。
 */
public final class BuiltinDrivers {

	private BuiltinDrivers() {
	}

	public static List<DriverInfo> all() {
		List<DriverInfo> list = new ArrayList<>();
		list.add(create("mysql", "MySQL", "com.mysql.cj.jdbc.Driver", "jdbc:mysql://{host}:{port}/{database}",
				3306, "`", "SELECT 1", "information_schema,mysql,performance_schema,sys", "MYSQL",
				"com.mysql:mysql-connector-j:8.0.33"));
		list.add(create("postgresql", "PostgreSQL", "org.postgresql.Driver", "jdbc:postgresql://{host}:{port}/{database}",
				5432, "\"", "SELECT 1", "pg_catalog,information_schema", "POSTGRESQL",
				"org.postgresql:postgresql:42.7.3"));
		list.add(create("oracle", "Oracle", "oracle.jdbc.OracleDriver", "jdbc:oracle:thin:@{host}:{port}:{database}",
				1521, "\"", "SELECT 1 FROM DUAL", "SYS,SYSTEM,SYSAUX,OUTLN,DBSNMP,XDB", "ORACLE",
				"com.oracle.database.jdbc:ojdbc8:19.3.0.0"));
		list.add(create("sqlserver", "SQL Server", "com.microsoft.sqlserver.jdbc.SQLServerDriver",
				"jdbc:sqlserver://{host}:{port};databaseName={database}",
				1433, "\"", "SELECT 1", "sys,INFORMATION_SCHEMA", "SQLSERVER",
				"com.microsoft.sqlserver:mssql-jdbc:12.4.2.jre11"));
		list.add(create("dm", "达梦数据库 DM", "dm.jdbc.driver.DmDriver", "jdbc:dm://{host}:{port}/{database}",
				5236, "\"", "SELECT 1 FROM DUAL", "SYSDBA,SYSAUDITOR,CTISYS", "DM",
				"com.dameng:DmJdbcDriver18:8.1.3.140"));
		list.add(create("kingbase", "人大金仓 KingbaseES", "com.kingbase8.Driver", "jdbc:kingbase8://{host}:{port}/{database}",
				54321, "\"", "SELECT 1", "sys_catalog,information_schema,pg_catalog", "KINGBASE",
				"cn.com.kingbase:kingbase8:8.6.0"));
		list.add(create("shentong", "神通数据库", "com.oscar.Driver", "jdbc:oscar://{host}:{port}/{database}",
				2003, "\"", "SELECT 1 FROM DUAL", "SYSTEM,SYSAUDITOR", "SHENTONG", null));
		list.add(create("gbase", "南大通用 GBase", "com.gbase.jdbc.Driver", "jdbc:gbase://{host}:{port}/{database}",
				5258, "`", "SELECT 1", "gbase,information_schema,mysql", "GBASE", null));
		list.add(create("oceanbase", "OceanBase", "com.oceanbase.jdbc.Driver", "jdbc:oceanbase://{host}:{port}/{database}",
				2881, "`", "SELECT 1", "oceanbase,information_schema,mysql", "OCEANBASE",
				"com.oceanbase:oceanbase-client:2.4.10"));
		list.add(create("tidb", "TiDB", "com.mysql.cj.jdbc.Driver", "jdbc:mysql://{host}:{port}/{database}",
				4000, "`", "SELECT 1", "INFORMATION_SCHEMA,METRICS_SCHEMA,PERFORMANCE_SCHEMA,mysql", "TIDB",
				"com.mysql:mysql-connector-j:8.0.33"));
		list.add(create("opengauss", "openGauss", "org.opengauss.Driver", "jdbc:opengauss://{host}:{port}/{database}",
				5432, "\"", "SELECT 1", "pg_catalog,information_schema", "OPENGAUSS",
				"org.opengauss:opengauss-jdbc:5.0.0"));
		list.add(create("hive", "Hive", "org.apache.hive.jdbc.HiveDriver", "jdbc:hive2://{host}:{port}/{database}",
				10000, "`", "SELECT 1", "system,information_schema", "HIVE",
				"org.apache.hive:hive-jdbc:3.1.3"));
		return list;
	}

	public static String defaultMavenCoord(String dbType) {
		if (dbType == null || dbType.isBlank()) {
			return null;
		}
		for (DriverInfo info : all()) {
			if (info.getDbType() != null && info.getDbType().equalsIgnoreCase(dbType.trim())) {
				return info.getMavenCoord();
			}
		}
		return null;
	}

	private static DriverInfo create(String dbType, String displayName, String driverClass, String urlTemplate,
									 int defaultPort, String quote, String validationQuery, String systemSchemas, String dialect,
									 String mavenCoord) {
		DriverInfo info = new DriverInfo();
		info.setDbType(dbType);
		info.setName(dbType);
		info.setGroupId("driver:0");
		info.setDisplayName(displayName);
		info.setDriverClass(driverClass);
		info.setUrlTemplate(urlTemplate);
		info.setDefaultPort(defaultPort);
		info.setIdentifierQuote(quote);
		info.setValidationQuery(validationQuery);
		info.setSystemSchemas(systemSchemas);
		info.setDialect(dialect);
		info.setSource(0);
		info.setMavenCoord(mavenCoord);
		info.setRemark("内置方言目录");
		return info;
	}
}

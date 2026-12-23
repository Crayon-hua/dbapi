package com.smartj.dbapi.modules.db.dialect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 方言适配器
 *
 * @author mxd
 */
public class DialectAdapter {

	private static final Logger logger = LoggerFactory.getLogger(DialectAdapter.class);

	private final List<Dialect> dialectList = new CopyOnWriteArrayList<>();

	public DialectAdapter() {
		add(new MySQLDialect());
		add(new OracleDialect());
		add(new PostgreSQLDialect());
		add(new ClickhouseDialect());
		add(new DB2Dialect());
		add(new SQLServerDialect());
		add(new SQLServer2005Dialect());
		add(new DmDialect());
		add(new KingbaseSQLDialect());
	}

	public void add(Dialect dialect) {
		if (dialect != null && !this.dialectList.contains(dialect)) {
			this.dialectList.add(0, dialect);
		}
	}

	public void remove(Dialect dialect) {
		if (dialect != null) {
			this.dialectList.remove(dialect);
		}
	}

	public Dialect getDialectFromConnection(Connection connection) {
		for (Dialect dialect : dialectList) {
			try {
				if (dialect.match(connection)) {
					return dialect;
				}
			} catch (SQLException e) {
				logger.debug("方言{}匹配失败", dialect, e);
			}
		}
		logger.warn("dbapi在{}中无法获取dialect", connection);
		return null;
	}


}

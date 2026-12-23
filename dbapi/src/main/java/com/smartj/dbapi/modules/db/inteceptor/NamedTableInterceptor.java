package com.smartj.dbapi.modules.db.inteceptor;

import com.smartj.dbapi.modules.db.model.SqlMode;
import com.smartj.dbapi.modules.db.table.NamedTable;

/**
 * 单表模块拦截器
 *
 * @since 1.5.3
 */
public interface NamedTableInterceptor {

	/**
	 * 执行之前
	 */
	void preHandle(SqlMode sqlMode, NamedTable namedTable);
}

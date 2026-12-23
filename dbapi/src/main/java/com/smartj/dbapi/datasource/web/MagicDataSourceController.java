package com.smartj.dbapi.datasource.web;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import com.smartj.dbapi.core.web.MagicExceptionHandler;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.datasource.model.DataSourceInfo;
import com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.core.web.MagicController;
import com.smartj.dbapi.utils.JdbcUtils;

import java.sql.Connection;

public class MagicDataSourceController extends MagicController implements MagicExceptionHandler {

	public MagicDataSourceController(MagicConfiguration configuration) {
		super(configuration);
	}

	@RequestMapping("/datasource/jdbc/test")
	@ResponseBody
	public JsonBean<String> test(@RequestBody DataSourceInfo properties) {
		try {
			for (DynamicDataSourceProvider provider : configuration.getDynamicDataSourceProviders()) {
				Connection connection = provider.getConnection(properties);
				if (connection != null) {
					JdbcUtils.close(connection);
					return new JsonBean<>("ok");
				}
			}
			Connection connection = JdbcUtils.getConnection(properties.getDriverClassName(), properties.getUrl(), properties.getUsername(), properties.getPassword());
			JdbcUtils.close(connection);
		} catch (Exception e) {
			return new JsonBean<>(e.getMessage());
		}
		return new JsonBean<>("ok");
	}
}

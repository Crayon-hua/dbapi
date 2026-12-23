package com.smartj.dbapi.datasource.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.ConfigurationPropertyNameAliases;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.boot.jdbc.DatabaseDriver;
import org.springframework.context.event.EventListener;
import org.springframework.util.ClassUtils;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.datasource.model.DataSourceInfo;
import com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider;
import com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry;
import com.smartj.dbapi.core.service.MagicResourceStorage;

import javax.sql.DataSource;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DataSourceMagicDynamicRegistry extends AbstractMagicDynamicRegistry<DataSourceInfo> {

	private final MagicDynamicDataSource magicDynamicDataSource;

	private final ObjectProvider<List<DynamicDataSourceProvider>> dynamicDataSourceProvidersProvider;

	private static final Logger logger = LoggerFactory.getLogger(DataSourceMagicDynamicRegistry.class);

	private static final ClassLoader CLASSLOADER = DataSourceMagicDynamicRegistry.class.getClassLoader();

	// copy from DataSourceBuilder
	private static final String[] DATA_SOURCE_TYPE_NAMES = new String[]{
			"com.zaxxer.hikari.HikariDataSource",
			"org.apache.tomcat.jdbc.pool.DataSource",
			"org.apache.commons.dbcp2.BasicDataSource"};

	public DataSourceMagicDynamicRegistry(MagicResourceStorage<DataSourceInfo> magicResourceStorage, MagicDynamicDataSource magicDynamicDataSource) {
		this(magicResourceStorage, magicDynamicDataSource, null);
	}

	public DataSourceMagicDynamicRegistry(MagicResourceStorage<DataSourceInfo> magicResourceStorage, MagicDynamicDataSource magicDynamicDataSource, ObjectProvider<List<DynamicDataSourceProvider>> dynamicDataSourceProvidersProvider) {
		super(magicResourceStorage);
		this.magicDynamicDataSource = magicDynamicDataSource;
		this.dynamicDataSourceProvidersProvider = dynamicDataSourceProvidersProvider;
	}

	@EventListener(condition = "#event.type == 'datasource'")
	public void onFileEvent(FileEvent event) {
		try {
			processEvent(event);
		} catch (Exception e) {
			logger.error("注册数据源失败", e);
		}
	}

	@Override
	protected boolean register(MappingNode<DataSourceInfo> mappingNode) {
		DataSourceInfo info = mappingNode.getEntity();
		Map<String, Object> properties = new HashMap<>(info.getProperties() == null ? Collections.emptyMap() : info.getProperties());
		if (info.getExtraProps() != null) {
			info.getExtraProps().forEach((k, v) -> {
				if (k != null && v != null) {
					properties.put(k, v);
				}
			});
		}
		DataSource datasource = createDynamicDataSource(info);
		if (datasource == null) {
			if (Constants.ES_DRIVER.equals(info.getDriverClassName())) {
				properties.put("defaultReadOnly", true);
			}
			properties.put("url", info.getUrl());
			properties.put("username", info.getUsername());
			properties.put("password", info.getPassword());
			if (StringUtils.isBlank(info.getDriverClassName())) {
				String driverClass = DatabaseDriver.fromJdbcUrl(info.getUrl()).getDriverClassName();
				properties.put("driverClassName", driverClass);
			} else {
				properties.put("driverClassName", info.getDriverClassName());
			}
			datasource = createDataSource(getDataSourceType(info.getType()), properties);
		}
		magicDynamicDataSource.put(info.getId(), MagicDynamicDataSource.namespacedKey(info.getProjectCode(), info.getKey()), info.getName(), datasource, info.getMaxRows());
		return true;
	}

	private DataSource createDynamicDataSource(DataSourceInfo info) {
		if (dynamicDataSourceProvidersProvider == null) {
			return null;
		}
		List<DynamicDataSourceProvider> providers = dynamicDataSourceProvidersProvider.getIfAvailable(Collections::emptyList);
		for (DynamicDataSourceProvider provider : providers) {
			DataSource dataSource = provider.createDataSource(info);
			if (dataSource != null) {
				return dataSource;
			}
		}
		return null;
	}

	@Override
	protected void unregister(MappingNode<DataSourceInfo> mappingNode) {
		DataSourceInfo info = mappingNode.getEntity();
		magicDynamicDataSource.delete(MagicDynamicDataSource.namespacedKey(info.getProjectCode(), info.getKey()));
	}

	// copy from DataSourceBuilder
	private DataSource createDataSource(Class<? extends DataSource> dataSourceType, Map<String, Object> properties) {
		DataSource dataSource = BeanUtils.instantiateClass(dataSourceType);
		ConfigurationPropertySource source = new MapConfigurationPropertySource(properties);
		ConfigurationPropertyNameAliases aliases = new ConfigurationPropertyNameAliases();
		aliases.addAliases("url", "jdbc-url");
		aliases.addAliases("username", "user");
		Binder binder = new Binder(source.withAliases(aliases));
		binder.bind(ConfigurationPropertyName.EMPTY, Bindable.ofInstance(dataSource));
		return dataSource;
	}

	@SuppressWarnings("unchecked")
	private Class<? extends DataSource> getDataSourceType(String datasourceType) {
		if (StringUtils.isNotBlank(datasourceType)) {
			try {
				return (Class<? extends DataSource>) ClassUtils.forName(datasourceType, CLASSLOADER);
			} catch (Exception ignored) {

			}
		}
		for (String name : DATA_SOURCE_TYPE_NAMES) {
			try {
				return (Class<? extends DataSource>) ClassUtils.forName(name, CLASSLOADER);
			} catch (Exception ignored) {
				// ignored
			}
		}
		return null;
	}

	@Override
	public List<DataSourceInfo> defaultMappings() {
		return magicDynamicDataSource.datasourceNodes().stream().filter(it -> it.getId() == null).map(it -> {
			DataSourceInfo dataSourceInfo = new DataSourceInfo();
			dataSourceInfo.setName(StringUtils.defaultIfBlank(it.getName(), StringUtils.defaultIfBlank(it.getKey(), "默认数据源")));
			dataSourceInfo.setKey(it.getKey());
			return dataSourceInfo;
		}).collect(Collectors.toList());
	}
}

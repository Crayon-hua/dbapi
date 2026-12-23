package com.smartj.dbapi.driver.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.web.MagicControllerRegister;
import com.smartj.dbapi.datasource.service.DataSourceMagicDynamicRegistry;
import com.smartj.dbapi.driver.core.ConnectionFactory;
import com.smartj.dbapi.driver.service.DriverDataSourceProvider;
import com.smartj.dbapi.driver.service.DriverInfoMagicResourceStorage;
import com.smartj.dbapi.driver.service.DriverMagicDynamicRegistry;
import com.smartj.dbapi.driver.service.DriverService;
import com.smartj.dbapi.driver.store.DriverRegistry;
import com.smartj.dbapi.driver.store.DriverStore;
import com.smartj.dbapi.driver.web.MagicDriverController;

import java.nio.file.Path;

@Configuration
@EnableConfigurationProperties(MagicDriverConfig.class)
public class MagicDriverConfiguration implements MagicPluginConfiguration {

	private final MagicDriverConfig config;

	private final ObjectProvider<DriverService> driverServiceProvider;

	public MagicDriverConfiguration(MagicDriverConfig config, ObjectProvider<DriverService> driverServiceProvider) {
		this.config = config;
		this.driverServiceProvider = driverServiceProvider;
	}

	@Bean
	@ConditionalOnMissingBean
	public DriverInfoMagicResourceStorage driverInfoMagicResourceStorage() {
		return new DriverInfoMagicResourceStorage();
	}

	@Bean(destroyMethod = "clear")
	@ConditionalOnMissingBean
	public DriverRegistry driverRegistry() {
		return new DriverRegistry();
	}

	@Bean
	@ConditionalOnMissingBean
	public DriverStore driverStore() {
		Path root;
		if (config.getRoot() != null && !config.getRoot().isBlank()) {
			root = Path.of(config.getRoot());
		} else {
			root = Path.of(System.getProperty("user.home"), ".dbapi", "drivers");
		}
		return new DriverStore(root);
	}

	@Bean
	@ConditionalOnMissingBean
	public ConnectionFactory driverConnectionFactory(DriverRegistry driverRegistry) {
		return new ConnectionFactory(driverRegistry);
	}

	@Bean
	@ConditionalOnMissingBean
	public DriverMagicDynamicRegistry driverMagicDynamicRegistry(DriverInfoMagicResourceStorage driverInfoMagicResourceStorage,
																 DriverStore driverStore,
																 DriverRegistry driverRegistry,
																 ObjectProvider<DataSourceMagicDynamicRegistry> dataSourceRegistryProvider) {
		return new DriverMagicDynamicRegistry(driverInfoMagicResourceStorage, driverStore, driverRegistry, dataSourceRegistryProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public DriverService driverService(MagicResourceService magicResourceService,
									   DriverStore driverStore,
									   DriverRegistry driverRegistry,
									   ObjectProvider<DataSourceMagicDynamicRegistry> dataSourceRegistryProvider) {
		return new DriverService(magicResourceService, driverStore, driverRegistry, config, dataSourceRegistryProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public DriverDataSourceProvider driverDataSourceProvider(DriverRegistry driverRegistry, ConnectionFactory connectionFactory) {
		return new DriverDataSourceProvider(driverRegistry, connectionFactory);
	}

	@Override
	public Plugin plugin() {
		return new Plugin("动态驱动", "MagicDriverConsole", "magic-driver.1.0.0.iife.js");
	}

	@Override
	public MagicControllerRegister controllerRegister() {
		return (mapping, configuration) -> mapping.registerController(
				new MagicDriverController(configuration, driverServiceProvider.getObject()));
	}
}

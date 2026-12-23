package com.smartj.dbapi.market.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.plugin.MagicExtensionRegistry;
import com.smartj.dbapi.core.web.MagicControllerRegister;
import com.smartj.dbapi.market.core.PluginManager;
import com.smartj.dbapi.market.core.PluginRepositoryClient;
import com.smartj.dbapi.market.web.MagicPluginMarketController;

import java.util.List;

@Configuration
@EnableConfigurationProperties(MagicPluginMarketConfig.class)
@AutoConfigureBefore(name = {
		"com.smartj.dbapi.spring.boot.starter.MagicModuleConfiguration",
		"com.smartj.dbapi.spring.boot.starter.MagicAPIAutoConfiguration"
})
public class MagicPluginMarketConfiguration implements MagicPluginConfiguration {

	private final MagicPluginMarketConfig config;

	private final ObjectProvider<PluginManager> pluginManagerProvider;

	private final ObjectProvider<PluginRepositoryClient> repositoryClientProvider;

	public MagicPluginMarketConfiguration(MagicPluginMarketConfig config,
										  ObjectProvider<PluginManager> pluginManagerProvider,
										  ObjectProvider<PluginRepositoryClient> repositoryClientProvider) {
		this.config = config;
		this.pluginManagerProvider = pluginManagerProvider;
		this.repositoryClientProvider = repositoryClientProvider;
	}

	@Bean
	@ConditionalOnMissingBean
	public PluginRepositoryClient pluginRepositoryClient() {
		return new PluginRepositoryClient(config);
	}

	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnProperty(prefix = "dbapi.plugin", name = "enable", havingValue = "true", matchIfMissing = true)
	public PluginManager pluginManager(MagicExtensionRegistry extensionRegistry,
									   ObjectProvider<MagicConfiguration> configurationProvider,
									   ObjectProvider<List<MagicPluginConfiguration>> legacyPluginsProvider,
									   MagicAPIProperties properties,
									   ApplicationContext applicationContext) {
		return new PluginManager(config, extensionRegistry, configurationProvider, legacyPluginsProvider, properties, applicationContext);
	}

	@Override
	public Plugin plugin() {
		return new Plugin("插件市场");
	}

	@Override
	public MagicControllerRegister controllerRegister() {
		return (mapping, configuration) -> {
			PluginManager pluginManager = pluginManagerProvider.getIfAvailable();
			if (pluginManager == null) {
				return;
			}
			PluginRepositoryClient repositoryClient = repositoryClientProvider.getObject();
			mapping.registerController(new MagicPluginMarketController(configuration, pluginManager, repositoryClient));
		};
	}
}

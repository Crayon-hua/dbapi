package com.smartj.dbapi.mcp.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.mcp.config.MagicMcpConfig;
import com.smartj.dbapi.mcp.service.McpInvoker;
import com.smartj.dbapi.mcp.service.McpToolRegistry;
import com.smartj.dbapi.mcp.web.McpEndpointRegistrar;
import com.smartj.dbapi.mcp.web.McpJsonRpcHandler;

@Configuration
@EnableConfigurationProperties(MagicMcpConfig.class)
@AutoConfigureBefore(name = {
		"com.smartj.dbapi.spring.boot.starter.MagicModuleConfiguration",
		"com.smartj.dbapi.spring.boot.starter.MagicAPIAutoConfiguration"
})
public class MagicMcpConfiguration implements MagicPluginConfiguration {

	private final MagicMcpConfig config;

	public MagicMcpConfiguration(MagicMcpConfig config) {
		this.config = config;
	}

	@Bean
	@ConditionalOnMissingBean
	public McpToolRegistry mcpToolRegistry(ObjectProvider<MagicResourceService> resourceServiceProvider) {
		return new McpToolRegistry(config, resourceServiceProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public McpInvoker mcpInvoker(ObjectProvider<MagicConfiguration> configurationProvider,
								 ObjectProvider<RequestMagicDynamicRegistry> requestRegistryProvider) {
		return new McpInvoker(configurationProvider, requestRegistryProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public McpJsonRpcHandler mcpJsonRpcHandler(McpToolRegistry registry, McpInvoker invoker,
											   ObjectProvider<MagicConfiguration> configurationProvider,
											   ObjectProvider<MagicAPIProperties> propertiesProvider) {
		return new McpJsonRpcHandler(config, registry, invoker, configurationProvider, propertiesProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnProperty(prefix = "dbapi.mcp", name = "enable", havingValue = "true")
	public McpEndpointRegistrar mcpEndpointRegistrar(McpJsonRpcHandler handler,
													 ObjectProvider<RequestMappingHandlerMapping> mappingProvider,
													 ObjectProvider<ProjectProvider> projectProviderProvider) {
		return new McpEndpointRegistrar(config, handler, mappingProvider, projectProviderProvider);
	}

	@Override
	public Plugin plugin() {
		return new Plugin("MCP 服务");
	}
}

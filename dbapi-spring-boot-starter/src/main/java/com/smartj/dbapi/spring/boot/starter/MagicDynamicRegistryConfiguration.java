package com.smartj.dbapi.spring.boot.starter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.interceptor.DefaultResultProvider;
import com.smartj.dbapi.core.interceptor.ResultProvider;
import com.smartj.dbapi.core.service.impl.ApiInfoMagicResourceStorage;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.datasource.service.DataSourceInfoMagicResourceStorage;
import com.smartj.dbapi.datasource.service.DataSourceMagicDynamicRegistry;
import com.smartj.dbapi.function.service.FunctionInfoMagicResourceStorage;
import com.smartj.dbapi.function.service.FunctionMagicDynamicRegistry;
import com.smartj.dbapi.utils.Mapping;

@Configuration
@AutoConfigureAfter(MagicModuleConfiguration.class)
public class MagicDynamicRegistryConfiguration {


	private final MagicAPIProperties properties;

	@Autowired
	@Lazy
	private RequestMappingHandlerMapping requestMappingHandlerMapping;


	public MagicDynamicRegistryConfiguration(MagicAPIProperties properties) {
		this.properties = properties;
	}

	@Bean
	@ConditionalOnMissingBean
	public ApiInfoMagicResourceStorage apiInfoMagicResourceStorage(org.springframework.beans.factory.ObjectProvider<com.smartj.dbapi.core.context.ProjectProvider> projectProviderProvider) {
		return new ApiInfoMagicResourceStorage(properties.getPrefix(), projectProviderProvider.getIfAvailable());
	}

	@Bean
	@ConditionalOnMissingBean
	public RequestMagicDynamicRegistry magicRequestMagicDynamicRegistry(ApiInfoMagicResourceStorage apiInfoMagicResourceStorage,
																	   org.springframework.beans.factory.ObjectProvider<com.smartj.dbapi.core.context.ProjectProvider> projectProviderProvider) throws NoSuchMethodException {
		return new RequestMagicDynamicRegistry(apiInfoMagicResourceStorage, Mapping.create(requestMappingHandlerMapping, properties.getWeb()), properties.isAllowOverride(), properties.getPrefix(), projectProviderProvider.getIfAvailable());
	}

	@Bean
	@ConditionalOnMissingBean
	public FunctionInfoMagicResourceStorage functionInfoMagicResourceStorage() {
		return new FunctionInfoMagicResourceStorage();
	}

	@Bean
	@ConditionalOnMissingBean
	public FunctionMagicDynamicRegistry functionMagicDynamicRegistry(FunctionInfoMagicResourceStorage functionInfoMagicResourceStorage) {
		return new FunctionMagicDynamicRegistry(functionInfoMagicResourceStorage);
	}

	@Bean
	@ConditionalOnMissingBean
	public DataSourceInfoMagicResourceStorage dataSourceInfoMagicResourceStorage() {
		return new DataSourceInfoMagicResourceStorage();
	}

	@Bean
	@ConditionalOnMissingBean
	public DataSourceMagicDynamicRegistry dataSourceMagicDynamicRegistry(DataSourceInfoMagicResourceStorage dataSourceInfoMagicResourceStorage,
																		 MagicDynamicDataSource magicDynamicDataSource,
																		 org.springframework.beans.factory.ObjectProvider<java.util.List<com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider>> dynamicDataSourceProvidersProvider) {
		return new DataSourceMagicDynamicRegistry(dataSourceInfoMagicResourceStorage, magicDynamicDataSource, dynamicDataSourceProvidersProvider);
	}

}

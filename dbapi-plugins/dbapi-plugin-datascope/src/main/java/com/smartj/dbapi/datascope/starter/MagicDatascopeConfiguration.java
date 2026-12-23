package com.smartj.dbapi.datascope.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.web.MagicControllerRegister;
import com.smartj.dbapi.datascope.collector.DataScopeSqlInterceptor;
import com.smartj.dbapi.datascope.config.MagicDatascopeConfig;
import com.smartj.dbapi.datascope.service.DataPermissionMagicResourceStorage;
import com.smartj.dbapi.datascope.service.DataScopeSqlRewriter;
import com.smartj.dbapi.datascope.service.MaskingService;
import com.smartj.dbapi.datascope.service.MetadataRefreshTask;
import com.smartj.dbapi.datascope.service.MetadataService;
import com.smartj.dbapi.datascope.service.PolicyEngine;
import com.smartj.dbapi.datascope.service.PolicyVariableResolver;
import com.smartj.dbapi.datascope.web.MagicDatascopeController;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.ext.mask.MaskFunction;

import java.util.Collections;
import java.util.List;

@Configuration
@EnableConfigurationProperties(MagicDatascopeConfig.class)
@AutoConfigureBefore(name = {
		"com.smartj.dbapi.spring.boot.starter.MagicModuleConfiguration",
		"com.smartj.dbapi.spring.boot.starter.MagicAPIAutoConfiguration"
})
public class MagicDatascopeConfiguration implements MagicPluginConfiguration {

	private final MagicDatascopeConfig config;

	private final ObjectProvider<MetadataService> metadataServiceProvider;

	private final ObjectProvider<PolicyEngine> policyEngineProvider;

	private final ObjectProvider<DataScopeSqlRewriter> rewriterProvider;

	private final ObjectProvider<PolicyVariableResolver> variableResolverProvider;

	public MagicDatascopeConfiguration(MagicDatascopeConfig config,
									   ObjectProvider<MetadataService> metadataServiceProvider,
									   ObjectProvider<PolicyEngine> policyEngineProvider,
									   ObjectProvider<DataScopeSqlRewriter> rewriterProvider,
									   ObjectProvider<PolicyVariableResolver> variableResolverProvider) {
		this.config = config;
		this.metadataServiceProvider = metadataServiceProvider;
		this.policyEngineProvider = policyEngineProvider;
		this.rewriterProvider = rewriterProvider;
		this.variableResolverProvider = variableResolverProvider;
	}

	@Bean
	@ConditionalOnMissingBean
	public DataPermissionMagicResourceStorage dataPermissionMagicResourceStorage() {
		return new DataPermissionMagicResourceStorage();
	}

	@Bean
	@ConditionalOnMissingBean
	public PolicyVariableResolver policyVariableResolver() {
		return new PolicyVariableResolver();
	}

	@Bean
	@ConditionalOnMissingBean
	public MaskingService maskingService(ObjectProvider<List<MaskFunction>> customFunctionsProvider) {
		List<MaskFunction> customFunctions = customFunctionsProvider.getIfAvailable(Collections::emptyList);
		return new MaskingService(customFunctions);
	}

	@Bean
	@ConditionalOnMissingBean
	public PolicyEngine policyEngine(ObjectProvider<MagicResourceService> magicResourceServiceProvider) {
		return new PolicyEngine(config, magicResourceServiceProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public DataScopeSqlRewriter dataScopeSqlRewriter(PolicyEngine policyEngine, PolicyVariableResolver variableResolver) {
		return new DataScopeSqlRewriter(policyEngine, variableResolver);
	}

	@Bean
	@ConditionalOnMissingBean
	public DataScopeSqlInterceptor dataScopeSqlInterceptor(MagicDatascopeConfig config, PolicyEngine policyEngine,
														   DataScopeSqlRewriter rewriter, MaskingService maskingService,
														   ObjectProvider<AuditRecorder> recorderProvider) {
		return new DataScopeSqlInterceptor(config, policyEngine, rewriter, maskingService, recorderProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public MetadataService metadataService(ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider,
										   ObjectProvider<MagicResourceService> magicResourceServiceProvider) {
		return new MetadataService(dynamicDataSourceProvider, magicResourceServiceProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public MetadataRefreshTask metadataRefreshTask(MetadataService metadataService) {
		return new MetadataRefreshTask(metadataService, config);
	}

	@Override
	public Plugin plugin() {
		return new Plugin("数据权限与元数据");
	}

	@Override
	public MagicControllerRegister controllerRegister() {
		return (mapping, configuration) -> mapping.registerController(
				new MagicDatascopeController(configuration,
						metadataServiceProvider.getObject(),
						policyEngineProvider.getObject(),
						rewriterProvider.getObject(),
						variableResolverProvider.getObject(),
						config));
	}
}

package com.smartj.dbapi.project.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.core.interceptor.ResultProvider;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.core.web.MagicControllerRegister;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.project.service.ProjectInfoRepository;
import com.smartj.dbapi.project.service.ProjectMagicDynamicRegistry;
import com.smartj.dbapi.project.service.ProjectResultProvider;
import com.smartj.dbapi.project.service.ProjectService;
import com.smartj.dbapi.project.web.MagicProjectController;

import javax.sql.DataSource;

@Configuration
@EnableConfigurationProperties(MagicProjectConfig.class)
@AutoConfigureBefore(name = {
		"com.smartj.dbapi.spring.boot.starter.MagicModuleConfiguration",
		"com.smartj.dbapi.spring.boot.starter.MagicAPIAutoConfiguration"
})
public class MagicProjectConfiguration implements MagicPluginConfiguration {

	private final MagicProjectConfig config;

	private final ObjectProvider<ProjectService> projectServiceProvider;

	public MagicProjectConfiguration(MagicProjectConfig config, ObjectProvider<ProjectService> projectServiceProvider) {
		this.config = config;
		this.projectServiceProvider = projectServiceProvider;
	}

	@Bean
	@ConditionalOnMissingBean
	public ProjectInfoRepository projectInfoRepository(ObjectProvider<DataSource> dataSourceProvider,
													   ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider,
													   ObjectProvider<MagicAPIProperties> propertiesProvider) {
		return new ProjectInfoRepository(dataSourceProvider, dynamicDataSourceProvider, propertiesProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public ProjectMagicDynamicRegistry projectMagicDynamicRegistry(ProjectService projectService,
																   ObjectProvider<RequestMagicDynamicRegistry> requestRegistryProvider) {
		return new ProjectMagicDynamicRegistry(projectService, requestRegistryProvider);
	}

	@Bean
	@Primary
	@ConditionalOnMissingBean(ResultProvider.class)
	public ProjectResultProvider projectResultProvider(ObjectProvider<ProjectProvider> projectProviderProvider,
													   ObjectProvider<MagicAPIProperties> propertiesProvider) {
		return new ProjectResultProvider(projectProviderProvider, propertiesProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public ProjectService projectService(ProjectInfoRepository projectInfoRepository,
										 ObjectProvider<MagicResourceService> magicResourceServiceProvider,
										 ApplicationEventPublisher publisher) {
		return new ProjectService(projectInfoRepository, magicResourceServiceProvider, publisher, config.getBasePathPrefix());
	}

	@Override
	public Plugin plugin() {
		return new Plugin("项目管理", "MagicProjectConsole", "magic-project.1.0.0.iife.js");
	}

	@Override
	public MagicControllerRegister controllerRegister() {
		return (mapping, configuration) -> mapping.registerController(
				new MagicProjectController(configuration, projectServiceProvider.getObject()));
	}
}

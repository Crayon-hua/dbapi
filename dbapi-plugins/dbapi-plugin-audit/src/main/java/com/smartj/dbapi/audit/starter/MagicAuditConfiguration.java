package com.smartj.dbapi.audit.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.smartj.dbapi.audit.collector.AuditRequestInterceptor;
import com.smartj.dbapi.audit.collector.AuditSqlInterceptor;
import com.smartj.dbapi.audit.collector.AuditWorkbenchInterceptor;
import com.smartj.dbapi.audit.config.MagicAuditConfig;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.audit.service.AuditDataSourceResolver;
import com.smartj.dbapi.audit.service.AuditQueryService;
import com.smartj.dbapi.audit.sink.JdbcAuditSink;
import com.smartj.dbapi.ext.audit.AuditSink;
import com.smartj.dbapi.audit.web.MagicAuditController;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.web.MagicControllerRegister;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;

import javax.sql.DataSource;
import java.util.List;

@Configuration
@EnableConfigurationProperties(MagicAuditConfig.class)
@AutoConfigureBefore(name = {
		"com.smartj.dbapi.spring.boot.starter.MagicModuleConfiguration",
		"com.smartj.dbapi.spring.boot.starter.MagicAPIAutoConfiguration"
})
public class MagicAuditConfiguration implements MagicPluginConfiguration {

	private final ObjectProvider<AuditQueryService> queryServiceProvider;

	private final ObjectProvider<AuditRecorder> recorderProvider;

	private final ObjectProvider<AuditWorkbenchInterceptor> workbenchInterceptorProvider;

	public MagicAuditConfiguration(ObjectProvider<AuditQueryService> queryServiceProvider,
								   ObjectProvider<AuditRecorder> recorderProvider,
								   ObjectProvider<AuditWorkbenchInterceptor> workbenchInterceptorProvider) {
		this.queryServiceProvider = queryServiceProvider;
		this.recorderProvider = recorderProvider;
		this.workbenchInterceptorProvider = workbenchInterceptorProvider;
	}

	@Bean
	@ConditionalOnMissingBean
	public AuditDataSourceResolver auditDataSourceResolver(MagicAuditConfig config,
														   ObjectProvider<DataSource> dataSourceProvider,
														   ObjectProvider<MagicDynamicDataSource> dynamicDataSourceProvider) {
		return new AuditDataSourceResolver(config, dataSourceProvider, dynamicDataSourceProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public JdbcAuditSink jdbcAuditSink(MagicAuditConfig config, AuditDataSourceResolver resolver) {
		return new JdbcAuditSink(config, resolver);
	}

	@Bean
	@ConditionalOnMissingBean
	public AuditRecorder auditRecorder(MagicAuditConfig config, ObjectProvider<List<AuditSink>> sinksProvider) {
		return new AuditRecorder(config, sinksProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public AuditQueryService auditQueryService(AuditDataSourceResolver resolver) {
		return new AuditQueryService(resolver);
	}

	@Bean
	@ConditionalOnMissingBean
	public AuditRequestInterceptor auditRequestInterceptor(AuditRecorder recorder) {
		return new AuditRequestInterceptor(recorder);
	}

	@Bean
	@ConditionalOnMissingBean
	public AuditSqlInterceptor auditSqlInterceptor(AuditRecorder recorder, MagicAuditConfig config) {
		return new AuditSqlInterceptor(recorder, config);
	}

	@Bean
	@ConditionalOnMissingBean
	public AuditWorkbenchInterceptor auditWorkbenchInterceptor(AuditRecorder recorder, MagicAuditConfig config,
															   MagicAPIProperties properties) {
		return new AuditWorkbenchInterceptor(recorder, config, properties);
	}

	@Bean
	public WebMvcConfigurer auditWebMvcConfigurer() {
		return new WebMvcConfigurer() {
			@Override
			public void addInterceptors(InterceptorRegistry registry) {
				registry.addInterceptor(workbenchInterceptorProvider.getObject()).addPathPatterns("/**");
			}
		};
	}

	@Override
	public Plugin plugin() {
		return new Plugin("审计日志");
	}

	@Override
	public MagicControllerRegister controllerRegister() {
		return (mapping, configuration) -> mapping.registerController(
				new MagicAuditController(configuration, queryServiceProvider.getObject(), recorderProvider.getObject()));
	}
}

package com.smartj.dbapi.spring.boot.starter;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import com.smartj.dbapi.backup.service.MagicBackupService;
import com.smartj.dbapi.backup.service.MagicDatabaseBackupService;
import com.smartj.dbapi.backup.web.MagicBackupController;
import com.smartj.dbapi.core.annotation.MagicModule;
import com.smartj.dbapi.core.config.*;
import com.smartj.dbapi.core.exception.MagicAPIException;
import com.smartj.dbapi.core.handler.MagicCoordinationHandler;
import com.smartj.dbapi.core.handler.MagicDebugHandler;
import com.smartj.dbapi.core.handler.MagicWebSocketDispatcher;
import com.smartj.dbapi.core.handler.MagicWorkbenchHandler;
import com.smartj.dbapi.core.interceptor.AuthorizationInterceptor;
import com.smartj.dbapi.core.interceptor.DefaultAuthorizationInterceptor;
import com.smartj.dbapi.core.interceptor.RequestInterceptor;
import com.smartj.dbapi.core.interceptor.ResultProvider;
import com.smartj.dbapi.core.logging.LoggerManager;
import com.smartj.dbapi.core.model.DataType;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.resource.DatabaseResource;
import com.smartj.dbapi.core.resource.ResourceAdapter;
import com.smartj.dbapi.core.service.*;
import com.smartj.dbapi.core.service.impl.DefaultMagicAPIService;
import com.smartj.dbapi.core.service.impl.DefaultMagicResourceService;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.core.servlet.MagicRequestContextHolder;
import com.smartj.dbapi.core.web.MagicResourceController;
import com.smartj.dbapi.core.web.MagicWorkbenchController;
import com.smartj.dbapi.core.web.RequestHandler;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.datasource.service.DataSourceEncryptProvider;
import com.smartj.dbapi.datasource.web.MagicDataSourceController;
import com.smartj.dbapi.function.service.FunctionMagicDynamicRegistry;
import com.smartj.dbapi.jsr223.LanguageProvider;
import com.smartj.dbapi.modules.DynamicModule;
import com.smartj.dbapi.modules.db.SQLModule;
import com.smartj.dbapi.utils.Mapping;
import com.smartj.dbapi.utils.WebUtils;
import org.ssssssss.script.MagicResourceLoader;
import org.ssssssss.script.MagicScript;
import org.ssssssss.script.MagicScriptEngine;
import org.ssssssss.script.exception.MagicScriptRuntimeException;
import org.ssssssss.script.functions.DynamicModuleImport;
import org.ssssssss.script.functions.ExtensionMethod;
import org.ssssssss.script.parsing.ast.statement.AsyncCall;
import org.ssssssss.script.reflection.JavaReflection;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * dbapi自动配置类
 *
 * @author mxd
 */
@Configuration
@ConditionalOnClass({RequestMappingHandlerMapping.class})
@EnableConfigurationProperties(MagicAPIProperties.class)
@Import({MagicServletConfiguration.class, MagicJsonAutoConfiguration.class, ApplicationUriPrinter.class, MagicModuleConfiguration.class, MagicDynamicRegistryConfiguration.class})
@EnableWebSocket
@AutoConfigureAfter(MagicPluginConfiguration.class)
public class MagicAPIAutoConfiguration implements WebMvcConfigurer, WebSocketConfigurer {

	private static final Logger logger = LoggerFactory.getLogger(MagicAPIAutoConfiguration.class);

	/**
	 * 请求拦截器
	 */
	private final ObjectProvider<List<RequestInterceptor>> requestInterceptorsProvider;


	/**
	 * 自定义的类型扩展
	 */
	private final ObjectProvider<List<ExtensionMethod>> extensionMethodsProvider;

	/**
	 * 内置的消息转换
	 */
	private final ObjectProvider<List<HttpMessageConverter<?>>> httpMessageConvertersProvider;


	private final ObjectProvider<AuthorizationInterceptor> authorizationInterceptorProvider;

	/**
	 * 自定义的函数
	 */
	private final ObjectProvider<List<MagicFunction>> magicFunctionsProvider;

	private final ObjectProvider<List<MagicPluginConfiguration>> magicPluginsProvider;

	private final ObjectProvider<MagicNotifyService> magicNotifyServiceProvider;

	private final ObjectProvider<List<MagicDynamicRegistry<? extends MagicEntity>>> magicDynamicRegistriesProvider;

	private final ObjectProvider<List<MagicResourceStorage<? extends MagicEntity>>> magicResourceStoragesProvider;

	private final ObjectProvider<DataSourceEncryptProvider> dataSourceEncryptProvider;

	private final ObjectProvider<List<com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider>> dynamicDataSourceProvidersProvider;

	private final ObjectProvider<com.smartj.dbapi.core.context.ProjectProvider> projectProviderProvider;

	private final ObjectProvider<List<com.smartj.dbapi.ext.context.PrincipalResolver>> principalResolversProvider;

	private final MagicAPIProperties properties;

	private final ApplicationContext applicationContext;

	private boolean registerMapping = false;

	private boolean registerWebsocket = false;

	@Autowired
	@Lazy
	private RequestMappingHandlerMapping requestMappingHandlerMapping;

	@Autowired
	@Lazy
	private RequestMappingHandlerAdapter requestMappingHandlerAdapter;

	public MagicAPIAutoConfiguration(MagicAPIProperties properties,
									 ObjectProvider<List<RequestInterceptor>> requestInterceptorsProvider,
									 ObjectProvider<List<ExtensionMethod>> extensionMethodsProvider,
									 ObjectProvider<List<HttpMessageConverter<?>>> httpMessageConvertersProvider,
									 ObjectProvider<List<MagicFunction>> magicFunctionsProvider,
									 ObjectProvider<List<MagicPluginConfiguration>> magicPluginsProvider,
									 ObjectProvider<MagicNotifyService> magicNotifyServiceProvider,
									 ObjectProvider<AuthorizationInterceptor> authorizationInterceptorProvider,
									 ObjectProvider<DataSourceEncryptProvider> dataSourceEncryptProvider,
									 ObjectProvider<List<MagicDynamicRegistry<? extends MagicEntity>>> magicDynamicRegistriesProvider,
									 ObjectProvider<List<MagicResourceStorage<? extends MagicEntity>>> magicResourceStoragesProvider,
									 ObjectProvider<List<com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider>> dynamicDataSourceProvidersProvider,
									 ObjectProvider<com.smartj.dbapi.core.context.ProjectProvider> projectProviderProvider,
									 ObjectProvider<List<com.smartj.dbapi.ext.context.PrincipalResolver>> principalResolversProvider,
									 ApplicationContext applicationContext
	) {
		this.properties = properties;
		this.requestInterceptorsProvider = requestInterceptorsProvider;
		this.extensionMethodsProvider = extensionMethodsProvider;
		this.httpMessageConvertersProvider = httpMessageConvertersProvider;
		this.magicFunctionsProvider = magicFunctionsProvider;
		this.magicPluginsProvider = magicPluginsProvider;
		this.magicNotifyServiceProvider = magicNotifyServiceProvider;
		this.authorizationInterceptorProvider = authorizationInterceptorProvider;
		this.dataSourceEncryptProvider = dataSourceEncryptProvider;
		this.magicDynamicRegistriesProvider = magicDynamicRegistriesProvider;
		this.magicResourceStoragesProvider = magicResourceStoragesProvider;
		this.dynamicDataSourceProvidersProvider = dynamicDataSourceProvidersProvider;
		this.projectProviderProvider = projectProviderProvider;
		this.principalResolversProvider = principalResolversProvider;
		this.applicationContext = applicationContext;
	}

	@Bean
	@ConditionalOnMissingBean(com.smartj.dbapi.core.resource.Resource.class)
	@ConditionalOnProperty(prefix = "dbapi", name = "resource.type", havingValue = "database")
	public com.smartj.dbapi.core.resource.Resource magicDatabaseResource(MagicDynamicDataSource magicDynamicDataSource) {
		Resource resourceConfig = properties.getResource();
		if (magicDynamicDataSource.isEmpty()) {
			throw new MagicAPIException("当前未配置数据源，如已配置，请引入 spring-boot-starter-jdbc 后在试!");
		}
		MagicDynamicDataSource.DataSourceNode dataSourceNode = magicDynamicDataSource.getDataSource(resourceConfig.getDatasource());
		return new DatabaseResource(new JdbcTemplate(dataSourceNode.getDataSource()), resourceConfig.getTableName(), resourceConfig.getPrefix(), resourceConfig.isReadonly());
	}

	@Bean
	@ConditionalOnMissingBean(com.smartj.dbapi.core.resource.Resource.class)
	@ConditionalOnProperty(prefix = "dbapi", name = "resource.type", havingValue = "file", matchIfMissing = true)
	public com.smartj.dbapi.core.resource.Resource magicResource() throws IOException {
		Resource resourceConfig = properties.getResource();
		return ResourceAdapter.getResource(resourceConfig.getLocation(), resourceConfig.isReadonly());
	}

	@Bean
	@ConditionalOnMissingBean(MagicBackupService.class)
	@ConditionalOnProperty(prefix = "dbapi", name = "backup.enable", havingValue = "true")
	public MagicBackupService magicDatabaseBackupService(MagicDynamicDataSource magicDynamicDataSource) {
		Backup backupConfig = properties.getBackup();
		MagicDynamicDataSource.DataSourceNode dataSourceNode = magicDynamicDataSource.getDataSource(backupConfig.getDatasource());
		return new MagicDatabaseBackupService(new JdbcTemplate(dataSourceNode.getDataSource()), backupConfig.getTableName());
	}

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		String web = properties.getWeb();
		if (web != null && !registerMapping) {
			registerMapping = true;
			// 当开启了UI界面时，收集日志
			LoggerManager.createMagicAppender();
			// 配置静态资源路径
			registry.addResourceHandler(web + "/**").addResourceLocations("classpath:/dbapi-editor/");
		}
	}

	@Bean
	@ConditionalOnMissingBean
	public MagicResourceService magicResourceService(com.smartj.dbapi.core.resource.Resource workspace) {
		return new DefaultMagicResourceService(workspace, magicResourceStoragesProvider.getObject(), applicationContext);
	}

	@Bean
	@ConditionalOnMissingBean
	public com.smartj.dbapi.core.plugin.MagicExtensionRegistry magicExtensionRegistry(MagicResourceService magicResourceService,
																						   ObjectProvider<MagicConfiguration> magicConfigurationProvider,
																						   ObjectProvider<SQLModule> sqlModuleProvider) {
		return new com.smartj.dbapi.core.plugin.MagicExtensionRegistry(applicationContext, magicConfigurationProvider, magicResourceService, sqlModuleProvider, properties);
	}


	@Bean
	@ConditionalOnMissingBean(MagicNotifyService.class)
	public MagicNotifyService magicNotifyService() {
		logger.info("未配置集群通知服务，本实例不会推送通知，集群环境下可能会有问题，如需开启，请引用dbapi-plugin-cluster插件");
		return magicNotify -> {
		};
	}

	/**
	 * 注入API调用Service
	 */
	@Bean
	@ConditionalOnMissingBean
	public MagicAPIService magicAPIService(ResultProvider resultProvider, MagicResourceService magicResourceService, MagicRequestContextHolder magicRequestContextHolder, RequestMagicDynamicRegistry requestMagicDynamicRegistry, FunctionMagicDynamicRegistry functionMagicDynamicRegistry) {
		WebUtils.magicRequestContextHolder = magicRequestContextHolder;
		return new DefaultMagicAPIService(resultProvider, properties.getInstanceId(), magicResourceService, requestMagicDynamicRegistry, functionMagicDynamicRegistry, properties.isThrowException(), properties.getPrefix() ,magicRequestContextHolder, applicationContext);
	}

	/**
	 * 注册模块、类型扩展
	 */
	private void setupMagicModules(List<ExtensionMethod> extensionMethods, List<LanguageProvider> languageProviders) {
		// 设置脚本import时 class加载策略
		MagicResourceLoader.setClassLoader((className) -> {
			try {
				return applicationContext.getBean(className);
			} catch (Exception e) {
				Class<?> clazz = null;
				try {
					clazz = Class.forName(className);
					return applicationContext.getBean(clazz);
				} catch (Exception ex) {
					if (clazz == null) {
						throw new MagicScriptRuntimeException(new ClassNotFoundException(className));
					}
					return clazz;
				}
			}
		});
		MagicResourceLoader.addScriptLanguageLoader(language -> languageProviders.stream()
				.filter(it -> it.support(language))
				.findFirst().<BiFunction<Map<String, Object>, String, Object>>map(languageProvider -> (context, script) -> {
					try {
						return languageProvider.execute(language, script, context);
					} catch (Exception e) {
						throw new MagicAPIException(e.getMessage(), e);
					}
				}).orElse(null)
		);
		logger.info("注册模块:{} -> {}", "log", Logger.class);
		MagicResourceLoader.addModule("log", new DynamicModuleImport(Logger.class, context -> LoggerFactory.getLogger(Objects.toString(context.getScriptName(), "Unknown"))));
		List<String> importModules = properties.getAutoImportModuleList();
		applicationContext.getBeansWithAnnotation(MagicModule.class).values().forEach(module -> {
			String moduleName = AnnotationUtils.findAnnotation(module.getClass(), MagicModule.class).value();
			logger.info("注册模块:{} -> {}", moduleName, module.getClass());
			if(module instanceof DynamicModule){
				MagicResourceLoader.addModule(moduleName, new DynamicModuleImport(module.getClass(), ((DynamicModule<?>) module)::getDynamicModule));
			} else {
				MagicResourceLoader.addModule(moduleName, module);
			}
		});
		MagicResourceLoader.getModuleNames().stream().filter(importModules::contains).forEach(moduleName -> {
			logger.info("自动导入模块：{}", moduleName);
			MagicScriptEngine.addDefaultImport(moduleName, MagicResourceLoader.loadModule(moduleName));
		});
		properties.getAutoImportPackageList().forEach(importPackage -> {
			logger.info("自动导包：{}", importPackage);
			MagicResourceLoader.addPackage(importPackage);
		});
		extensionMethods.forEach(extension -> extension.supports().forEach(support -> {
			logger.info("注册扩展:{} -> {}", support, extension.getClass());
			JavaReflection.registerMethodExtension(support, extension);
		}));
	}

	@Bean
	public MagicConfiguration magicConfiguration(List<LanguageProvider> languageProviders,
												 com.smartj.dbapi.core.resource.Resource magicResource,
												 ResultProvider resultProvider,
												 MagicResourceService magicResourceService,
												 MagicAPIService magicAPIService,
												 MagicNotifyService magicNotifyService,
												 RequestMagicDynamicRegistry requestMagicDynamicRegistry,
												 @Autowired(required = false) MagicBackupService magicBackupService) throws NoSuchMethodException {
		logger.info("dbapi工作目录:{}", magicResource);
		AsyncCall.setThreadPoolExecutorSize(properties.getThreadPoolExecutorSize());
		DataType.DATE_PATTERNS = properties.getDatePattern();
		MagicScript.setCompileCache(properties.getCompileCacheSize());
		// 设置响应结果的code值
		ResponseCode responseCodeConfig = properties.getResponseCode();
		Constants.RESPONSE_CODE_SUCCESS = responseCodeConfig.getSuccess();
		Constants.RESPONSE_CODE_INVALID = responseCodeConfig.getInvalid();
		Constants.RESPONSE_CODE_EXCEPTION = responseCodeConfig.getException();
		// 设置模块和扩展方法
		setupMagicModules(extensionMethodsProvider.getIfAvailable(Collections::emptyList), languageProviders);
		MagicConfiguration configuration = new MagicConfiguration();
		configuration.setMagicAPIService(magicAPIService);
		configuration.setMagicNotifyService(magicNotifyService);
		configuration.setInstanceId(properties.getInstanceId());
		configuration.setMagicResourceService(magicResourceService);
		configuration.setMagicDynamicRegistries(magicDynamicRegistriesProvider.getObject());
		configuration.setDynamicDataSourceProviders(dynamicDataSourceProvidersProvider.getIfAvailable(Collections::emptyList));
		configuration.setProjectProvider(projectProviderProvider.getIfAvailable());
		configuration.setPrincipalResolvers(principalResolversProvider.getIfAvailable(Collections::emptyList));
		configuration.setMagicBackupService(magicBackupService);
		configuration.setDebugTimeout(properties.getDebug().getTimeout());
		configuration.setHttpMessageConverters(resolveHttpMessageConverters());
		configuration.setResultProvider(resultProvider);
		configuration.setThrowException(properties.isThrowException());
		configuration.setEditorConfig(properties.getEditorConfig());
		configuration.setWorkspace(magicResource);
		configuration.setAuthorizationInterceptor(authorizationInterceptorProvider.getObject());
		// 注册函数
		this.magicFunctionsProvider.getIfAvailable(Collections::emptyList).forEach(JavaReflection::registerFunction);
		requestMagicDynamicRegistry.setHandler(new RequestHandler(configuration, requestMagicDynamicRegistry));
		List<MagicPluginConfiguration> pluginConfigurations = magicPluginsProvider.getIfAvailable(Collections::emptyList);
		List<Plugin> plugins = pluginConfigurations.stream().map(MagicPluginConfiguration::plugin).collect(Collectors.toList());
		// 构建UI请求处理器
		String base = properties.getWeb();
		Mapping mapping = Mapping.create(requestMappingHandlerMapping, base);
		MagicWorkbenchController magicWorkbenchController = new MagicWorkbenchController(configuration, properties, plugins);
		if (base != null) {
			configuration.setEnableWeb(true);
			mapping.registerController(magicWorkbenchController)
					.registerController(new MagicResourceController(configuration))
					.registerController(new MagicDataSourceController(configuration))
					.registerController(new MagicBackupController(configuration));
			pluginConfigurations.forEach(it -> it.controllerRegister().register(mapping, configuration));
		}
		// 注册接收推送的接口
		if (StringUtils.isNotBlank(properties.getSecretKey())) {
			mapping.register(mapping.paths(properties.getPushPath()).methods(RequestMethod.POST).build(), magicWorkbenchController, MagicWorkbenchController.class.getDeclaredMethod("receivePush", MultipartFile.class, String.class, Long.class, String.class));
		}
		// 设置拦截器信息
		this.requestInterceptorsProvider.getIfAvailable(Collections::emptyList).forEach(interceptor -> {
			logger.info("注册请求拦截器：{}", interceptor.getClass());
			configuration.addRequestInterceptor(interceptor);
		});
		// 打印banner
		if (this.properties.isBanner()) {
			configuration.printBanner(plugins.stream().map(Plugin::getName).collect(Collectors.toList()));
		}
		if (magicBackupService == null) {
			logger.error("当前备份设置未配置，强烈建议配置备份设置，以免代码丢失。");
		}
		// 备份清理
		if (properties.getBackup().isEnable() && properties.getBackup().getMaxHistory() > 0 && magicBackupService != null) {
			long interval = properties.getBackup().getMaxHistory() * 86400000L;
			// 1小时执行1次
			new ScheduledThreadPoolExecutor(1, r -> new Thread(r, "dbapi-clean-task")).scheduleAtFixedRate(() -> {
				try {
					long count = magicBackupService.removeBackupByTimestamp(System.currentTimeMillis() - interval);
					if (count > 0) {
						logger.info("已删除备份记录{}条", count);
					}
				} catch (Exception e) {
					logger.error("删除备份记录时出错", e);
				}
			}, 1, 1, TimeUnit.HOURS);
		}
		return configuration;
	}

	private List<HttpMessageConverter<?>> resolveHttpMessageConverters() {
		if (requestMappingHandlerAdapter != null) {
			try {
				List<HttpMessageConverter<?>> converters = requestMappingHandlerAdapter.getMessageConverters();
				if (converters != null && !converters.isEmpty()) {
					return converters;
				}
			} catch (Exception e) {
				logger.warn("获取Spring MVC消息转换器失败，回退到HttpMessageConverter Bean", e);
			}
		}
		return httpMessageConvertersProvider.getIfAvailable(Collections::emptyList);
	}

	@Bean
	@ConditionalOnMissingBean
	public AuthorizationInterceptor authorizationInterceptor(MagicAPIProperties properties){
		Security security = properties.getSecurity();
		return new DefaultAuthorizationInterceptor(security.getUsername(), security.getPassword());
	}

	@Bean
	@ConditionalOnMissingBean(com.smartj.dbapi.ext.context.PrincipalResolver.class)
	public com.smartj.dbapi.ext.context.PrincipalResolver defaultPrincipalResolver(AuthorizationInterceptor authorizationInterceptor) {
		return request -> {
			if (request == null) {
				return null;
			}
			com.smartj.dbapi.core.context.MagicUser user = (com.smartj.dbapi.core.context.MagicUser) request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
			if (user == null) {
				String token = request.getHeader(Constants.MAGIC_TOKEN_HEADER);
				if (StringUtils.isBlank(token)) {
					return null;
				}
				try {
					user = authorizationInterceptor.getUserByToken(token);
				} catch (Exception e) {
					return null;
				}
			}
			if (user == null) {
				return null;
			}
			com.smartj.dbapi.ext.context.Principal principal = new com.smartj.dbapi.ext.context.Principal();
			principal.setUserId(user.getId());
			principal.setUsername(user.getUsername());
			return principal;
		};
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry webSocketHandlerRegistry) {
		String web = properties.getWeb();
		MagicNotifyService magicNotifyService = magicNotifyServiceProvider.getObject();
		WebSocketSessionManager.setMagicNotifyService(magicNotifyService);
		if (web != null && !registerWebsocket) {
			registerWebsocket = true;
			MagicWebSocketDispatcher dispatcher = new MagicWebSocketDispatcher(properties.getInstanceId(), magicNotifyService, Arrays.asList(
					new MagicDebugHandler(),
					new MagicCoordinationHandler(),
					new MagicWorkbenchHandler(authorizationInterceptorProvider.getObject())
			));
			WebSocketHandlerRegistration registration = webSocketHandlerRegistry.addHandler(dispatcher, web + "/console");
			if (properties.isSupportCrossDomain()) {
				registration.setAllowedOrigins("*");
			}
		}
	}
}

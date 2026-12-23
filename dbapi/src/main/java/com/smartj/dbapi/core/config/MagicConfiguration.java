package com.smartj.dbapi.core.config;

import org.springframework.http.converter.HttpMessageConverter;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.resource.Resource;
import com.smartj.dbapi.core.web.RequestHandler;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.service.MagicDynamicRegistry;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.interceptor.AuthorizationInterceptor;
import com.smartj.dbapi.core.interceptor.RequestInterceptor;
import com.smartj.dbapi.core.service.MagicAPIService;
import com.smartj.dbapi.backup.service.MagicBackupService;
import com.smartj.dbapi.core.service.MagicNotifyService;
import com.smartj.dbapi.core.interceptor.ResultProvider;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.datasource.model.MagicDynamicDataSource;
import com.smartj.dbapi.datasource.spi.DynamicDataSourceProvider;
import com.smartj.dbapi.ext.context.PrincipalResolver;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class MagicConfiguration {

	/**
	 * 拦截器
	 */
	private final List<RequestInterceptor> requestInterceptors = new CopyOnWriteArrayList<>();

	/**
	 * 动态数据源提供者
	 */
	private final List<DynamicDataSourceProvider> dynamicDataSourceProviders = new CopyOnWriteArrayList<>();

	/**
	 * 登录主体解析器
	 */
	private final List<PrincipalResolver> principalResolvers = new CopyOnWriteArrayList<>();

	/**
	 * 运行时插件列表（用于工作台展示与前端资源）
	 */
	private final List<Plugin> runtimePlugins = new CopyOnWriteArrayList<>();

	public void addRuntimePlugin(Plugin plugin) {
		if (plugin != null) {
			this.runtimePlugins.add(plugin);
		}
	}

	public void removeRuntimePlugin(Plugin plugin) {
		this.runtimePlugins.remove(plugin);
	}

	public List<Plugin> getRuntimePlugins() {
		return runtimePlugins;
	}

	public void addPrincipalResolver(PrincipalResolver resolver) {
		this.principalResolvers.add(resolver);
	}

	public List<PrincipalResolver> getPrincipalResolvers() {
		return principalResolvers;
	}

	public void setPrincipalResolvers(List<PrincipalResolver> resolvers) {
		this.principalResolvers.clear();
		if (resolvers != null) {
			this.principalResolvers.addAll(resolvers);
		}
	}

	public void addDynamicDataSourceProvider(DynamicDataSourceProvider provider) {
		this.dynamicDataSourceProviders.add(provider);
	}

	public List<DynamicDataSourceProvider> getDynamicDataSourceProviders() {
		return dynamicDataSourceProviders;
	}

	public void setDynamicDataSourceProviders(List<DynamicDataSourceProvider> providers) {
		this.dynamicDataSourceProviders.clear();
		if (providers != null) {
			this.dynamicDataSourceProviders.addAll(providers);
		}
	}

	/**
	 * 编辑器配置文件
	 */
	private String editorConfig;

	private MagicAPIService magicAPIService;

	private MagicDynamicDataSource magicDynamicDataSource;

	/**
	 * 请求出错时，是否抛出异常
	 */
	private boolean throwException = false;

	/**
	 * 结果处理器
	 */
	private ResultProvider resultProvider;

	/**
	 * 项目提供者
	 */
	private ProjectProvider projectProvider;

	private MagicNotifyService magicNotifyService;

	private String instanceId;

	private Resource workspace;

	private List<HttpMessageConverter<?>> httpMessageConverters = new ArrayList<>();

	private AuthorizationInterceptor authorizationInterceptor;

	private MagicBackupService magicBackupService;

	private static MagicResourceService magicResourceService;

	private List<MagicDynamicRegistry<? extends MagicEntity>> magicDynamicRegistries;

	/**
	 * debug 超时时间
	 */
	private int debugTimeout;

	private boolean enableWeb = false;

	public void addRequestInterceptor(RequestInterceptor requestInterceptor) {
		if (requestInterceptor != null && !this.requestInterceptors.contains(requestInterceptor)) {
			this.requestInterceptors.add(requestInterceptor);
		}
	}

	public void removeRequestInterceptor(RequestInterceptor requestInterceptor) {
		this.requestInterceptors.remove(requestInterceptor);
	}

	public AuthorizationInterceptor getAuthorizationInterceptor() {
		return authorizationInterceptor;
	}

	public void setAuthorizationInterceptor(AuthorizationInterceptor authorizationInterceptor) {
		this.authorizationInterceptor = authorizationInterceptor;
	}

	public List<RequestInterceptor> getRequestInterceptors() {
		return requestInterceptors;
	}

	public boolean isThrowException() {
		return throwException;
	}

	public void setThrowException(boolean throwException) {
		this.throwException = throwException;
	}

	public ResultProvider getResultProvider() {
		return resultProvider;
	}

	public void setResultProvider(ResultProvider resultProvider) {
		this.resultProvider = resultProvider;
	}

	public ProjectProvider getProjectProvider() {
		return projectProvider;
	}

	public void setProjectProvider(ProjectProvider projectProvider) {
		this.projectProvider = projectProvider;
	}

	public List<HttpMessageConverter<?>> getHttpMessageConverters() {
		return httpMessageConverters;
	}

	public void setHttpMessageConverters(List<HttpMessageConverter<?>> httpMessageConverters) {
		this.httpMessageConverters = httpMessageConverters;
	}

	public int getDebugTimeout() {
		return debugTimeout;
	}

	public void setDebugTimeout(int debugTimeout) {
		this.debugTimeout = debugTimeout;
	}

	public boolean isEnableWeb() {
		return enableWeb;
	}

	public void setEnableWeb(boolean enableWeb) {
		this.enableWeb = enableWeb;
	}

	public String getEditorConfig() {
		return editorConfig;
	}

	public void setEditorConfig(String editorConfig) {
		this.editorConfig = editorConfig;
	}

	public Resource getWorkspace() {
		return workspace;
	}

	public void setWorkspace(Resource workspace) {
		this.workspace = workspace;
	}

	public MagicAPIService getMagicAPIService() {
		return magicAPIService;
	}

	public void setMagicAPIService(MagicAPIService magicAPIService) {
		this.magicAPIService = magicAPIService;
	}

	public MagicNotifyService getMagicNotifyService() {
		return magicNotifyService;
	}

	public void setMagicNotifyService(MagicNotifyService magicNotifyService) {
		this.magicNotifyService = magicNotifyService;
	}

	public String getInstanceId() {
		return instanceId;
	}

	public void setInstanceId(String instanceId) {
		this.instanceId = instanceId;
	}

	public MagicBackupService getMagicBackupService() {
		return magicBackupService;
	}

	public void setMagicBackupService(MagicBackupService magicBackupService) {
		this.magicBackupService = magicBackupService;
	}

	public MagicDynamicDataSource getMagicDynamicDataSource() {
		return magicDynamicDataSource;
	}

	public void setMagicDynamicDataSource(MagicDynamicDataSource magicDynamicDataSource) {
		this.magicDynamicDataSource = magicDynamicDataSource;
	}

	public static MagicResourceService getMagicResourceService() {
		return MagicConfiguration.magicResourceService;
	}

	public void setMagicResourceService(MagicResourceService magicResourceService) {
		MagicConfiguration.magicResourceService = magicResourceService;
	}

	public List<MagicDynamicRegistry<? extends MagicEntity>> getMagicDynamicRegistries() {
		return magicDynamicRegistries;
	}

	public void addMagicDynamicRegistry(MagicDynamicRegistry<? extends MagicEntity> registry) {
		if (magicDynamicRegistries == null) {
			magicDynamicRegistries = new CopyOnWriteArrayList<>();
		}
		if (registry != null && !magicDynamicRegistries.contains(registry)) {
			if (!(magicDynamicRegistries instanceof CopyOnWriteArrayList)) {
				magicDynamicRegistries = new CopyOnWriteArrayList<>(magicDynamicRegistries);
			}
			((CopyOnWriteArrayList<MagicDynamicRegistry<? extends MagicEntity>>) magicDynamicRegistries).add(registry);
		}
	}

	public void removeMagicDynamicRegistry(MagicDynamicRegistry<? extends MagicEntity> registry) {
		if (magicDynamicRegistries != null && registry != null) {
			magicDynamicRegistries.remove(registry);
		}
	}

	public void setMagicDynamicRegistries(List<MagicDynamicRegistry<? extends MagicEntity>> magicDynamicRegistries) {
		this.magicDynamicRegistries = new CopyOnWriteArrayList<>();
		if (magicDynamicRegistries != null) {
			this.magicDynamicRegistries.addAll(magicDynamicRegistries);
		}
	}

	/**
	 * 打印banner
	 */
	public void printBanner(List<String> plugins) {
		System.out.println("  __  __                _           _     ____  ___ ");
		System.out.println(" |  \\/  |  __ _   __ _ (_)  ___    / \\   |  _ \\|_ _|");
		System.out.println(" | |\\/| | / _` | / _` || | / __|  / _ \\  | |_) || | ");
		System.out.println(" | |  | || (_| || (_| || || (__  / ___ \\ |  __/ | | ");
		System.out.println(" |_|  |_| \\__,_| \\__, ||_| \\___|/_/   \\_\\|_|   |___|");
		System.out.println("                  |___/                        " + Objects.toString(RequestHandler.class.getPackage().getImplementationVersion(), ""));
		if(!plugins.isEmpty()){
			System.out.println("集成插件：");
			plugins.stream().peek(it -> System.out.print("- ")).forEach(System.out::println);
		}
	}
}

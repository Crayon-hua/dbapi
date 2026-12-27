package com.smartj.dbapi.springdoc;

import jakarta.servlet.ServletContext;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.properties.AbstractSwaggerUiConfigProperties;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigParameters;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.springdoc.entity.SwaggerEntity;
import com.smartj.dbapi.springdoc.entity.SwaggerProvider;
import com.smartj.dbapi.utils.Mapping;
import com.smartj.dbapi.utils.PathUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Configuration
@EnableConfigurationProperties(SpringDocConfig.class)
@ConditionalOnProperty(
		name = {"springdoc.api-docs.enabled"},
		matchIfMissing = true
)
public class MagicSpringDocConfiguration implements MagicPluginConfiguration {

	private final MagicAPIProperties properties;
	private final SpringDocConfig springDocConfig;
	@Autowired
	@Lazy
	private RequestMappingHandlerMapping requestMappingHandlerMapping;

	private final ObjectProvider<RequestMagicDynamicRegistry> requestMagicDynamicRegistryObjectProvider;
	private final ObjectProvider<ProjectProvider> projectProviderProvider;
	private final MagicResourceService magicResourceService;
	private final ServletContext servletContext;

	private boolean createdMapping = false;

	private static Logger logger = LoggerFactory.getLogger(MagicSpringDocConfiguration.class);

	public MagicSpringDocConfiguration(MagicAPIProperties properties, SpringDocConfig springDocConfig, ObjectProvider<RequestMagicDynamicRegistry> requestMagicDynamicRegistryObjectProvider, ObjectProvider<ProjectProvider> projectProviderProvider, MagicResourceService magicResourceService, ServletContext servletContext) {
		this.properties = properties;
		this.springDocConfig = springDocConfig;
		this.requestMagicDynamicRegistryObjectProvider = requestMagicDynamicRegistryObjectProvider;
		this.projectProviderProvider = projectProviderProvider;
		this.magicResourceService = magicResourceService;
		this.servletContext = servletContext;
	}

	@Override
	public Plugin plugin() {
		return new Plugin("SpringDoc");
	}

	@Bean
	@Primary
	@ConditionalOnMissingBean(SwaggerUiConfigParameters.class)
	public SwaggerUiConfigProperties magicSwaggerUiConfigProperties(SwaggerUiConfigProperties swaggerUiConfigProperties, SpringDocConfigProperties springDocConfigProperties){
		Set<AbstractSwaggerUiConfigProperties.SwaggerUrl> urls = swaggerUiConfigProperties.getUrls();
		if (urls == null){
			urls = new LinkedHashSet<>();
			AbstractSwaggerUiConfigProperties.SwaggerUrl url = new AbstractSwaggerUiConfigProperties.SwaggerUrl("default", springDocConfigProperties.getApiDocs().getPath(), null);
			urls.add(url);
		} else {
			urls = new LinkedHashSet<>(urls);
		}
		urls.add(new AbstractSwaggerUiConfigProperties.SwaggerUrl(springDocConfig.getGroupName(), servletContext.getContextPath() + springDocConfig.getLocation(), null){
			@Override
			public String getUrl() {
				try {
					if (!createdMapping){
						createdMapping = true;
						createSwaggerProvider(requestMagicDynamicRegistryObjectProvider, magicResourceService, servletContext);
					}
				} catch (Exception e) {
					logger.error("注册springdoc接口失败", e);
				}
				return super.getUrl();
			}
		});
		swaggerUiConfigProperties.setUrls(urls);
		DynamicSwaggerUiConfigProperties dynamic = new DynamicSwaggerUiConfigProperties(this);
		BeanUtils.copyProperties(swaggerUiConfigProperties, dynamic);
		return dynamic;
	}

	private static class DynamicSwaggerUiConfigProperties extends SwaggerUiConfigProperties {

		private final MagicSpringDocConfiguration configuration;

		private DynamicSwaggerUiConfigProperties(MagicSpringDocConfiguration configuration) {
			this.configuration = configuration;
		}

		@Override
		public Set<SwaggerUrl> getUrls() {
			Set<SwaggerUrl> urls = super.getUrls();
			Set<SwaggerUrl> result = urls == null ? new LinkedHashSet<>() : new LinkedHashSet<>(urls);
			configuration.addProjectUrls(result);
			return result;
		}

		@Override
		public Set<SwaggerUrl> cloneUrls() {
			return getUrls().stream()
					.map(swaggerUrl -> new SwaggerUrl(swaggerUrl.getName(), swaggerUrl.getUrl(), swaggerUrl.getDisplayName()))
					.collect(Collectors.toCollection(LinkedHashSet::new));
		}
	}

	@Bean
	@Primary
	@Lazy
	public SwaggerUiConfigParameters magicSwaggerUiConfigParameters(SwaggerUiConfigProperties swaggerUiConfigProperties) {
		return new SwaggerUiConfigParameters(swaggerUiConfigProperties) {
			@Override
			public Map<String, Object> getConfigParameters() {
				Map<String, Object> params = super.getConfigParameters();
				if (!createdMapping) {
					createdMapping = true;
					try {
						createSwaggerProvider(requestMagicDynamicRegistryObjectProvider, magicResourceService, servletContext);
					} catch (NoSuchMethodException e) {
						logger.error("注册springdoc接口失败", e);
						return params;
					}
				}
				Set<SwaggerUrl> urls = (Set<SwaggerUrl>) params.get("urls");
				if (urls == null) {
					urls = new HashSet<>();
					SwaggerUrl url = new SwaggerUrl("default", (String) params.remove("url"), null);
					urls.add(url);
				} else {
					urls = new HashSet<>(urls);
				}
				urls.add(new SwaggerUrl(springDocConfig.getGroupName(), servletContext.getContextPath() + springDocConfig.getLocation(), null));
				addProjectUrls(urls);
				params.put("urls", urls);
				return params;
			}
		};
	}

	private void addProjectUrls(Set<AbstractSwaggerUiConfigProperties.SwaggerUrl> urls) {
		ProjectProvider projectProvider = projectProviderProvider.getIfAvailable();
		if (projectProvider == null) {
			return;
		}
		for (ProjectContext project : projectProvider.getProjects()) {
			if (project == null || StringUtils.isBlank(project.getCode()) || !project.isEnabled()) {
				continue;
			}
			String code = StringUtils.trim(project.getCode());
			String displayName = StringUtils.defaultIfBlank(project.getName(), code);
			urls.add(new AbstractSwaggerUiConfigProperties.SwaggerUrl("project:" + code,
					servletContext.getContextPath() + projectLocation(code), displayName));
		}
	}

	private String projectLocation(String projectCode) {
		return projectLocationPrefix() + projectCode + "/swagger2.json";
	}

	private String projectLocationPattern() {
		return projectLocationPrefix() + "{projectCode}/swagger2.json";
	}

	private String projectLocationPrefix() {
		String location = StringUtils.defaultIfBlank(springDocConfig.getLocation(), "/v2/api-docs/dbapi/swagger2.json");
		int index = location.lastIndexOf('/');
		String base = index >= 0 ? location.substring(0, index + 1) : "/";
		return PathUtils.replaceSlash(base + "project/");
	}


	private void createSwaggerProvider(ObjectProvider<RequestMagicDynamicRegistry> requestMagicDynamicRegistryObjectProvider, MagicResourceService magicResourceService, ServletContext servletContext) throws NoSuchMethodException {
		Mapping mapping = Mapping.create(requestMappingHandlerMapping);
		RequestMappingInfo requestMappingInfo = mapping.paths(springDocConfig.getLocation()).build();
		SwaggerEntity.License license = new SwaggerEntity.License("MIT", "https://opensource.org/licenses/MIT");
		SwaggerEntity.Info info = new SwaggerEntity.Info(springDocConfig.getDescription(), springDocConfig.getVersion(), springDocConfig.getTitle(), license, springDocConfig.getConcat());

		//具体参考：https://swagger.io/docs/specification/2-0/authentication/
		Map<String, Object> securityDefinitionMap = new HashMap<>();
		Map<String, Object> securityMap = new HashMap<>();

		if (springDocConfig.getBasicAuth() != null) {
			securityDefinitionMap.put(SwaggerEntity.BasicAuth.KEY_NAME, springDocConfig.getBasicAuth());

			//the Basic and API key security items use an empty array instead.
			securityMap.put(SwaggerEntity.BasicAuth.KEY_NAME, new String[]{});
		}
		if (springDocConfig.getApiKeyAuth() != null) {
			securityDefinitionMap.put(SwaggerEntity.ApiKeyAuth.KEY_NAME, springDocConfig.getApiKeyAuth());

			//the Basic and API key security items use an empty array instead.
			securityMap.put(SwaggerEntity.ApiKeyAuth.KEY_NAME, new String[]{});
		}
		if (springDocConfig.getOauth2() != null) {
			SwaggerEntity.OAuth2 oAuth2 = springDocConfig.getOauth2();
			securityDefinitionMap.put(SwaggerEntity.OAuth2.KEY_NAME, oAuth2);

			Map<String, String> scopes = oAuth2.getScopes();
			if (scopes != null) {
				Set<String> strings = scopes.keySet();
				securityMap.put(SwaggerEntity.OAuth2.KEY_NAME, strings);
			}
		}
		// 构建文档信息
		SwaggerProvider swaggerProvider = new SwaggerProvider(requestMagicDynamicRegistryObjectProvider.getObject(), magicResourceService, servletContext.getContextPath(),
				info, properties.isPersistenceResponseBody(), properties.getPrefix(), securityDefinitionMap, securityMap,
				projectProviderProvider.getIfAvailable());
		// 注册swagger.json
		mapping.register(requestMappingInfo, swaggerProvider, SwaggerProvider.class.getDeclaredMethod("swaggerJson"));
		// 注册按项目拆分的swagger.json
		RequestMappingInfo projectMapping = mapping.paths(projectLocationPattern()).build();
		mapping.register(projectMapping, swaggerProvider, SwaggerProvider.class.getDeclaredMethod("projectSwaggerJson", String.class));
	}
}

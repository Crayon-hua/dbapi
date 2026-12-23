package com.smartj.dbapi.component.starter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.smartj.dbapi.component.service.ComponentInfoMagicResourceStorage;
import com.smartj.dbapi.component.service.ComponentMagicDynamicRegistry;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;

@Configuration
public class MagicAPIComponentConfiguration implements MagicPluginConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public ComponentInfoMagicResourceStorage componentInfoMagicResourceStorage() {
		return new ComponentInfoMagicResourceStorage();
	}

	@Bean
	@ConditionalOnMissingBean
	public ComponentMagicDynamicRegistry componentMagicDynamicRegistry(ComponentInfoMagicResourceStorage componentInfoMagicResourceStorage) {
		return new ComponentMagicDynamicRegistry(componentInfoMagicResourceStorage);
	}

	@Override
	public Plugin plugin() {
		 return new Plugin("组件", "MagicComponent", "magic-component.1.0.0.iife.js");
	}

}

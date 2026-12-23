package com.smartj.dbapi.elasticsearch;

import co.elastic.clients.transport.rest5_client.low_level.Rest5Client;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;

@Configuration
public class MagicElasticSearchConfiguration implements MagicPluginConfiguration {

	@Override
	public Plugin plugin() {
		return new Plugin("ElasticSearch");
	}

	@Bean
	@ConditionalOnBean(Rest5Client.class)
	public ElasticSearchModule elasticSearchModule(Rest5Client rest5Client) {
		return new ElasticSearchModule(rest5Client);
	}
}

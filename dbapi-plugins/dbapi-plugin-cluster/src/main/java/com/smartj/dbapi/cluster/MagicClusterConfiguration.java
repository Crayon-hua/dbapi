package com.smartj.dbapi.cluster;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.MagicNotify;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.service.MagicAPIService;
import com.smartj.dbapi.core.service.MagicNotifyService;
import com.smartj.dbapi.redis.RedisModule;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.Arrays;


@EnableConfigurationProperties(ClusterConfig.class)
@Configuration
public class MagicClusterConfiguration implements MagicPluginConfiguration {

	private final ClusterConfig config;

	private final MagicAPIProperties properties;

	private final Logger logger = LoggerFactory.getLogger(MagicClusterConfiguration.class);

	public MagicClusterConfiguration(MagicAPIProperties properties, ClusterConfig config) {
		this.properties = properties;
		this.config = config;
	}

	@Override
	public Plugin plugin() {
		return new Plugin("Cluster");
	}

	/**
	 * 使用Redis推送通知
	 */
	@Bean
	@ConditionalOnMissingBean
	public MagicNotifyService magicNotifyService(RedisModule redisModule) {
		return magicNotify -> redisModule.execute("publish", Arrays.asList(config.getChannel(), JsonUtils.toJsonString(magicNotify)));
	}

	/**
	 * 消息处理服务
	 */
	@Bean
	@ConditionalOnMissingBean
	public MagicSynchronizationService magicSynchronizationService(MagicNotifyService magicNotifyService) {
		return new MagicSynchronizationService(magicNotifyService, properties.getInstanceId());
	}

	/**
	 * 集群通知监听
	 */
	@Bean
	public RedisMessageListenerContainer magicRedisMessageListenerContainer(RedisConnectionFactory redisConnectionFactory, MagicAPIService magicAPIService) {
		logger.info("开启集群通知监听， Redis channel: {}", config.getChannel());
		RedisMessageListenerContainer redisMessageListenerContainer = new RedisMessageListenerContainer();
		redisMessageListenerContainer.setConnectionFactory(redisConnectionFactory);
		redisMessageListenerContainer.addMessageListener((message, pattern) -> magicAPIService.processNotify(JsonUtils.readValue(message.getBody(), MagicNotify.class)), ChannelTopic.of(config.getChannel()));
		return redisMessageListenerContainer;
	}
}

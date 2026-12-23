package com.smartj.dbapi.task.starter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import com.smartj.dbapi.core.config.MagicPluginConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.web.MagicControllerRegister;
import com.smartj.dbapi.task.service.TaskInfoMagicResourceStorage;
import com.smartj.dbapi.task.service.TaskMagicDynamicRegistry;
import com.smartj.dbapi.task.web.MagicTaskController;

@Configuration
@EnableConfigurationProperties(MagicTaskConfig.class)
public class MagicAPITaskConfiguration implements MagicPluginConfiguration {

	private final MagicTaskConfig config;

	public MagicAPITaskConfiguration(MagicTaskConfig config) {
		this.config = config;
	}

	@Bean
	@ConditionalOnMissingBean
	public TaskInfoMagicResourceStorage taskInfoMagicResourceStorage() {
		return new TaskInfoMagicResourceStorage();
	}

	@Bean
	@ConditionalOnMissingBean
	public TaskMagicDynamicRegistry taskMagicDynamicRegistry(TaskInfoMagicResourceStorage taskInfoMagicResourceStorage) {
		MagicTaskConfig.Shutdown shutdown = config.getShutdown();
		ThreadPoolTaskScheduler poolTaskScheduler = null;
		if(config.isEnable()){
			poolTaskScheduler = new ThreadPoolTaskScheduler();
			poolTaskScheduler.setPoolSize(config.getPool().getSize());
			poolTaskScheduler.setWaitForTasksToCompleteOnShutdown(shutdown.isAwaitTermination());
			if(shutdown.getAwaitTerminationPeriod() != null){
				poolTaskScheduler.setAwaitTerminationSeconds((int) shutdown.getAwaitTerminationPeriod().getSeconds());
			}
			poolTaskScheduler.setThreadNamePrefix(config.getThreadNamePrefix());
			poolTaskScheduler.initialize();
		}
		return new TaskMagicDynamicRegistry(taskInfoMagicResourceStorage, poolTaskScheduler, config.isLog());
	}

	@Override
	public Plugin plugin() {
		return new Plugin("定时任务", "MagicTask", "magic-task.1.0.0.iife.js");
	}

	@Override
	public MagicControllerRegister controllerRegister() {
		return (mapping, configuration) -> mapping.registerController(new MagicTaskController(configuration));
	}
}

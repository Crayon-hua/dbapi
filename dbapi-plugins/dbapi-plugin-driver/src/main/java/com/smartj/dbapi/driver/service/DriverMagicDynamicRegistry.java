package com.smartj.dbapi.driver.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.event.EventAction;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.datasource.model.DataSourceInfo;
import com.smartj.dbapi.datasource.service.DataSourceMagicDynamicRegistry;
import com.smartj.dbapi.driver.model.DriverInfo;
import com.smartj.dbapi.driver.store.DriverRegistry;
import com.smartj.dbapi.driver.store.DriverStore;
import org.springframework.context.event.EventListener;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 驱动描述符动态注册表：资源变化时加载/卸载驱动，并重建受影响的数据源节点。
 */
public class DriverMagicDynamicRegistry extends AbstractMagicDynamicRegistry<DriverInfo> {

	private static final Logger logger = LoggerFactory.getLogger(DriverMagicDynamicRegistry.class);

	private final DriverStore driverStore;

	private final DriverRegistry driverRegistry;

	private final ObjectProvider<DataSourceMagicDynamicRegistry> dataSourceRegistryProvider;

	public DriverMagicDynamicRegistry(MagicResourceStorage<DriverInfo> magicResourceStorage,
									  DriverStore driverStore,
									  DriverRegistry driverRegistry,
									  ObjectProvider<DataSourceMagicDynamicRegistry> dataSourceRegistryProvider) {
		super(magicResourceStorage);
		this.driverStore = driverStore;
		this.driverRegistry = driverRegistry;
		this.dataSourceRegistryProvider = dataSourceRegistryProvider;
	}

	@EventListener(condition = "#event.type == 'driver'")
	public void onFileEvent(FileEvent event) {
		try {
			DriverInfo info = (DriverInfo) event.getEntity();
			processEvent(event);
			if (event.getAction() == EventAction.DELETE) {
				driverStore.deleteVersionFiles(info);
			}
		} catch (Exception e) {
			logger.error("注册驱动失败", e);
		}
	}

	@Override
	public boolean register(DriverInfo entity) {
		unregister(entity);
		return super.register(entity);
	}

	@Override
	protected boolean register(MappingNode<DriverInfo> mappingNode) {
		DriverInfo info = mappingNode.getEntity();
		String dbType = info.getDbType();
		if (info.isDisabled()) {
			boolean had = driverRegistry.get(dbType) != null;
			driverRegistry.unregister(dbType);
			if (had) {
				refreshAffected(info, false);
			}
			return true;
		}
		boolean had = driverRegistry.get(dbType) != null;
		try {
			if (StringUtils.isBlank(info.getFilePath())) {
				if (!isClassPresent(info.getDriverClass())) {
					logger.debug("驱动[{}]未在类路径找到: {}", dbType, info.getDriverClass());
					driverRegistry.unregister(dbType);
					if (had) {
						refreshAffected(info, false);
					}
					return false;
				}
				driverStore.loadBuiltin(info, driverRegistry);
			} else {
				Path dir = driverStore.resolveFilePath(info.getFilePath());
				if (!Files.isDirectory(dir)) {
					logger.warn("驱动[{}]目录不存在: {}", dbType, info.getFilePath());
					driverRegistry.unregister(dbType);
					if (had) {
						refreshAffected(info, false);
					}
					return false;
				}
				driverStore.load(info, dir, driverRegistry);
			}
			refreshAffected(info, true);
			logger.info("动态驱动[{}]加载成功: {}", dbType, info.getDriverClass());
			return true;
		} catch (Exception e) {
			logger.error("动态驱动[{}]加载失败: {}", dbType, e.getMessage());
			driverRegistry.unregister(dbType);
			refreshAffected(info, false);
			return false;
		}
	}

	@Override
	protected void unregister(MappingNode<DriverInfo> mappingNode) {
		DriverInfo info = mappingNode.getEntity();
		boolean had = driverRegistry.get(info.getDbType()) != null;
		driverRegistry.unregister(info.getDbType());
		if (had) {
			refreshAffected(info, false);
		}
	}

	private void refreshAffected(DriverInfo driver, boolean reRegister) {
		MagicResourceService resourceService = MagicConfiguration.getMagicResourceService();
		if (resourceService == null) {
			return;
		}
		DataSourceMagicDynamicRegistry dsRegistry = dataSourceRegistryProvider.getIfAvailable();
		if (dsRegistry == null) {
			return;
		}
		List<DataSourceInfo> affected = new ArrayList<>();
		try {
			for (DataSourceInfo ds : resourceService.<DataSourceInfo>files("datasource")) {
				if (matches(driver, ds)) {
					affected.add(ds);
				}
			}
		} catch (Exception e) {
			logger.warn("查询受影响数据源失败: {}", e.getMessage());
			return;
		}
		for (DataSourceInfo ds : affected) {
			try {
				dsRegistry.unregister(ds);
			} catch (Exception ignored) {
				// 未注册时忽略
			}
			if (reRegister) {
				try {
					dsRegistry.register(ds);
				} catch (Exception e) {
					logger.warn("数据源[{}]重新注册失败: {}", ds.getName(), e.getMessage());
				}
			}
		}
	}

	private boolean matches(DriverInfo driver, DataSourceInfo ds) {
		if (StringUtils.isNotBlank(ds.getDbType())) {
			return driver.getDbType() != null && ds.getDbType().trim().equalsIgnoreCase(driver.getDbType().trim());
		}
		return StringUtils.isNotBlank(ds.getDriverClassName())
				&& StringUtils.isNotBlank(driver.getDriverClass())
				&& ds.getDriverClassName().trim().equals(driver.getDriverClass().trim());
	}

	private boolean isClassPresent(String className) {
		if (StringUtils.isBlank(className)) {
			return false;
		}
		try {
			Class.forName(className, false, Thread.currentThread().getContextClassLoader());
			return true;
		} catch (Throwable e) {
			return false;
		}
	}
}

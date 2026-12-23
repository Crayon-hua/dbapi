package com.smartj.dbapi.driver.service;

import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.driver.model.DriverInfo;
import com.smartj.dbapi.utils.IoUtils;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class DriverInfoMagicResourceStorage implements MagicResourceStorage<DriverInfo>, JsonCodeConstants {

	private MagicResourceService magicResourceService;

	@Override
	public String folder() {
		return "driver";
	}

	@Override
	public String suffix() {
		return ".json";
	}

	@Override
	public Class<DriverInfo> magicClass() {
		return DriverInfo.class;
	}

	@Override
	public boolean requirePath() {
		return false;
	}

	@Override
	public boolean requiredScript() {
		return false;
	}

	@Override
	public boolean allowRoot() {
		return true;
	}

	@Override
	public String buildMappingKey(DriverInfo entity) {
		return entity.getDbType() == null ? "" : entity.getDbType().trim().toLowerCase(Locale.ROOT);
	}

	@Override
	public void validate(DriverInfo entity) {
		notBlank(entity.getDbType(), new JsonCode(-1, "dbType不能为空"));
		notBlank(entity.getDriverClass(), new JsonCode(-1, "driverClass不能为空"));
		isTrue(IoUtils.validateFileName(entity.getDbType()), new JsonCode(-1, "dbType包含非法字符"));
		boolean noneMatch = magicResourceService.listFiles("driver:0").stream()
				.map(it -> (DriverInfo) it)
				.filter(it -> !Objects.equals(it.getId(), entity.getId()))
				.noneMatch(it -> it.getDbType() != null && it.getDbType().trim().equalsIgnoreCase(entity.getDbType().trim()));
		isTrue(noneMatch, new JsonCode(-1, "dbType已被使用，请更换后在试"));
	}

	@Override
	public void setMagicResourceService(MagicResourceService magicResourceService) {
		this.magicResourceService = magicResourceService;
	}

	@Override
	public DriverInfo read(byte[] bytes) {
		return JsonUtils.readValue(bytes, DriverInfo.class);
	}

	@Override
	public byte[] write(MagicEntity entity) {
		DriverInfo copy = (DriverInfo) entity.copy();
		copy.setLoaded(null);
		copy.setBuiltinOnClasspath(null);
		copy.setJars(null);
		return JsonUtils.toJsonBytes(copy);
	}
}

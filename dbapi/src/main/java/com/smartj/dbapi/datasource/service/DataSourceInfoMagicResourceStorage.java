package com.smartj.dbapi.datasource.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.datasource.model.DataSourceInfo;
import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.utils.IoUtils;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.Objects;

public class DataSourceInfoMagicResourceStorage implements MagicResourceStorage<DataSourceInfo>, JsonCodeConstants {

	private MagicResourceService magicResourceService;

	@Override
	public String folder() {
		return "datasource";
	}

	@Override
	public String suffix() {
		return ".json";
	}

	@Override
	public Class<DataSourceInfo> magicClass() {
		return DataSourceInfo.class;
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
	public String buildMappingKey(DataSourceInfo info) {
		String ns = StringUtils.isBlank(info.getProjectCode()) ? "" : info.getProjectCode() + "::";
		return String.format("%s%s-%s", ns, info.getKey(), info.getUpdateTime());
	}

	@Override
	public void validate(DataSourceInfo entity) {
		notBlank(entity.getUrl(), DS_URL_REQUIRED);
		notBlank(entity.getKey(), DS_KEY_REQUIRED);
		isTrue(IoUtils.validateFileName(entity.getKey()), DATASOURCE_KEY_INVALID);
		String namespace = StringUtils.isBlank(entity.getProjectCode()) ? "" : entity.getProjectCode();
		boolean noneMatchKey = magicResourceService.listFiles("datasource:0").stream()
				.map(it -> (DataSourceInfo)it)
				.filter(it -> !it.getId().equals(entity.getId()))
				.noneMatch(it -> {
					String otherNamespace = StringUtils.isBlank(it.getProjectCode()) ? "" : it.getProjectCode();
					return Objects.equals(otherNamespace, namespace) && Objects.equals(it.getKey(), entity.getKey());
				});
		isTrue(noneMatchKey, DS_KEY_CONFLICT);
	}

	@Override
	public void setMagicResourceService(MagicResourceService magicResourceService) {
		this.magicResourceService = magicResourceService;
	}

	@Override
	public DataSourceInfo read(byte[] bytes) {
		return JsonUtils.readValue(bytes, DataSourceInfo.class);
	}

	@Override
	public byte[] write(MagicEntity entity) {
		return JsonUtils.toJsonBytes(entity);
	}
}

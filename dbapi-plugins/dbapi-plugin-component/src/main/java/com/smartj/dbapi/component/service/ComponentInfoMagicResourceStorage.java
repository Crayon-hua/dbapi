package com.smartj.dbapi.component.service;

import com.smartj.dbapi.component.model.ComponentInfo;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.service.AbstractPathMagicResourceStorage;

import java.util.UUID;

public class ComponentInfoMagicResourceStorage extends AbstractPathMagicResourceStorage<ComponentInfo> {

	@Override
	public String folder() {
		return "component";
	}

	@Override
	public Class<ComponentInfo> magicClass() {
		return ComponentInfo.class;
	}

	@Override
	public void validate(ComponentInfo entity) {
	}

	@Override
	public String buildMappingKey(ComponentInfo info) {
		return buildMappingKey(info, magicResourceService.getGroupPath(info.getGroupId()));
	}

}

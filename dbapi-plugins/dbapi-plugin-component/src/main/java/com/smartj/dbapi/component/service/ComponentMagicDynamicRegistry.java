package com.smartj.dbapi.component.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import com.smartj.dbapi.component.model.ComponentInfo;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.event.GroupEvent;
import com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry;
import com.smartj.dbapi.core.service.MagicResourceStorage;

public class ComponentMagicDynamicRegistry extends AbstractMagicDynamicRegistry<ComponentInfo> {

	public ComponentMagicDynamicRegistry(MagicResourceStorage<ComponentInfo> magicResourceStorage) {
		super(magicResourceStorage);
	}

	@EventListener(condition = "#event.type == 'component'")
	public void onFileEvent(FileEvent event) {
		processEvent(event);
	}

	@EventListener(condition = "#event.type == 'component'")
	public void onGroupEvent(GroupEvent event) {
		processEvent(event);
	}

}

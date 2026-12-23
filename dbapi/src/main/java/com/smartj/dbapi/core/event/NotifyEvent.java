package com.smartj.dbapi.core.event;

import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.model.MagicNotify;

public class NotifyEvent extends MagicEvent {

	private String id;

	public NotifyEvent(MagicNotify notify) {
		super(notify.getType(), notify.getAction(), Constants.EVENT_SOURCE_NOTIFY);
		this.id = notify.getId();
	}

	public String getId() {
		return id;
	}
}

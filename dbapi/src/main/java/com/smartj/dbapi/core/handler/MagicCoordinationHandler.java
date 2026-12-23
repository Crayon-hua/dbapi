package com.smartj.dbapi.core.handler;

import com.smartj.dbapi.core.annotation.Message;
import com.smartj.dbapi.core.config.MessageType;
import com.smartj.dbapi.core.config.WebSocketSessionManager;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.context.MagicConsoleSession;

public class MagicCoordinationHandler {

	@Message(MessageType.SET_FILE_ID)
	public void setFileId(MagicConsoleSession session, String fileId) {
		session.setAttribute(Constants.WEBSOCKET_ATTRIBUTE_FILE_ID, fileId);
		WebSocketSessionManager.sendToOther(session.getClientId(), MessageType.INTO_FILE_ID, session.getAttribute(Constants.WEBSOCKET_ATTRIBUTE_CLIENT_ID), fileId);
	}
}

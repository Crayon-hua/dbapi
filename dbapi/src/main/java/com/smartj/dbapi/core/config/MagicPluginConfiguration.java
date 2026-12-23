package com.smartj.dbapi.core.config;

import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.web.MagicControllerRegister;

public interface MagicPluginConfiguration {

	Plugin plugin();


	/**
	 * 注册Controller
	 */
	default MagicControllerRegister controllerRegister(){
		return (mapping, configuration) -> { };
	}
}

package com.smartj.dbapi.core.web;

import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.utils.Mapping;

public interface MagicControllerRegister {

	void register(Mapping mapping, MagicConfiguration configuration);
}

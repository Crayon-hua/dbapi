package com.smartj.dbapi.function.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.event.GroupEvent;
import com.smartj.dbapi.function.model.FunctionInfo;
import com.smartj.dbapi.core.model.Parameter;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.utils.ScriptManager;
import com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry;
import org.ssssssss.script.MagicResourceLoader;
import org.ssssssss.script.MagicScriptContext;
import org.ssssssss.script.exception.MagicExitException;
import org.ssssssss.script.runtime.ExitValue;

import java.util.List;
import java.util.function.Function;

public class FunctionMagicDynamicRegistry extends AbstractMagicDynamicRegistry<FunctionInfo> {

	private static final Logger logger = LoggerFactory.getLogger(FunctionMagicDynamicRegistry.class);

	public FunctionMagicDynamicRegistry(MagicResourceStorage<FunctionInfo> magicResourceStorage) {
		super(magicResourceStorage);
		MagicResourceLoader.addFunctionLoader(this::lookupLambdaFunction);
	}

	private Object lookupLambdaFunction(MagicScriptContext context, String path) {
		FunctionInfo functionInfo = getMapping(path);
		if (functionInfo != null) {
			String scriptName = MagicConfiguration.getMagicResourceService().getScriptName(functionInfo);
			List<Parameter> parameters = functionInfo.getParameters();
			return (Function<Object[], Object>) objects -> {
				MagicScriptContext functionContext = new MagicScriptContext(context.getRootVariables());
				functionContext.setScriptName(scriptName);
				if (objects != null) {
					for (int i = 0, len = objects.length, size = parameters.size(); i < len && i < size; i++) {
						functionContext.set(parameters.get(i).getName(), objects[i]);
					}
				}
				Object value = ScriptManager.executeScript(functionInfo.getScript(), functionContext);
				if (value instanceof ExitValue) {
					throw new MagicExitException((ExitValue) value);
				}
				return value;
			};
		}
		return null;
	}

	@EventListener(condition = "#event.type == 'function'")
	public void onFileEvent(FileEvent event) {
		processEvent(event);
	}

	@EventListener(condition = "#event.type == 'function'")
	public void onGroupEvent(GroupEvent event) {
		processEvent(event);
	}

	@Override
	protected boolean register(MappingNode<FunctionInfo> mappingNode) {
		logger.debug("注册函数：{}", mappingNode.getMappingKey());
		return true;
	}

	@Override
	protected void unregister(MappingNode<FunctionInfo> mappingNode) {
		logger.debug("取消注册函数：{}", mappingNode.getMappingKey());
	}
}

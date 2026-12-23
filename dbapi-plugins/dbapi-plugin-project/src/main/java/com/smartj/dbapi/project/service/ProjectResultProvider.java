package com.smartj.dbapi.project.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.context.ProjectProvider;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.interceptor.DefaultResultProvider;
import com.smartj.dbapi.core.interceptor.ResultProvider;
import com.smartj.dbapi.ext.context.ProjectContext;
import com.smartj.dbapi.project.model.ProjectInfo;
import com.smartj.dbapi.project.model.ProjectResponseConfig;
import org.ssssssss.script.functions.ObjectConvertExtension;
import org.ssssssss.script.runtime.ExitValue;

import java.util.Map;
import java.util.Objects;

/**
 * 项目级结果封装实现：按项目 responseConfig 生成统一响应，未配置/内置模式委托全局默认实现。
 */
public class ProjectResultProvider implements ResultProvider, JsonCodeConstants {

	private static final Logger logger = LoggerFactory.getLogger(ProjectResultProvider.class);

	private final ObjectProvider<ProjectProvider> projectProviderProvider;

	private final ObjectProvider<MagicAPIProperties> propertiesProvider;

	private final ProjectResponseEvaluator evaluator = new ProjectResponseEvaluator();

	private final ProjectExpressionCache expressionCache = new ProjectExpressionCache();

	public ProjectResultProvider(ObjectProvider<ProjectProvider> projectProviderProvider,
								 ObjectProvider<MagicAPIProperties> propertiesProvider) {
		this.projectProviderProvider = projectProviderProvider;
		this.propertiesProvider = propertiesProvider;
	}

	@EventListener(condition = "#event.type == 'project'")
	public void onProjectEvent(FileEvent event) {
		if (event.getEntity() instanceof ProjectContext) {
			expressionCache.invalidate(((ProjectContext) event.getEntity()).getCode());
		} else {
			expressionCache.clear();
		}
	}

	@Override
	public Object buildResult(RequestEntity requestEntity, Object data) {
		ProjectContext project = resolveProject(requestEntity);
		ProjectResponseConfig config = resolveConfig(project);
		int successCode = Constants.RESPONSE_CODE_SUCCESS;
		if (config != null && !evaluator.isBuiltin(config) && evaluator.isConfigured(config) && config.getSuccessCode() != null) {
			successCode = config.getSuccessCode();
		}
		if (data instanceof ExitValue) {
			ExitValue exitValue = (ExitValue) data;
			Object[] values = exitValue.getValues();
			int code = values.length > 0 ? ObjectConvertExtension.asInt(values[0], successCode) : successCode;
			String message = values.length > 1 ? Objects.toString(values[1], Constants.RESPONSE_MESSAGE_SUCCESS) : Constants.RESPONSE_MESSAGE_SUCCESS;
			return buildResult(requestEntity, code, message, values.length > 2 ? values[2] : null);
		}
		return buildResult(requestEntity, successCode, Constants.RESPONSE_MESSAGE_SUCCESS, data);
	}

	@Override
	public Object buildResult(RequestEntity requestEntity, int code, String message, Object data) {
		ProjectContext project = resolveProject(requestEntity);
		ProjectResponseConfig config = resolveConfig(project);
		if (config == null || evaluator.isBuiltin(config) || !evaluator.isConfigured(config)) {
			return fallback().buildResult(requestEntity, code, message, data);
		}
		if (code == Constants.RESPONSE_CODE_INVALID && config.getInvalidCode() != null) {
			code = config.getInvalidCode();
		}
		long timestamp = System.currentTimeMillis();
		try {
			Map<String, Object> variables = evaluator.baseVariables(code, message, data, requestEntity, project, timestamp);
			return evaluator.evaluate(config, variables, project == null ? null : project.getCode(), expressionCache);
		} catch (Throwable e) {
			logger.error("项目[{}]响应格式表达式执行失败，回退默认格式", project == null ? "" : project.getCode(), e);
			return fallback().buildResult(requestEntity, code, message, data);
		}
	}

	@Override
	public Object buildException(RequestEntity requestEntity, Throwable throwable) {
		if (throwable instanceof org.ssssssss.script.exception.MagicScriptAssertException) {
			org.ssssssss.script.exception.MagicScriptAssertException assertException =
					(org.ssssssss.script.exception.MagicScriptAssertException) throwable;
			return buildResult(requestEntity, assertException.getCode(), assertException.getMessage());
		}
		ProjectContext project = resolveProject(requestEntity);
		ProjectResponseConfig config = resolveConfig(project);
		int errorCode = config != null && config.getErrorCode() != null ? config.getErrorCode() : Constants.RESPONSE_CODE_EXCEPTION;
		logger.error("项目[{}]接口执行异常", project == null ? "" : project.getCode(), throwable);
		return buildResult(requestEntity, errorCode, "系统内部出现错误", null);
	}

	private ProjectContext resolveProject(RequestEntity requestEntity) {
		if (requestEntity == null) {
			return null;
		}
		if (requestEntity.getProject() != null) {
			return requestEntity.getProject();
		}
		String projectCode = requestEntity.getProjectCode();
		if (StringUtils.isBlank(projectCode)) {
			return null;
		}
		ProjectProvider provider = projectProviderProvider.getIfAvailable();
		return provider == null ? null : provider.getProject(projectCode);
	}

	private ProjectResponseConfig resolveConfig(ProjectContext project) {
		if (project instanceof ProjectInfo) {
			return ((ProjectInfo) project).getResponseConfig();
		}
		return null;
	}

	private ResultProvider fallback() {
		MagicAPIProperties properties = propertiesProvider.getIfAvailable();
		return new DefaultResultProvider(properties == null ? null : properties.getResponse());
	}
}

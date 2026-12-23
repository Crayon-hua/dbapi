package com.smartj.dbapi.core.web;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.CollectionUtils;
import org.springframework.util.LinkedCaseInsensitiveMap;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.config.WebSocketSessionManager;
import com.smartj.dbapi.core.context.CookieContext;
import com.smartj.dbapi.core.context.RequestContext;
import com.smartj.dbapi.core.context.RequestEntity;
import com.smartj.dbapi.core.context.SessionContext;
import com.smartj.dbapi.core.exception.ValidateException;
import com.smartj.dbapi.core.interceptor.RequestInterceptor;
import com.smartj.dbapi.core.interceptor.ResultProvider;
import com.smartj.dbapi.core.logging.MagicLoggerContext;
import com.smartj.dbapi.core.model.*;
import com.smartj.dbapi.core.service.impl.RequestMagicDynamicRegistry;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.core.servlet.MagicHttpServletResponse;
import com.smartj.dbapi.modules.servlet.ResponseModule;
import com.smartj.dbapi.utils.PatternUtils;
import com.smartj.dbapi.utils.ScriptManager;
import org.ssssssss.script.MagicScriptContext;
import org.ssssssss.script.MagicScriptDebugContext;
import org.ssssssss.script.exception.MagicScriptAssertException;
import org.ssssssss.script.exception.MagicScriptException;
import org.ssssssss.script.functions.ObjectConvertExtension;
import org.ssssssss.script.parsing.Span;
import org.ssssssss.script.parsing.ast.literal.BooleanLiteral;
import org.ssssssss.script.reflection.JavaInvoker;

import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static org.springframework.http.HttpHeaders.*;
import static com.smartj.dbapi.core.config.Constants.*;
import static com.smartj.dbapi.core.config.MessageType.EXCEPTION;

/**
 * API 执行器：HTTP 与 MCP 共用的请求执行链路。
 */
public class ApiExecutor extends MagicController {

	private static final Logger logger = LoggerFactory.getLogger(ApiExecutor.class);

	public static final String ATTR_RESULT_RAW = "MAGIC_RESULT_RAW";

	public static final String ATTR_THROW_EXCEPTION = "MAGIC_THROW_EXCEPTION";

	private static final Map<String, Object> EMPTY_MAP = new HashMap<>();
	private static final List<String> DEFAULT_ALLOW_READ_RESPONSE_HEADERS = Arrays.asList(
			ACCESS_CONTROL_ALLOW_CREDENTIALS, ACCESS_CONTROL_ALLOW_HEADERS, ACCESS_CONTROL_ALLOW_METHODS, ACCESS_CONTROL_ALLOW_METHODS,
			CONTENT_TYPE, DATE, SERVER, SET_COOKIE, CONNECTION, CONTENT_LENGTH, CONTENT_ENCODING, TRANSFER_ENCODING, VARY);
	private static final List<Path> EMPTY_PATHS = Collections.emptyList();

	private final ResultProvider resultProvider;

	private final RequestMagicDynamicRegistry requestMagicDynamicRegistry;

	public ApiExecutor(MagicConfiguration configuration, RequestMagicDynamicRegistry requestMagicDynamicRegistry) {
		super(configuration);
		this.requestMagicDynamicRegistry = requestMagicDynamicRegistry;
		this.resultProvider = configuration.getResultProvider();
	}

	public Object invoke(MagicHttpServletRequest request, MagicHttpServletResponse response,
						 Map<String, Object> pathVariables, Map<String, Object> defaultHeaders,
						 Map<String, Object> parameters) throws Throwable {
		String clientId;
		Map<String, Object> headers = new LinkedCaseInsensitiveMap<>();
		if (defaultHeaders != null) {
			headers.putAll(defaultHeaders);
		}
		boolean requestedFromTest = configuration.isEnableWeb() && (clientId = request.getHeader(HEADER_REQUEST_CLIENT_ID)) != null && request.getHeader(HEADER_REQUEST_SCRIPT_ID) != null;
		RequestEntity requestEntity = RequestEntity.create()
				.info(requestMagicDynamicRegistry.getApiInfoFromRequest(request))
				.request(request)
				.response(response)
				.requestedFromTest(requestedFromTest)
				.pathVariables(pathVariables == null ? new HashMap<>() : new HashMap<>(pathVariables))
				.parameters(parameters == null ? new HashMap<>() : parameters);
		requestEntity.setHeaders(headers);
		return execute(requestEntity);
	}

	/**
	 * 执行已构建好的请求实体（HTTP / MCP 共用）。
	 */
	public Object execute(RequestEntity requestEntity) throws Throwable {
		ApiInfo info = requestEntity.getApiInfo();
		if (info == null) {
			MagicHttpServletRequest request = requestEntity.getRequest();
			logger.error("{}找不到对应接口", request == null ? "" : request.getRequestURI());
			return afterCompletion(requestEntity, buildResult(requestEntity, API_NOT_FOUND, "接口不存在"));
		}
		MagicHttpServletRequest request = requestEntity.getRequest();
		MagicHttpServletResponse response = requestEntity.getResponse();
		if (requestEntity.getProject() == null && StringUtils.isNotBlank(info.getProjectCode()) && configuration.getProjectProvider() != null) {
			com.smartj.dbapi.ext.context.ProjectContext project = configuration.getProjectProvider().getProject(info.getProjectCode());
			if (project != null) {
				requestEntity.project(project);
			}
		}
		if (requestEntity.getPrincipal() == null && request != null) {
			Object rawRequest = request.getRequest();
			if (rawRequest instanceof jakarta.servlet.http.HttpServletRequest) {
				jakarta.servlet.http.HttpServletRequest servletRequest = (jakarta.servlet.http.HttpServletRequest) rawRequest;
				for (com.smartj.dbapi.ext.context.PrincipalResolver resolver : configuration.getPrincipalResolvers()) {
					try {
						com.smartj.dbapi.ext.context.Principal principal = resolver.resolve(servletRequest);
						if (principal != null) {
							requestEntity.principal(principal);
							break;
						}
					} catch (Exception e) {
						logger.warn("解析登录主体失败：{}", e.getMessage());
					}
				}
			}
		}
		if (requestEntity.getHeaders() == null) {
			requestEntity.setHeaders(new LinkedCaseInsensitiveMap<>());
		}
		if (requestEntity.getParameters() == null) {
			requestEntity.parameters(new HashMap<>());
		}
		if (requestEntity.getPathVariables() == null) {
			requestEntity.pathVariables(new HashMap<>());
		}
		Map<String, Object> parameters = requestEntity.getParameters();
		Map<String, Object> headers = requestEntity.getHeaders();
		List<Path> paths = new ArrayList<>(info.getPaths());
		if (info.getGroupId() != null && MagicConfiguration.getMagicResourceService() != null) {
			List<Group> groups = MagicConfiguration.getMagicResourceService().getGroupsByFileId(info.getId());
			if (groups != null) {
				groups.stream()
						.flatMap(it -> it.getPaths().stream())
						.filter(it -> !paths.contains(it))
						.forEach(paths::add);
			}
		}
		Object bodyValue;
		try {
			bodyValue = readRequestBody(request);
		} catch (Exception e) {
			logger.debug("读取RequestBody失败", e);
			bodyValue = null;
		}
		if (requestEntity.getRequestBody() == null && bodyValue != null) {
			requestEntity.setRequestBody(bodyValue);
		}
		bodyValue = requestEntity.getRequestBody();
		String scriptName = MagicConfiguration.getMagicResourceService() != null
				? MagicConfiguration.getMagicResourceService().getScriptName(info) : info.getName();
		MagicScriptContext context = createMagicScriptContext(scriptName, requestEntity);
		requestEntity.setMagicScriptContext(context);
		try {
			// 注入项目/主体上下文变量
			if (requestEntity.getProject() != null) {
				context.set("project", requestEntity.getProject());
			}
			if (requestEntity.getPrincipal() != null) {
				context.set("principal", requestEntity.getPrincipal());
			}
			boolean disabledUnknownParameter = CONST_STRING_TRUE.equalsIgnoreCase(info.getOptionValue(Options.DISABLED_UNKNOWN_PARAMETER));
			// 验证参数
			doValidate(scriptName, "参数", info.getParameters(), parameters, PARAMETER_INVALID, disabledUnknownParameter);

			Object wrap = requestEntity.getApiInfo().getOptionValue(Options.WRAP_REQUEST_PARAMETERS.getValue());
			if (wrap != null && StringUtils.isNotBlank(wrap.toString())) {
				context.set(wrap.toString(), parameters);
			}
			String defaultDataSourceValue = info.getOptionValue(Options.DEFAULT_DATA_SOURCE.getValue());
			if (defaultDataSourceValue == null && requestEntity.getProject() != null
					&& StringUtils.isNotBlank(requestEntity.getProject().getDefaultDataSourceKey())) {
				defaultDataSourceValue = requestEntity.getProject().getDefaultDataSourceKey();
			}
			if (defaultDataSourceValue != null) {
				context.set(Options.DEFAULT_DATA_SOURCE.getValue(), defaultDataSourceValue);
			}
			context.putMapIntoContext(parameters);
			// 验证 path
			doValidate(scriptName, "path", paths, requestEntity.getPathVariables(), PATH_VARIABLE_INVALID, disabledUnknownParameter);
			context.putMapIntoContext(requestEntity.getPathVariables());
			// 设置 cookie 变量
			context.set(VAR_NAME_COOKIE, new CookieContext(request));
			// 验证 header
			doValidate(scriptName, "header", info.getHeaders(), headers, HEADER_INVALID, disabledUnknownParameter);
			// 设置 header 变量
			context.set(VAR_NAME_HEADER, headers);
			// 设置 session 变量
			context.set(VAR_NAME_SESSION, new SessionContext(request.getSession()));
			// 设置 path 变量
			context.set(VAR_NAME_PATH_VARIABLE, requestEntity.getPathVariables());
			// 设置 body 变量
			if (bodyValue != null) {
				context.set(VAR_NAME_REQUEST_BODY, bodyValue);
			}
			BaseDefinition requestBody = info.getRequestBodyDefinition();
			if (requestBody != null && !CONST_STRING_TRUE.equalsIgnoreCase(info.getOptionValue(Options.DISABLED_VALIDATE_REQUEST_BODY)) && !CollectionUtils.isEmpty(requestBody.getChildren())) {
				requestBody.setName(StringUtils.defaultIfBlank(requestBody.getName(), "root"));
				Map<String, Object> bodyParameters = new HashMap<>();
				bodyParameters.put(requestBody.getName(), bodyValue);
				doValidate(scriptName, VAR_NAME_REQUEST_BODY, Collections.singletonList(requestBody), bodyParameters, BODY_INVALID, disabledUnknownParameter);
			}
		} catch (ValidateException e) {
			if (Boolean.TRUE.equals(requestEntity.getAttribute(ATTR_THROW_EXCEPTION))) {
				afterCompletion(requestEntity, null, e);
				throw e;
			}
			return afterCompletion(requestEntity, resultProvider.buildResult(requestEntity, RESPONSE_CODE_INVALID, e.getMessage()));
		} catch (Throwable root) {
			return processException(requestEntity, root);
		}
		RequestContext.setRequestEntity(requestEntity);
		Object value;
		// 执行前置拦截器
		if ((value = doPreHandle(requestEntity)) != null) {
			return afterCompletion(requestEntity, value);
		}
		if (requestEntity.isRequestedFromTest()) {
			DebugRequest debugRequest = requestEntity.getDebugRequest();
			String sessionAndScriptId = debugRequest.getRequestedClientId() + debugRequest.getRequestedScriptId();
			String clientId = debugRequest.getRequestedClientId();
			try {
				if (context instanceof MagicScriptDebugContext) {
					WebSocketSessionManager.addMagicScriptContext(sessionAndScriptId, (MagicScriptDebugContext) context);
				}
				MagicLoggerContext.SESSION.set(clientId);
				return invokeRequest(requestEntity);
			} finally {
				MagicLoggerContext.remove();
				WebSocketSessionManager.removeMagicScriptContext(sessionAndScriptId);
			}
		} else {
			return invokeRequest(requestEntity);
		}
	}

	private Object buildResult(RequestEntity requestEntity, JsonCode code, Object data) {
		return resultProvider.buildResult(requestEntity, code.getCode(), code.getMessage(), data);
	}

	private void removeUnknownKey(Map<String, Object> src, List<? extends BaseDefinition> definitions) {
		if (!src.isEmpty()) {
			Map<String, Object> newMap = new HashMap<>(definitions.size());
			for (BaseDefinition definition : definitions) {
				newMap.put(definition.getName(), src.get(definition.getName()));
			}
			src.clear();
			src.putAll(newMap);
		}
	}

	private boolean doValidateBody(String comment, BaseDefinition parameter, Map<String, Object> parameters, JsonCode jsonCode, Class<?> target) {
		if (!parameter.isRequired() && parameters.isEmpty()) {
			return true;
		}
		if (parameter.isRequired() && !BooleanLiteral.isTrue(parameters.get(parameter.getName()))) {
			throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]为必填项", comment, parameter.getName())));
		}
		Object value = parameters.get(parameter.getName());
		if (value != null && !target.isAssignableFrom(value.getClass())) {
			throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]数据类型错误", comment, parameter.getName())));
		}
		return false;
	}

	private Map<String, Object> doValidate(String scriptName, String comment, List<? extends BaseDefinition> validateParameters, Map<String, Object> parameters, JsonCode jsonCode, boolean disabledUnknownParameter) {
		parameters = parameters != null ? parameters : EMPTY_MAP;
		if (CollectionUtils.isEmpty(validateParameters)) {
			return parameters;
		}
		if (disabledUnknownParameter) {
			removeUnknownKey(parameters, validateParameters);
		}
		for (BaseDefinition parameter : validateParameters) {
			if (parameter.getDataType() == DataType.Any) {
				continue;
			}
			if (DataType.Object == parameter.getDataType()) {
				if (doValidateBody(comment, parameter, parameters, jsonCode, Map.class)) {
					continue;
				}
				doValidate(scriptName, VAR_NAME_REQUEST_BODY, parameter.getChildren(), (Map) parameters.get(parameter.getName()), jsonCode, disabledUnknownParameter);
			} else if (DataType.Array == parameter.getDataType()) {
				if (doValidateBody(comment, parameter, parameters, jsonCode, List.class)) {
					continue;
				}
				List<Object> list = (List) parameters.get(parameter.getName());
				if (list != null) {
					List<Map<String, Object>> newList = list.stream().map(it -> doValidate(scriptName, VAR_NAME_REQUEST_BODY, parameter.getChildren(), new HashMap<String, Object>() {{
						put(Constants.EMPTY, it);
					}}, jsonCode, disabledUnknownParameter)).collect(Collectors.toList());
					for (int i = 0, size = newList.size(); i < size; i++) {
						list.set(i, newList.get(i).get(Constants.EMPTY));
					}
				}
			} else if (StringUtils.isNotBlank(parameter.getName()) || parameters.containsKey(parameter.getName())) {
				boolean isFile = parameter.getDataType() == DataType.MultipartFile || parameter.getDataType() == DataType.MultipartFiles;
				String requestValue = StringUtils.defaultIfBlank(Objects.toString(parameters.get(parameter.getName()), Constants.EMPTY), Objects.toString(parameter.getDefaultValue(), Constants.EMPTY));
				if (StringUtils.isBlank(requestValue) && !isFile) {
					if (!parameter.isRequired()) {
						continue;
					}
					throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]为必填项", comment, parameter.getName())));
				}
				try {
					Object value = convertValue(parameter.getDataType(), parameter.getName(), requestValue);
					if (isFile && parameter.isRequired()) {
						if (value == null || (parameter.getDataType() == DataType.MultipartFiles && ((List<?>) value).isEmpty())) {
							throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]为必填项", comment, parameter.getName())));
						}
					}
					if (VALIDATE_TYPE_PATTERN.equals(parameter.getValidateType())) {
						String expression = parameter.getExpression();
						if (StringUtils.isNotBlank(expression) && !PatternUtils.match(Objects.toString(value, Constants.EMPTY), expression)) {
							throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]不满足正则表达式", comment, parameter.getName())));
						}
					}
					parameters.put(parameter.getName(), value);
				} catch (ValidateException ve) {
					throw ve;
				} catch (Exception e) {
					throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]不合法", comment, parameter.getName())));
				}
			}
		}
		List<BaseDefinition> validates = validateParameters.stream().filter(it -> VALIDATE_TYPE_EXPRESSION.equals(it.getValidateType()) && StringUtils.isNotBlank(it.getExpression())).collect(Collectors.toList());
		for (BaseDefinition parameter : validates) {
			MagicScriptContext context = new MagicScriptContext();
			context.putMapIntoContext(parameters);
			Object value = parameters.get(parameter.getName());
			if (value != null) {
				context.setScriptName(scriptName);
				context.set(EXPRESSION_DEFAULT_VAR_NAME, value);
				if (!BooleanLiteral.isTrue(ScriptManager.executeExpression(parameter.getExpression(), context))) {
					throw new ValidateException(jsonCode, StringUtils.defaultIfBlank(parameter.getError(), String.format("%s[%s]不满足表达式", comment, parameter.getName())));
				}
			}
		}
		return parameters;
	}

	private Object convertValue(DataType dataType, String name, String value) {
		if (dataType == null) {
			return value;
		}
		try {
			if (dataType.isNumber()) {
				BigDecimal decimal = ObjectConvertExtension.asDecimal(value, null);
				if (decimal == null) {
					throw new IllegalArgumentException();
				}
				return dataType.getInvoker().invoke0(decimal, null, EMPTY_OBJECT_ARRAY);
			} else {
				JavaInvoker<Method> invoker = dataType.getInvoker();
				if (invoker != null) {
					List<Object> params = new ArrayList<>();
					if (dataType.isNeedName()) {
						params.add(name);
					}
					if (dataType.isNeedValue()) {
						params.add(value);
					}
					return invoker.invoke0(null, null, params.toArray());
				}
			}
			return value;
		} catch (Throwable throwable) {
			throw new IllegalArgumentException(throwable);
		}
	}

	private Object invokeRequest(RequestEntity requestEntity) throws Throwable {
		try {
			MagicScriptContext context = requestEntity.getMagicScriptContext();
			Object result = ScriptManager.executeScript(requestEntity.getApiInfo().getScript(), context);
			Object value = result;
			if ((value = doPostHandle(requestEntity, value)) != null) {
				return afterCompletion(requestEntity, value);
			}
			return afterCompletion(requestEntity, response(requestEntity, result));
		} catch (Throwable root) {
			return processException(requestEntity, root);
		} finally {
			RequestContext.remove();
		}
	}

	private Object processException(RequestEntity requestEntity, Throwable root) throws Throwable {
		MagicScriptException se = null;
		Throwable parent = root;
		do {
			if (parent instanceof MagicScriptAssertException) {
				MagicScriptAssertException sae = (MagicScriptAssertException) parent;
				if (Boolean.TRUE.equals(requestEntity.getAttribute(ATTR_THROW_EXCEPTION))) {
					afterCompletion(requestEntity, null, root);
					throw root;
				}
				return afterCompletion(requestEntity, resultProvider.buildResult(requestEntity, sae.getCode(), sae.getMessage()), root);
			}
			if (parent instanceof MagicScriptException) {
				se = (MagicScriptException) parent;
			}
		} while ((parent = parent.getCause()) != null);
		if (se != null && requestEntity.isRequestedFromTest()) {
			Span.Line line = se.getLine();
			WebSocketSessionManager.sendByClientId(requestEntity.getDebugRequest().getRequestedClientId(), EXCEPTION, Arrays.asList(
					requestEntity.getDebugRequest().getRequestedScriptId(),
					se.getSimpleMessage(),
					line == null ? null : Arrays.asList(line.getLineNumber(), line.getEndLineNumber(), line.getStartCol(), line.getEndCol())
			));
		}
		if (configuration.isThrowException()) {
			afterCompletion(requestEntity, null, root);
			throw root;
		}
		MagicHttpServletRequest request = requestEntity.getRequest();
		logger.error("接口{}请求出错", request == null ? "" : request.getRequestURI(), root);
		if (Boolean.TRUE.equals(requestEntity.getAttribute(ATTR_THROW_EXCEPTION))) {
			afterCompletion(requestEntity, null, root);
			throw root;
		}
		return afterCompletion(requestEntity, resultProvider.buildException(requestEntity, root), root);
	}

	private Object readRequestBody(MagicHttpServletRequest request) throws IOException {
		if (request == null) {
			return null;
		}
		if (configuration.getHttpMessageConverters() != null && request.getContentType() != null) {
			MediaType mediaType = MediaType.valueOf(request.getContentType());
			Class clazz = Object.class;
			try {
				for (HttpMessageConverter<?> converter : configuration.getHttpMessageConverters()) {
					if (converter.canRead(clazz, mediaType)) {
						return converter.read(clazz, request.getHttpInputMessage());
					}
				}
			} catch (HttpMessageNotReadableException ignored) {
				return null;
			}
		}
		return null;
	}

	private MagicScriptContext createMagicScriptContext(String scriptName, RequestEntity requestEntity) {
		DebugRequest debugRequest = requestEntity.getDebugRequest();
		List<Integer> breakpoints = debugRequest == null ? Collections.emptyList() : debugRequest.getRequestedBreakpoints();
		MagicScriptContext context;
		if (requestEntity.isRequestedFromDebug() && !breakpoints.isEmpty()) {
			context = debugRequest.createMagicScriptContext(configuration.getDebugTimeout());
		} else {
			context = new MagicScriptContext();
		}
		context.setScriptName(scriptName);
		return context;
	}

	private Object response(RequestEntity requestEntity, Object value) {
		if (Boolean.TRUE.equals(requestEntity.getAttribute(ATTR_RESULT_RAW))) {
			return value;
		}
		if (value instanceof ResponseEntity) {
			return value;
		} else if (value instanceof ResponseModule.NullValue) {
			return null;
		}
		return resultProvider.buildResult(requestEntity, value);
	}

	private Object doPostHandle(RequestEntity requestEntity, Object value) throws Exception {
		for (RequestInterceptor requestInterceptor : configuration.getRequestInterceptors()) {
			Object target = requestInterceptor.postHandle(requestEntity, value);
			if (target != null) {
				return afterCompletion(requestEntity, target);
			}
		}
		return null;
	}

	private Object afterCompletion(RequestEntity requestEntity, Object returnValue) {
		return afterCompletion(requestEntity, returnValue, null);
	}

	private Object afterCompletion(RequestEntity requestEntity, Object returnValue, Throwable throwable) {
		for (RequestInterceptor requestInterceptor : configuration.getRequestInterceptors()) {
			try {
				requestInterceptor.afterCompletion(requestEntity, returnValue, throwable);
			} catch (Exception e) {
				logger.warn("执行afterCompletion出现出错", e);
			}
		}
		Set<String> exposeHeaders = new HashSet<>(16);
		if (returnValue instanceof ResponseEntity) {
			exposeHeaders.addAll(((ResponseEntity<?>) returnValue).getHeaders().asMultiValueMap().keySet());
		}
		MagicHttpServletResponse response = requestEntity.getResponse();
		if (requestEntity.isRequestedFromTest() && response != null) {
			exposeHeaders.addAll(response.getHeaderNames());
			exposeHeaders.addAll(DEFAULT_ALLOW_READ_RESPONSE_HEADERS);
		}
		if (!exposeHeaders.isEmpty() && response != null) {
			response.setHeader(ACCESS_CONTROL_EXPOSE_HEADERS, String.join(",", exposeHeaders));
		}
		return returnValue;
	}

	private Object doPreHandle(RequestEntity requestEntity) throws Exception {
		for (RequestInterceptor requestInterceptor : configuration.getRequestInterceptors()) {
			Object value = requestInterceptor.preHandle(requestEntity);
			if (value != null) {
				return value;
			}
		}
		return null;
	}
}

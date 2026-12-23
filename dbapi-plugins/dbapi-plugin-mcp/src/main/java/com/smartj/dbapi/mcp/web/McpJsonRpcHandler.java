package com.smartj.dbapi.mcp.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.core.model.ApiInfo;
import com.smartj.dbapi.core.model.BaseDefinition;
import com.smartj.dbapi.ext.context.Principal;
import com.smartj.dbapi.ext.context.PrincipalResolver;
import com.smartj.dbapi.mcp.config.MagicMcpConfig;
import com.smartj.dbapi.mcp.model.McpCaller;
import com.smartj.dbapi.mcp.model.McpTool;
import com.smartj.dbapi.mcp.service.McpInvoker;
import com.smartj.dbapi.mcp.service.McpToolRegistry;
import com.smartj.dbapi.utils.JsonUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class McpJsonRpcHandler {

	private static final Logger logger = LoggerFactory.getLogger(McpJsonRpcHandler.class);

	private static final ObjectMapper JSON = new ObjectMapper();

	private static final List<String> SUPPORTED_PROTOCOL_VERSIONS = Arrays.asList("2025-06-18", "2025-03-26", "2024-11-05");

	private static final MediaType JSON_MEDIA_TYPE = MediaType.parseMediaType("application/json;charset=UTF-8");

	private final MagicMcpConfig config;

	private final McpToolRegistry registry;

	private final McpInvoker invoker;

	private final ObjectProvider<MagicConfiguration> configurationProvider;

	private final ObjectProvider<MagicAPIProperties> propertiesProvider;

	private final Map<String, SessionState> sessions = new java.util.concurrent.ConcurrentHashMap<>();

	private static final int MAX_SESSIONS = 10000;

	private static class SessionState {

		private final String projectCode;

		private volatile long lastAccessAt;

		private SessionState(String projectCode, long lastAccessAt) {
			this.projectCode = projectCode;
			this.lastAccessAt = lastAccessAt;
		}
	}

	public McpJsonRpcHandler(MagicMcpConfig config, McpToolRegistry registry, McpInvoker invoker,
							 ObjectProvider<MagicConfiguration> configurationProvider,
							 ObjectProvider<MagicAPIProperties> propertiesProvider) {
		this.config = config;
		this.registry = registry;
		this.invoker = invoker;
		this.configurationProvider = configurationProvider;
		this.propertiesProvider = propertiesProvider;
	}

	public ResponseEntity<?> handle(HttpServletRequest request, String projectCode) {
		CallerContext callerContext = resolveCaller(request);
		cleanupExpiredSessions();
		String headerSessionId = request == null ? null : StringUtils.trimToNull(request.getHeader("Mcp-Session-Id"));
		if (headerSessionId != null) {
			SessionState state = sessions.get(headerSessionId);
			if (state == null || isExpired(state)) {
				sessions.remove(headerSessionId);
				return json(errorResponse(null, -32000, "Session not found or expired"), null, HttpStatus.NOT_FOUND);
			}
			state.lastAccessAt = System.currentTimeMillis();
		}
		String body;
		try {
			byte[] bytes = readBody(request);
			if (bytes == null) {
				return json(errorResponse(null, -32700, "Request body too large"), null, HttpStatus.PAYLOAD_TOO_LARGE);
			}
			body = new String(bytes, StandardCharsets.UTF_8);
		} catch (Exception e) {
			return json(errorResponse(null, -32700, "Parse error: " + e.getMessage()), null);
		}
		Object parsed;
		try {
			parsed = JSON.readValue(body, Object.class);
		} catch (Exception e) {
			return json(errorResponse(null, -32700, "Parse error"), null);
		}
		RpcContext rpcContext = new RpcContext(projectCode, request, callerContext, headerSessionId);
		if (parsed instanceof List) {
			List<?> batch = (List<?>) parsed;
			if (batch.isEmpty()) {
				return json(errorResponse(null, -32600, "Invalid Request"), null);
			}
			int maxBatchSize = config.getMaxBatchSize();
			if (maxBatchSize > 0 && batch.size() > maxBatchSize) {
				return json(errorResponse(null, -32600, "Batch too large"), null, HttpStatus.BAD_REQUEST);
			}
			List<Object> responses = new ArrayList<>();
			for (Object item : batch) {
				if (item instanceof Map) {
					@SuppressWarnings("unchecked")
					Map<String, Object> response = process((Map<String, Object>) item, rpcContext);
					if (response != null) {
						responses.add(response);
					}
				} else {
					responses.add(errorResponse(null, -32600, "Invalid Request"));
				}
			}
			if (responses.isEmpty()) {
				return accepted();
			}
			return json(responses, rpcContext.sessionId);
		}
		if (!(parsed instanceof Map)) {
			return json(errorResponse(null, -32600, "Invalid Request"), null);
		}
		@SuppressWarnings("unchecked")
		Map<String, Object> rpc = (Map<String, Object>) parsed;
		Map<String, Object> response = process(rpc, rpcContext);
		if (response == null) {
			return accepted();
		}
		return json(response, rpcContext.sessionId);
	}

	private Map<String, Object> process(Map<String, Object> rpc, RpcContext context) {
		Object id = rpc.get("id");
		boolean hasId = rpc.containsKey("id");
		Object jsonrpc = rpc.get("jsonrpc");
		if (jsonrpc != null && !"2.0".equals(String.valueOf(jsonrpc))) {
			return hasId ? errorResponse(id, -32600, "Invalid Request") : null;
		}
		Object methodValue = rpc.get("method");
		if (!(methodValue instanceof String) || StringUtils.isBlank((String) methodValue)) {
			return hasId ? errorResponse(id, -32600, "Invalid Request") : null;
		}
		String method = (String) methodValue;
		Map<String, Object> params = new LinkedHashMap<>();
		Object paramsValue = rpc.get("params");
		if (paramsValue instanceof Map) {
			@SuppressWarnings("unchecked")
			Map<String, Object> cast = (Map<String, Object>) paramsValue;
			params.putAll(cast);
		}
		if (!hasId) {
			return null;
		}
		try {
			switch (method) {
				case "initialize":
					if (StringUtils.isNotBlank(context.sessionId)) {
						sessions.remove(context.sessionId);
					}
					context.sessionId = createSession(context.projectCode);
					return successResponse(id, initializeResult(params));
				case "ping":
					return successResponse(id, new LinkedHashMap<>());
				case "tools/list":
					return successResponse(id, toolsListResult(context));
				case "tools/call":
					return toolsCall(id, params, context);
				default:
					return errorResponse(id, -32601, "Method not found: " + method);
			}
		} catch (Exception e) {
			logger.warn("处理MCP请求[{}]失败", method, e);
			return errorResponse(id, -32603, "Internal error: " + errorMessage(e));
		}
	}

	private Map<String, Object> initializeResult(Map<String, Object> params) {
		String requested = params.get("protocolVersion") == null ? null : String.valueOf(params.get("protocolVersion"));
		String protocolVersion = SUPPORTED_PROTOCOL_VERSIONS.contains(requested) ? requested : "2025-03-26";
		Map<String, Object> capabilities = new LinkedHashMap<>();
		Map<String, Object> toolsCapability = new LinkedHashMap<>();
		toolsCapability.put("listChanged", true);
		capabilities.put("tools", toolsCapability);
		Map<String, Object> serverInfo = new LinkedHashMap<>();
		serverInfo.put("name", StringUtils.defaultIfBlank(config.getServerName(), "dbapi"));
		serverInfo.put("version", serverVersion());
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("protocolVersion", protocolVersion);
		result.put("capabilities", capabilities);
		result.put("serverInfo", serverInfo);
		if (StringUtils.isNotBlank(config.getInstructions())) {
			result.put("instructions", config.getInstructions());
		}
		return result;
	}

	private String serverVersion() {
		if (StringUtils.isNotBlank(config.getServerVersion())) {
			return config.getServerVersion();
		}
		MagicAPIProperties properties = propertiesProvider.getIfAvailable();
		if (properties != null && StringUtils.isNotBlank(properties.getVersion())) {
			return properties.getVersion();
		}
		return "2.2.2";
	}

	private Map<String, Object> toolsListResult(RpcContext context) {
		List<Map<String, Object>> tools = new ArrayList<>();
		for (McpTool tool : registry.tools(context.projectCode)) {
			if (!registry.isVisible(tool, context.caller)) {
				continue;
			}
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("name", tool.getName());
			item.put("description", tool.getDescription());
			item.put("inputSchema", tool.getInputSchema());
			if (tool.getOutputSchema() != null) {
				item.put("outputSchema", tool.getOutputSchema());
			}
			tools.add(item);
		}
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("tools", tools);
		return result;
	}

	private Map<String, Object> toolsCall(Object id, Map<String, Object> params, RpcContext context) {
		Object nameValue = params.get("name");
		if (!(nameValue instanceof String) || StringUtils.isBlank((String) nameValue)) {
			return errorResponse(id, -32602, "Invalid params: name is required");
		}
		String name = (String) nameValue;
		Map<String, Object> arguments = new LinkedHashMap<>();
		Object argumentsValue = params.get("arguments");
		if (argumentsValue != null) {
			if (!(argumentsValue instanceof Map)) {
				return errorResponse(id, -32602, "Invalid params: arguments must be an object");
			}
			@SuppressWarnings("unchecked")
			Map<Object, Object> rawArguments = (Map<Object, Object>) argumentsValue;
			for (Map.Entry<Object, Object> entry : rawArguments.entrySet()) {
				arguments.put(String.valueOf(entry.getKey()), entry.getValue());
			}
		}
		McpTool tool = registry.findTool(context.projectCode, name);
		if (tool == null || !registry.isVisible(tool, context.caller)) {
			return successResponse(id, callToolError("工具不存在或无权访问：" + name));
		}
		try {
			Object result = invoker.invoke(context.projectCode, tool, arguments, context.caller, context.request);
			return successResponse(id, callToolSuccess(result));
		} catch (Throwable e) {
			logger.warn("调用MCP工具[{}]失败: {}", name, e.getMessage());
			return successResponse(id, callToolError(errorMessage(e)));
		}
	}

	private Map<String, Object> callToolSuccess(Object result) {
		Object payload = result;
		if (payload instanceof ResponseEntity) {
			payload = ((ResponseEntity<?>) payload).getBody();
		}
		String text = JsonUtils.toJsonStringWithoutLog(payload);
		Map<String, Object> callResult = new LinkedHashMap<>();
		callResult.put("content", Collections.singletonList(textContent(text)));
		if (payload instanceof Map) {
			callResult.put("structuredContent", payload);
		}
		callResult.put("isError", false);
		return callResult;
	}

	private Map<String, Object> callToolError(String message) {
		Map<String, Object> callResult = new LinkedHashMap<>();
		callResult.put("content", Collections.singletonList(textContent(StringUtils.defaultIfBlank(message, "工具调用失败"))));
		callResult.put("isError", true);
		return callResult;
	}

	private Map<String, Object> textContent(String text) {
		Map<String, Object> content = new LinkedHashMap<>();
		content.put("type", "text");
		content.put("text", text);
		return content;
	}

	private CallerContext resolveCaller(HttpServletRequest request) {
		MagicConfiguration configuration = configurationProvider.getIfAvailable();
		if (configuration == null || request == null) {
			return new CallerContext(null, null);
		}
		MagicUser magicUser = resolveMagicUser(configuration, request);
		if (magicUser != null) {
			request.setAttribute(Constants.ATTRIBUTE_MAGIC_USER, magicUser);
		}
		Principal principal = resolvePrincipal(configuration, request, magicUser);
		return new CallerContext(magicUser, principal);
	}

	private MagicUser resolveMagicUser(MagicConfiguration configuration, HttpServletRequest request) {
		String token = request.getHeader(Constants.MAGIC_TOKEN_HEADER);
		if (StringUtils.isBlank(token)) {
			String authorization = request.getHeader("Authorization");
			if (StringUtils.isNotBlank(authorization)) {
				token = authorization.trim();
				if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
					token = token.substring(7).trim();
				}
			}
		}
		if (StringUtils.isBlank(token)) {
			return null;
		}
		try {
			return configuration.getAuthorizationInterceptor().getUserByToken(token);
		} catch (Exception e) {
			return null;
		}
	}

	private Principal resolvePrincipal(MagicConfiguration configuration, HttpServletRequest request, MagicUser magicUser) {
		if (configuration.getPrincipalResolvers() != null) {
			for (PrincipalResolver resolver : configuration.getPrincipalResolvers()) {
				try {
					Principal principal = resolver.resolve(request);
					if (principal != null) {
						return principal;
					}
				} catch (Exception e) {
					logger.warn("解析MCP登录主体失败: {}", e.getMessage());
				}
			}
		}
		if (magicUser != null) {
			Principal principal = new Principal();
			principal.setUserId(magicUser.getId());
			principal.setUsername(magicUser.getUsername());
			return principal;
		}
		return null;
	}

	private String errorMessage(Throwable throwable) {
		Throwable current = throwable;
		while (current != null) {
			if (StringUtils.isNotBlank(current.getMessage())) {
				return current.getMessage();
			}
			current = current.getCause();
		}
		return throwable == null ? "未知错误" : throwable.getClass().getSimpleName();
	}

	private byte[] readBody(HttpServletRequest request) throws Exception {
		if (request == null) {
			return new byte[0];
		}
		long maxRequestSize = config.getMaxRequestSize();
		if (maxRequestSize > 0 && request.getContentLengthLong() > maxRequestSize) {
			return null;
		}
		if (maxRequestSize <= 0 || maxRequestSize >= Integer.MAX_VALUE) {
			return request.getInputStream().readAllBytes();
		}
		int limit = (int) maxRequestSize;
		byte[] bytes = request.getInputStream().readNBytes(limit + 1);
		if (bytes.length > limit) {
			return null;
		}
		return bytes;
	}

	private String createSession(String projectCode) {
		if (sessions.size() >= MAX_SESSIONS) {
			cleanupExpiredSessions();
			if (sessions.size() >= MAX_SESSIONS) {
				evictOldestSession();
			}
		}
		String sessionId = UUID.randomUUID().toString();
		sessions.put(sessionId, new SessionState(projectCode, System.currentTimeMillis()));
		return sessionId;
	}

	private void evictOldestSession() {
		String oldestId = null;
		long oldestTime = Long.MAX_VALUE;
		for (Map.Entry<String, SessionState> entry : sessions.entrySet()) {
			if (entry.getValue().lastAccessAt < oldestTime) {
				oldestTime = entry.getValue().lastAccessAt;
				oldestId = entry.getKey();
			}
		}
		if (oldestId != null) {
			sessions.remove(oldestId);
		}
	}

	private void cleanupExpiredSessions() {
		if (sessions.isEmpty()) {
			return;
		}
		long timeout = config.getSessionTimeout();
		if (timeout <= 0) {
			return;
		}
		sessions.entrySet().removeIf(entry -> isExpired(entry.getValue()));
	}

	private boolean isExpired(SessionState state) {
		long timeout = config.getSessionTimeout();
		if (timeout <= 0) {
			return false;
		}
		return System.currentTimeMillis() - state.lastAccessAt > timeout * 1000L;
	}

	private Map<String, Object> successResponse(Object id, Object result) {
		Map<String, Object> response = new LinkedHashMap<>();
		response.put("jsonrpc", "2.0");
		response.put("id", id);
		response.put("result", result);
		return response;
	}

	private Map<String, Object> errorResponse(Object id, int code, String message) {
		Map<String, Object> error = new LinkedHashMap<>();
		error.put("code", code);
		error.put("message", message);
		Map<String, Object> response = new LinkedHashMap<>();
		response.put("jsonrpc", "2.0");
		response.put("id", id);
		response.put("error", error);
		return response;
	}

	private ResponseEntity<?> json(Object payload, String sessionId) {
		return json(payload, sessionId, HttpStatus.OK);
	}

	private ResponseEntity<?> json(Object payload, String sessionId, HttpStatus status) {
		String body = JsonUtils.toJsonStringWithoutLog(payload);
		ResponseEntity.BodyBuilder builder = ResponseEntity.status(status).contentType(JSON_MEDIA_TYPE);
		if (StringUtils.isNotBlank(sessionId)) {
			builder.header("Mcp-Session-Id", sessionId);
		}
		return builder.body(body);
	}

	private ResponseEntity<?> accepted() {
		return ResponseEntity.status(HttpStatus.ACCEPTED).build();
	}

	private static class CallerContext {

		private final MagicUser magicUser;

		private final Principal principal;

		private CallerContext(MagicUser magicUser, Principal principal) {
			this.magicUser = magicUser;
			this.principal = principal;
		}
	}

	private static class RpcContext {

		private final String projectCode;

		private final HttpServletRequest request;

		private final McpCaller caller;

		private String sessionId;

		private RpcContext(String projectCode, HttpServletRequest request, CallerContext callerContext, String sessionId) {
			this.projectCode = projectCode;
			this.request = request;
			this.caller = new McpCaller(callerContext.magicUser, callerContext.principal);
			this.sessionId = sessionId;
		}
	}
}

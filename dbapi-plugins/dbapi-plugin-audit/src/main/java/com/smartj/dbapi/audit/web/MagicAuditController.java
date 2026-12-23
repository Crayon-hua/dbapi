package com.smartj.dbapi.audit.web;

import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import com.smartj.dbapi.ext.audit.AuditEvent;
import com.smartj.dbapi.audit.recorder.AuditRecorder;
import com.smartj.dbapi.audit.service.AuditQueryService;
import com.smartj.dbapi.audit.support.AuditActorUtils;
import com.smartj.dbapi.audit.support.AuditConstants;
import com.smartj.dbapi.audit.support.AuditSqlUtils;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.interceptor.Authorization;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.core.web.MagicController;
import com.smartj.dbapi.core.web.MagicExceptionHandler;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 审计日志查询与导出接口。
 */
public class MagicAuditController extends MagicController implements MagicExceptionHandler {

	private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	private final AuditQueryService queryService;

	private final AuditRecorder recorder;

	public MagicAuditController(MagicConfiguration configuration, AuditQueryService queryService, AuditRecorder recorder) {
		super(configuration);
		this.queryService = queryService;
		this.recorder = recorder;
	}

	@GetMapping("/audit/page")
	@ResponseBody
	public JsonBean<Map<String, Object>> page(@RequestParam(value = "projectCode", required = false) String projectCode,
											  @RequestParam(value = "startTime", required = false) String startTime,
											  @RequestParam(value = "endTime", required = false) String endTime,
											  @RequestParam(value = "actor", required = false) String actor,
											  @RequestParam(value = "category", required = false) String category,
											  @RequestParam(value = "status", required = false) String status,
											  @RequestParam(value = "keyword", required = false) String keyword,
											  @RequestParam(value = "current", required = false, defaultValue = "1") Integer current,
											  @RequestParam(value = "size", required = false, defaultValue = "20") Integer size,
											  MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		long start = System.currentTimeMillis();
		try {
			Map<String, Object> result = queryService.page(projectCode, parseTime(startTime), parseTime(endTime),
					actor, category, status, keyword, current == null ? 1 : current, size == null ? 20 : size);
			recordSelf(request, "QUERY", "audit.page", AuditConstants.STATUS_SUCCESS, null, start);
			return new JsonBean<>(result);
		} catch (RuntimeException e) {
			recordSelf(request, "QUERY", "audit.page", AuditConstants.STATUS_FAIL, e.getMessage(), start);
			throw e;
		}
	}

	@GetMapping("/audit/detail")
	@ResponseBody
	public JsonBean<Map<String, Object>> detail(@RequestParam(value = "id", required = false) String id,
												MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		long start = System.currentTimeMillis();
		try {
			if (StringUtils.isBlank(id)) {
				throw new InvalidArgumentException(new JsonCode(-1, "审计记录ID不能为空"));
			}
			Map<String, Object> detail = queryService.detail(id);
			if (detail == null) {
				throw new InvalidArgumentException(new JsonCode(-1, "审计记录不存在"));
			}
			recordSelf(request, "QUERY", "audit.detail", AuditConstants.STATUS_SUCCESS, null, start);
			return new JsonBean<>(detail);
		} catch (RuntimeException e) {
			recordSelf(request, "QUERY", "audit.detail", AuditConstants.STATUS_FAIL, e.getMessage(), start);
			throw e;
		}
	}

	@PostMapping("/audit/export")
	@ResponseBody
	public ResponseEntity<byte[]> export(@RequestParam(value = "projectCode", required = false) String projectCode,
										 @RequestParam(value = "startTime", required = false) String startTime,
										 @RequestParam(value = "endTime", required = false) String endTime,
										 @RequestParam(value = "actor", required = false) String actor,
										 @RequestParam(value = "category", required = false) String category,
										 @RequestParam(value = "status", required = false) String status,
										 @RequestParam(value = "keyword", required = false) String keyword,
										 @RequestParam(value = "format", required = false, defaultValue = "csv") String format,
										 @RequestParam(value = "limit", required = false, defaultValue = "10000") Integer limit,
										 MagicHttpServletRequest request) {
		checkPermission(request, Authorization.DOWNLOAD);
		long start = System.currentTimeMillis();
		try {
			List<Map<String, Object>> records = queryService.listForExport(projectCode, parseTime(startTime),
					parseTime(endTime), actor, category, status, keyword, limit == null ? 10000 : limit);
			boolean excel = "xls".equalsIgnoreCase(format) || "excel".equalsIgnoreCase(format);
			byte[] body = excel ? queryService.exportExcel(records) : queryService.exportCsv(records);
			String filename = "audit-" + System.currentTimeMillis() + (excel ? ".xls" : ".csv");
			recordSelf(request, "EXPORT", "audit.export", AuditConstants.STATUS_SUCCESS, null, start);
			return ResponseEntity.ok()
					.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
					.contentType(MediaType.parseMediaType(excel
							? "application/vnd.ms-excel;charset=UTF-8" : "text/csv;charset=UTF-8"))
					.body(body);
		} catch (RuntimeException e) {
			recordSelf(request, "EXPORT", "audit.export", AuditConstants.STATUS_FAIL, e.getMessage(), start);
			throw e;
		}
	}

	private void recordSelf(MagicHttpServletRequest request, String operation, String action,
							String status, String errorMessage, long startTime) {
		if (!recorder.isEnabled()) {
			return;
		}
		try {
			AuditEvent event = new AuditEvent();
			event.setId(UUID.randomUUID().toString().replace("-", ""));
			event.setTraceId(UUID.randomUUID().toString().replace("-", ""));
			event.setCategory(AuditConstants.CATEGORY_WORKBENCH);
			event.setOperation(operation);
			event.setSource(AuditConstants.SOURCE_WORKBENCH);
			event.setMethod(request == null ? null : request.getMethod());
			event.setPath(request == null ? null : request.getRequestURI());
			event.setClientIp(AuditSqlUtils.clientIp(request));
			AuditActorUtils.applyActor(event, request);
			event.setDurationMs(Math.max(0L, System.currentTimeMillis() - startTime));
			event.setStatus(status);
			event.setErrorMessage(errorMessage);
			event.setDetailJson("{\"action\":\"" + action + "\"}");
			recorder.record(event);
		} catch (Throwable ignored) {
		}
	}

	private void checkPermission(MagicHttpServletRequest request, Authorization authorization) {
		if (request == null) {
			return;
		}
		MagicUser magicUser = (MagicUser) request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
		isTrue(configuration.getAuthorizationInterceptor().allowVisit(magicUser, request, authorization), PERMISSION_INVALID);
	}

	private Long parseTime(String value) {
		if (StringUtils.isBlank(value)) {
			return null;
		}
		String text = value.trim();
		try {
			return Long.parseLong(text);
		} catch (NumberFormatException ignored) {
		}
		try {
			if (text.length() <= 10) {
				return LocalDate.parse(text, DATE_FORMATTER).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
			}
			String normalized = text.replace('T', ' ');
			if (normalized.length() > 19) {
				normalized = normalized.substring(0, 19);
			}
			return LocalDateTime.parse(normalized, DATE_TIME_FORMATTER)
					.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
		} catch (Exception e) {
			throw new InvalidArgumentException(new JsonCode(-1, "时间格式不正确：" + value + "，支持毫秒时间戳或 yyyy-MM-dd HH:mm:ss"));
		}
	}
}

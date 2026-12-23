package com.smartj.dbapi.project.web;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import com.smartj.dbapi.core.config.Constants;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.context.MagicUser;
import com.smartj.dbapi.core.interceptor.Authorization;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.core.servlet.MagicHttpServletRequest;
import com.smartj.dbapi.core.web.MagicController;
import com.smartj.dbapi.core.web.MagicExceptionHandler;
import com.smartj.dbapi.project.model.ProjectInfo;
import com.smartj.dbapi.project.model.ProjectResponsePreviewRequest;
import com.smartj.dbapi.project.service.ProjectService;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public class MagicProjectController extends MagicController implements MagicExceptionHandler {

	private final ProjectService projectService;

	public MagicProjectController(MagicConfiguration configuration, ProjectService projectService) {
		super(configuration);
		this.projectService = projectService;
	}

	@GetMapping("/project/list")
	@ResponseBody
	public JsonBean<List<ProjectInfo>> list(MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		return new JsonBean<>(projectService.list());
	}

	@GetMapping("/project/detail")
	@ResponseBody
	public JsonBean<ProjectInfo> detail(@RequestParam(value = "id", required = false) String id,
										@RequestParam(value = "code", required = false) String code,
										MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		return new JsonBean<>(projectService.detail(id, code));
	}

	@PostMapping("/project/save")
	@ResponseBody
	public JsonBean<ProjectInfo> save(@RequestBody ProjectInfo project, MagicHttpServletRequest request) {
		checkPermission(request, Authorization.SAVE);
		return new JsonBean<>(projectService.save(project));
	}

	@PostMapping("/project/delete")
	@ResponseBody
	public JsonBean<Boolean> delete(@RequestParam(value = "id", required = false) String id,
									@RequestParam(value = "code", required = false) String code,
									@RequestBody(required = false) Map<String, Object> body,
									MagicHttpServletRequest request) {
		checkPermission(request, Authorization.DELETE);
		if (body != null) {
			if (StringUtils.isBlank(id)) {
				id = Objects.toString(body.get("id"), null);
			}
			if (StringUtils.isBlank(code)) {
				code = Objects.toString(body.get("code"), null);
			}
		}
		return new JsonBean<>(projectService.delete(id, code));
	}

	@PostMapping("/project/response/preview")
	@ResponseBody
	public JsonBean<Map<String, Object>> preview(@RequestBody ProjectResponsePreviewRequest previewRequest, MagicHttpServletRequest request) {
		checkPermission(request, Authorization.SAVE);
		return new JsonBean<>(projectService.preview(previewRequest));
	}

	@GetMapping("/project/response/template")
	@ResponseBody
	public JsonBean<Map<String, Object>> responseTemplate(MagicHttpServletRequest request) {
		checkPermission(request, Authorization.VIEW);
		return new JsonBean<>(projectService.responseTemplate());
	}

	private void checkPermission(MagicHttpServletRequest request, Authorization authorization) {
		if (request == null) {
			return;
		}
		MagicUser magicUser = (MagicUser) request.getAttribute(Constants.ATTRIBUTE_MAGIC_USER);
		isTrue(configuration.getAuthorizationInterceptor().allowVisit(magicUser, request, authorization), PERMISSION_INVALID);
	}
}

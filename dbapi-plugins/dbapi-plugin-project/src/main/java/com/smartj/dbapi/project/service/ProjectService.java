package com.smartj.dbapi.project.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.model.Group;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.model.TreeNode;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.project.model.ProjectInfo;
import com.smartj.dbapi.project.model.ProjectResponseConfig;
import com.smartj.dbapi.project.model.ProjectResponsePreviewRequest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 项目管理服务
 */
public class ProjectService implements JsonCodeConstants {

	private static final String GROUP_ID = "project:0";

	private final MagicResourceService magicResourceService;

	private final ProjectResponseEvaluator evaluator = new ProjectResponseEvaluator();

	private final ProjectExpressionCache expressionCache = new ProjectExpressionCache();

	public ProjectService(MagicResourceService magicResourceService) {
		this.magicResourceService = magicResourceService;
	}

	public List<ProjectInfo> list() {
		return magicResourceService.<ProjectInfo>listFiles(GROUP_ID).stream()
				.map(ProjectInfo.class::cast)
				.sorted(Comparator.comparing(it -> StringUtils.defaultString(it.getName())))
				.toList();
	}

	public ProjectInfo find(String id, String code) {
		ProjectInfo info = null;
		if (StringUtils.isNotBlank(id)) {
			MagicEntity entity = magicResourceService.file(id);
			if (entity instanceof ProjectInfo) {
				info = (ProjectInfo) entity;
			}
		}
		if (info == null && StringUtils.isNotBlank(code)) {
			info = magicResourceService.<ProjectInfo>listFiles(GROUP_ID).stream()
					.filter(it -> Objects.equals(StringUtils.trimToEmpty(it.getPath()), StringUtils.trim(code)))
					.findFirst()
					.orElse(null);
		}
		return info;
	}

	public ProjectInfo detail(String id, String code) {
		ProjectInfo info = find(id, code);
		notNull(info, new JsonCode(-1, "项目不存在"));
		return info;
	}

	public ProjectInfo save(ProjectInfo project) {
		notNull(project, new JsonCode(-1, "项目信息不能为空"));
		String previousCode = null;
		if (project.getId() != null) {
			MagicEntity existing = magicResourceService.file(project.getId());
			if (existing == null) {
				throw new com.smartj.dbapi.core.exception.InvalidArgumentException(new JsonCode(-1, "项目不存在"));
			}
			if (!(existing instanceof ProjectInfo)) {
				throw new com.smartj.dbapi.core.exception.InvalidArgumentException(new JsonCode(-1, "资源类型不匹配，禁止跨类型覆盖"));
			}
			previousCode = StringUtils.trimToEmpty(((ProjectInfo) existing).getPath());
		}
		if (StringUtils.isBlank(project.getGroupId())) {
			project.setGroupId(GROUP_ID);
		}
		if (project.getStatus() == null) {
			project.setStatus(1);
		}
		boolean saved = magicResourceService.saveFile(project);
		isTrue(saved, new JsonCode(-1, "保存失败"));
		String currentCode = StringUtils.trimToEmpty(project.getPath());
		if (previousCode != null && !previousCode.equals(currentCode)) {
			expressionCache.invalidate(previousCode);
		}
		expressionCache.invalidate(currentCode);
		return project;
	}

	public boolean delete(String id, String code) {
		ProjectInfo project = find(id, code);
		notNull(project, new JsonCode(-1, "项目不存在"));
		final String projectCode = StringUtils.trimToEmpty(project.getPath());
		List<String> referenced = new ArrayList<>();
		if (StringUtils.isNotBlank(projectCode)) {
			for (MagicEntity entity : allResources()) {
				if (projectCode.equals(StringUtils.trimToEmpty(entity.getProjectCode()))) {
					referenced.add(StringUtils.defaultIfBlank(entity.getName(), entity.getId()));
				}
			}
		}
		isTrue(referenced.isEmpty(), new JsonCode(-1, "项目[" + project.getName() + "]下存在资源[" + String.join(",", referenced) + "]，无法删除"));
		boolean deleted = magicResourceService.delete(project.getId());
		if (deleted) {
			expressionCache.invalidate(projectCode);
		}
		return deleted;
	}

	private List<MagicEntity> allResources() {
		List<MagicEntity> result = new ArrayList<>();
		Map<String, TreeNode<Group>> tree = magicResourceService.tree();
		if (tree == null) {
			return result;
		}
		for (Map.Entry<String, TreeNode<Group>> entry : tree.entrySet()) {
			if ("project".equals(entry.getKey()) || entry.getValue() == null) {
				continue;
			}
			for (Group group : entry.getValue().flat()) {
				if (group == null || StringUtils.isBlank(group.getId())) {
					continue;
				}
				try {
					result.addAll(magicResourceService.listFiles(group.getId()));
				} catch (Exception ignored) {
				}
			}
		}
		return result;
	}

	public Map<String, Object> preview(ProjectResponsePreviewRequest request) {
		notNull(request, new JsonCode(-1, "预览请求不能为空"));
		notNull(request.getResponseConfig(), new JsonCode(-1, "响应格式配置不能为空"));
		ProjectResponseConfig config = request.getResponseConfig();
		Map<String, Object> sample = request.getSample();
		int code = 1;
		String message = "success";
		Object data = null;
		boolean isPage = false;
		if (sample != null) {
			code = parseCode(sample.get("code"), code);
			message = Objects.toString(sample.get("message"), message);
			data = sample.get("data");
			isPage = Boolean.parseBoolean(Objects.toString(sample.get("isPage"), "false"));
		}
		ProjectInfo project = StringUtils.isBlank(request.getProjectCode()) ? null : find(null, request.getProjectCode());
		Map<String, Object> result = new LinkedHashMap<>();
		try {
			Object evaluated = evaluator.preview(config, code, message, data, isPage, project, expressionCache);
			result.put("success", true);
			result.put("result", evaluated);
			result.put("error", null);
		} catch (Throwable e) {
			result.put("success", false);
			result.put("result", null);
			result.put("error", e.getMessage());
		}
		return result;
	}

	private int parseCode(Object value, int defaultValue) {
		if (value instanceof Number) {
			return ((Number) value).intValue();
		}
		if (value == null) {
			return defaultValue;
		}
		try {
			return Integer.parseInt(value.toString());
		} catch (Exception e) {
			return defaultValue;
		}
	}

	public Map<String, Object> responseTemplate() {
		Map<String, Object> result = new LinkedHashMap<>();
		List<Map<String, Object>> modes = new ArrayList<>();
		modes.add(entry("builtin", "默认结构（JsonBean）"));
		modes.add(entry("template", "模板字段映射"));
		modes.add(entry("script", "脚本表达式"));
		result.put("modes", modes);
		List<Map<String, Object>> variables = new ArrayList<>();
		variables.add(entry("code", "业务状态码"));
		variables.add(entry("message", "状态说明"));
		variables.add(entry("data", "业务数据（分页时为 PageResult）"));
		variables.add(entry("apiInfo", "接口信息"));
		variables.add(entry("request", "请求对象"));
		variables.add(entry("response", "响应对象"));
		variables.add(entry("timestamp", "当前时间戳（毫秒）"));
		variables.add(entry("requestTime", "请求开始时间"));
		variables.add(entry("executeTime", "执行耗时（毫秒）"));
		variables.add(entry("requestId", "请求ID"));
		variables.add(entry("project", "当前项目上下文"));
		variables.add(entry("pager", "分页信息：{total, rows}，仅分页结果可用"));
		result.put("variables", variables);
		Map<String, String> defaultTemplate = new LinkedHashMap<>();
		defaultTemplate.put("code", "code");
		defaultTemplate.put("message", "message");
		defaultTemplate.put("data", "data");
		defaultTemplate.put("timestamp", "timestamp");
		defaultTemplate.put("executeTime", "executeTime");
		defaultTemplate.put("success", "code == 1");
		result.put("defaultTemplate", defaultTemplate);
		Map<String, String> defaultPage = new LinkedHashMap<>();
		defaultPage.put("total", "data.total");
		defaultPage.put("rows", "data.list");
		result.put("defaultPageMapping", defaultPage);
		Map<String, String> defaultScript = new LinkedHashMap<>();
		defaultScript.put("code", "code");
		defaultScript.put("message", "message");
		defaultScript.put("data", "data");
		defaultScript.put("timestamp", "timestamp");
		result.put("defaultScript", "{\n  code: code,\n  message: message,\n  data: data,\n  timestamp: timestamp\n}");
		result.put("sample", sampleData(false));
		result.put("pageSample", sampleData(true));
		return result;
	}

	private Map<String, Object> sampleData(boolean isPage) {
		Map<String, Object> sample = new LinkedHashMap<>();
		sample.put("code", 1);
		sample.put("message", "success");
		if (isPage) {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("total", 100);
			List<Map<String, Object>> list = new ArrayList<>();
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("id", "1");
			row.put("name", "示例数据");
			list.add(row);
			Map<String, Object> pageResult = new LinkedHashMap<>();
			pageResult.put("total", data.get("total"));
			pageResult.put("list", list);
			sample.put("data", pageResult);
		} else {
			Map<String, Object> data = new LinkedHashMap<>();
			data.put("id", "1");
			data.put("name", "示例数据");
			sample.put("data", data);
		}
		sample.put("isPage", isPage);
		return sample;
	}

	private Map<String, Object> entry(String value, String label) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("value", value);
		map.put("label", label);
		return map;
	}
}

package com.smartj.dbapi.datascope.service;

import org.apache.commons.lang3.StringUtils;
import com.smartj.dbapi.core.config.JsonCodeConstants;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.datascope.model.DataPermissionInfo;
import com.smartj.dbapi.utils.JsonUtils;

import java.util.List;
import java.util.Objects;

/**
 * 数据权限策略资源存储（data-permission/ 目录）。
 */
public class DataPermissionMagicResourceStorage implements MagicResourceStorage<DataPermissionInfo>, JsonCodeConstants {

	public static final String FOLDER = "data-permission";

	public static final String ROOT_GROUP_ID = FOLDER + ":0";

	private static final List<String> SUBJECT_TYPES = List.of("all", "user", "role", "dept");

	private static final List<String> EFFECTS = List.of("allow", "deny");

	private static final List<String> COLUMN_ACTIONS = List.of("deny", "mask");

	private MagicResourceService magicResourceService;

	@Override
	public String folder() {
		return FOLDER;
	}

	@Override
	public String suffix() {
		return ".json";
	}

	@Override
	public Class<DataPermissionInfo> magicClass() {
		return DataPermissionInfo.class;
	}

	@Override
	public boolean requirePath() {
		return false;
	}

	@Override
	public boolean requiredScript() {
		return false;
	}

	@Override
	public boolean allowRoot() {
		return true;
	}

	@Override
	public String buildMappingKey(DataPermissionInfo entity) {
		return entity.getId() != null ? entity.getId() : entity.getName();
	}

	@Override
	public void validate(DataPermissionInfo entity) {
		notBlank(entity.getName(), NAME_REQUIRED);
		entity.setName(entity.getName().trim());
		DataPermissionInfo.Subject subject = entity.getSubject();
		notNull(subject, new JsonCode(-1, "策略主体不能为空"));
		String type = StringUtils.defaultIfBlank(subject.getType(), "all").trim().toLowerCase();
		isTrue(SUBJECT_TYPES.contains(type), new JsonCode(-1, "主体类型仅支持 all/user/role/dept"));
		subject.setType(type);
		if (!"all".equals(type)) {
			isTrue(subject.getValues() != null && subject.getValues().stream().anyMatch(StringUtils::isNotBlank),
					new JsonCode(-1, "主体类型为" + type + "时必须填写匹配值"));
		}
		isTrue(entity.getTables() != null && !entity.getTables().isEmpty(), new JsonCode(-1, "至少配置一条表规则"));
		for (DataPermissionInfo.TableRule rule : entity.getTables()) {
			notBlank(rule.getTable(), new JsonCode(-1, "表名不能为空"));
			rule.setTable(rule.getTable().trim());
			rule.setAliasMode(StringUtils.defaultIfBlank(rule.getAliasMode(), "all").trim().toLowerCase());
			String effect = StringUtils.defaultIfBlank(rule.getEffect(), "allow").trim().toLowerCase();
			isTrue(EFFECTS.contains(effect), new JsonCode(-1, "表规则 effect 仅支持 allow/deny"));
			rule.setEffect(effect);
			if (StringUtils.isNotBlank(rule.getRowFilter())) {
				rule.setRowFilter(rule.getRowFilter().trim());
				isTrue(!rule.getRowFilter().contains("${"), new JsonCode(-1, "rowFilter 禁止使用 ${} 拼接，请使用 #{} 占位符"));
			}
			if (rule.getColumns() != null) {
				for (DataPermissionInfo.ColumnRule column : rule.getColumns()) {
					notBlank(column.getColumn(), new JsonCode(-1, "列名不能为空"));
					column.setColumn(column.getColumn().trim());
					String action = StringUtils.defaultIfBlank(column.getAction(), "deny").trim().toLowerCase();
					isTrue(COLUMN_ACTIONS.contains(action), new JsonCode(-1, "列动作仅支持 deny/mask"));
					column.setAction(action);
					if ("mask".equals(action)) {
						notBlank(column.getMaskRule(), new JsonCode(-1, "脱敏规则不能为空"));
						column.setMaskRule(column.getMaskRule().trim().toLowerCase());
					}
				}
			}
		}
		if (entity.getPriority() == null) {
			entity.setPriority(100);
		}
		if (entity.getEnabled() == null) {
			entity.setEnabled(true);
		}
		checkNameUnique(entity);
	}

	private void checkNameUnique(DataPermissionInfo entity) {
		if (magicResourceService == null) {
			return;
		}
		List<DataPermissionInfo> policies;
		try {
			policies = magicResourceService.listFiles(ROOT_GROUP_ID);
		} catch (Exception e) {
			return;
		}
		boolean conflict = policies.stream()
				.filter(it -> entity.getId() == null || !Objects.equals(it.getId(), entity.getId()))
				.anyMatch(it -> Objects.equals(StringUtils.trimToEmpty(it.getName()), StringUtils.trimToEmpty(entity.getName())));
		isTrue(!conflict, new JsonCode(-1, "策略名称已存在，请更换后重试"));
	}

	@Override
	public void setMagicResourceService(MagicResourceService magicResourceService) {
		this.magicResourceService = magicResourceService;
	}

	@Override
	public DataPermissionInfo read(byte[] bytes) {
		return JsonUtils.readValue(bytes, DataPermissionInfo.class);
	}

	@Override
	public byte[] write(com.smartj.dbapi.core.model.MagicEntity entity) {
		return JsonUtils.toJsonBytes(entity.copy());
	}
}

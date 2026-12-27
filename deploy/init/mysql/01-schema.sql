-- ============================================================
-- dbapi 数据库初始化脚本（MySQL / MariaDB）
-- 包含：资源存储表、项目信息表、历史版本备份表、审计日志表及索引
-- 所有语句均支持重复执行
-- ============================================================

-- ------------------------------------------------------------
-- 1. 资源存储表（对应 dbapi.resource.table-name，默认 dbapi_api_file）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `dbapi_api_file` (
    `file_path`    varchar(512) NOT NULL,
    `file_content` mediumtext,
    PRIMARY KEY (`file_path`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'dbapi 资源存储表';

-- ------------------------------------------------------------
-- 2. 项目信息表（项目管理、接口分组选择项目时使用）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `dbapi_project` (
    `id`                      varchar(64)   NOT NULL COMMENT '项目ID',
    `name`                    varchar(128)  NOT NULL COMMENT '项目名称',
    `path`                    varchar(64)   NOT NULL COMMENT '项目编码（URL 安全，唯一，创建后不可修改）',
    `base_path`               varchar(255)  NOT NULL COMMENT '路由前缀，默认 /p/{path}',
    `default_data_source_key` varchar(128)  DEFAULT NULL COMMENT '项目默认数据源 key',
    `data_source_keys`        text COMMENT '项目可用数据源 key 列表（JSON 数组）',
    `status`                  int           NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 禁用',
    `response_config`         text COMMENT '项目统一响应格式配置（JSON）',
    `description`             varchar(1024) DEFAULT NULL COMMENT '备注',
    `create_time`             bigint        DEFAULT NULL COMMENT '创建时间（毫秒）',
    `create_by`               varchar(64)   DEFAULT NULL COMMENT '创建人',
    `update_time`             bigint        DEFAULT NULL COMMENT '更新时间（毫秒）',
    `update_by`               varchar(64)   DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_path` (`path`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'dbapi 项目信息表';

-- ------------------------------------------------------------
-- 3. 历史版本备份表（开启 dbapi.backup.enable 时使用）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `dbapi_backup_record` (
    `id`          varchar(32) NOT NULL COMMENT '原对象ID',
    `create_date` bigint      NOT NULL COMMENT '备份时间',
    `tag`         varchar(32) DEFAULT NULL COMMENT '标签',
    `type`        varchar(32) DEFAULT NULL COMMENT '类型',
    `name`        varchar(64) DEFAULT NULL COMMENT '原名称',
    `content`     blob COMMENT '备份内容',
    `create_by`   varchar(64) DEFAULT NULL COMMENT '操作人',
    PRIMARY KEY (`id`, `create_date`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'dbapi 资源历史版本备份表';

-- ------------------------------------------------------------
-- 4. 审计日志表（开启 dbapi.audit.enable 时使用）
--    其他数据库适配：text 可改为 clob/nvarchar(max)，
--    bigint 保持，varchar 长度按字符集确认
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `dbapi_audit_log` (
    `id`              varchar(64)  NOT NULL,
    `trace_id`        varchar(64)  DEFAULT NULL,
    `project_code`    varchar(64)  DEFAULT NULL,
    `category`        varchar(32)  NOT NULL,
    `operation`       varchar(32)  NOT NULL,
    `actor_id`        varchar(64)  DEFAULT NULL,
    `actor_name`      varchar(128) DEFAULT NULL,
    `client_ip`       varchar(64)  DEFAULT NULL,
    `source`          varchar(32)  DEFAULT NULL,
    `method`          varchar(16)  DEFAULT NULL,
    `path`            varchar(512) DEFAULT NULL,
    `api_id`          varchar(64)  DEFAULT NULL,
    `api_name`        varchar(128) DEFAULT NULL,
    `datasource_key`  varchar(128) DEFAULT NULL,
    `sql_text`        text,
    `sql_fingerprint` varchar(64)  DEFAULT NULL,
    `tables`          varchar(512) DEFAULT NULL,
    `params_json`     text,
    `affected_rows`   bigint       DEFAULT NULL,
    `duration_ms`     bigint       DEFAULT NULL,
    `status`          varchar(16)  NOT NULL,
    `error_message`   varchar(1024) DEFAULT NULL,
    `detail_json`     text,
    `event_time`      bigint       NOT NULL,
    `prev_hash`       varchar(64)  DEFAULT NULL,
    `event_hash`      varchar(64)  DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_audit_time` (`event_time`),
    KEY `idx_audit_project` (`project_code`, `event_time`),
    KEY `idx_audit_actor` (`actor_id`, `event_time`),
    KEY `idx_audit_api` (`api_id`, `event_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'dbapi 审计日志表';

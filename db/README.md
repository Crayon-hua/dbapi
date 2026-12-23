> 0.7.x版本之后仅需要一张表两个字段，建表语句如下：
```sql
CREATE TABLE `magic_api_file_v2` (
  `file_path` varchar(512) NOT NULL,
  `file_content` mediumtext,
  PRIMARY KEY (`file_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
```
### 备份表建表语句
```sql
CREATE TABLE `magic_backup_record_v2` (
  `id` varchar(32) NOT NULL COMMENT '原对象ID',
  `create_date` bigint(13) NOT NULL COMMENT '备份时间',
  `tag` varchar(32) DEFAULT NULL COMMENT '标签',
  `type` varchar(32) DEFAULT NULL COMMENT '类型',
  `name` varchar(64) DEFAULT NULL COMMENT '原名称',
  `content` blob COMMENT '备份内容',
  `create_by` varchar(64) DEFAULT NULL COMMENT '操作人',
  PRIMARY KEY (`id`,`create_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
```

### 审计日志表建表语句

MySQL / MariaDB 建表脚本见 `magic_audit_log.sql`（与文档一致的通用字段定义）。其他数据库适配说明：

- **达梦 DM / 人大金仓 Kingbase / 神通**：将 `text` 调整为 `clob`（或 `varchar(4000)`），`bigint` 保持；索引语法使用 `CREATE INDEX idx_audit_time ON magic_audit_log(event_time);`。
- **PostgreSQL / openGauss**：`text`、`bigint`、`varchar` 可直接使用；主键与索引语句与脚本一致。
- **Oracle**：`text` 调整为 `clob`，`varchar` 需结合字符集确认长度（建议 `varchar2(n byte)`）；`CREATE INDEX` 语句一致。
- **SQL Server**：`text` 调整为 `nvarchar(max)`，`varchar` 可按需调整为 `nvarchar`；`bigint` 保持。
- 也可配置 `dbapi.audit.jdbc.auto-create=true` 由程序启动时按 MySQL 语法尝试自动建表（其他数据库建议手动执行上述脚本）。

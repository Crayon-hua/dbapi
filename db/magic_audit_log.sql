-- dbapi 审计日志表（MySQL / MariaDB）
CREATE TABLE IF NOT EXISTS magic_audit_log (
    id              varchar(64)  NOT NULL,
    trace_id        varchar(64)  DEFAULT NULL,
    project_code    varchar(64)  DEFAULT NULL,
    category        varchar(32)  NOT NULL,
    operation       varchar(32)  NOT NULL,
    actor_id        varchar(64)  DEFAULT NULL,
    actor_name      varchar(128) DEFAULT NULL,
    client_ip       varchar(64)  DEFAULT NULL,
    source          varchar(32)  DEFAULT NULL,
    method          varchar(16)  DEFAULT NULL,
    path            varchar(512) DEFAULT NULL,
    api_id          varchar(64)  DEFAULT NULL,
    api_name        varchar(128) DEFAULT NULL,
    datasource_key  varchar(128) DEFAULT NULL,
    sql_text        text,
    sql_fingerprint varchar(64)  DEFAULT NULL,
    tables          varchar(512) DEFAULT NULL,
    params_json     text,
    affected_rows   bigint       DEFAULT NULL,
    duration_ms     bigint       DEFAULT NULL,
    status          varchar(16)  NOT NULL,
    error_message   varchar(1024) DEFAULT NULL,
    detail_json     text,
    event_time      bigint       NOT NULL,
    prev_hash       varchar(64)  DEFAULT NULL,
    event_hash      varchar(64)  DEFAULT NULL,
    PRIMARY KEY (id)
);
CREATE INDEX idx_audit_time    ON magic_audit_log(event_time);
CREATE INDEX idx_audit_project ON magic_audit_log(project_code, event_time);
CREATE INDEX idx_audit_actor   ON magic_audit_log(actor_id, event_time);
CREATE INDEX idx_audit_api     ON magic_audit_log(api_id, event_time);

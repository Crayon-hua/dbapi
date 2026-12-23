package com.smartj.dbapi.ext.audit;

import java.io.Serializable;

/**
 * 审计事件。
 */
public class AuditEvent implements Serializable {

	private static final long serialVersionUID = 1L;

	private String id;
	private String traceId;
	private String projectCode;
	private String category;
	private String operation;
	private String actorId;
	private String actorName;
	private String clientIp;
	private String source;
	private String method;
	private String path;
	private String apiId;
	private String apiName;
	private String datasourceKey;
	private String sqlText;
	private String sqlFingerprint;
	private String tables;
	private String paramsJson;
	private Long affectedRows;
	private Long durationMs;
	private String status;
	private String errorMessage;
	private String detailJson;
	private Long eventTime;
	private String prevHash;
	private String eventHash;

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getTraceId() {
		return traceId;
	}

	public void setTraceId(String traceId) {
		this.traceId = traceId;
	}

	public String getProjectCode() {
		return projectCode;
	}

	public void setProjectCode(String projectCode) {
		this.projectCode = projectCode;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getOperation() {
		return operation;
	}

	public void setOperation(String operation) {
		this.operation = operation;
	}

	public String getActorId() {
		return actorId;
	}

	public void setActorId(String actorId) {
		this.actorId = actorId;
	}

	public String getActorName() {
		return actorName;
	}

	public void setActorName(String actorName) {
		this.actorName = actorName;
	}

	public String getClientIp() {
		return clientIp;
	}

	public void setClientIp(String clientIp) {
		this.clientIp = clientIp;
	}

	public String getSource() {
		return source;
	}

	public void setSource(String source) {
		this.source = source;
	}

	public String getMethod() {
		return method;
	}

	public void setMethod(String method) {
		this.method = method;
	}

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
	}

	public String getApiId() {
		return apiId;
	}

	public void setApiId(String apiId) {
		this.apiId = apiId;
	}

	public String getApiName() {
		return apiName;
	}

	public void setApiName(String apiName) {
		this.apiName = apiName;
	}

	public String getDatasourceKey() {
		return datasourceKey;
	}

	public void setDatasourceKey(String datasourceKey) {
		this.datasourceKey = datasourceKey;
	}

	public String getSqlText() {
		return sqlText;
	}

	public void setSqlText(String sqlText) {
		this.sqlText = sqlText;
	}

	public String getSqlFingerprint() {
		return sqlFingerprint;
	}

	public void setSqlFingerprint(String sqlFingerprint) {
		this.sqlFingerprint = sqlFingerprint;
	}

	public String getTables() {
		return tables;
	}

	public void setTables(String tables) {
		this.tables = tables;
	}

	public String getParamsJson() {
		return paramsJson;
	}

	public void setParamsJson(String paramsJson) {
		this.paramsJson = paramsJson;
	}

	public Long getAffectedRows() {
		return affectedRows;
	}

	public void setAffectedRows(Long affectedRows) {
		this.affectedRows = affectedRows;
	}

	public Long getDurationMs() {
		return durationMs;
	}

	public void setDurationMs(Long durationMs) {
		this.durationMs = durationMs;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public void setErrorMessage(String errorMessage) {
		this.errorMessage = errorMessage;
	}

	public String getDetailJson() {
		return detailJson;
	}

	public void setDetailJson(String detailJson) {
		this.detailJson = detailJson;
	}

	public Long getEventTime() {
		return eventTime;
	}

	public void setEventTime(Long eventTime) {
		this.eventTime = eventTime;
	}

	public String getPrevHash() {
		return prevHash;
	}

	public void setPrevHash(String prevHash) {
		this.prevHash = prevHash;
	}

	public String getEventHash() {
		return eventHash;
	}

	public void setEventHash(String eventHash) {
		this.eventHash = eventHash;
	}
}

package com.smartj.dbapi.audit.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditQueryServiceCsvTest {

	@Test
	void neutralizesCsvFormulaInjection() {
		AuditQueryService service = new AuditQueryService(null);
		Map<String, Object> record = new LinkedHashMap<>();
		record.put("id", "1");
		record.put("actorName", "=cmd|' /C calc'!A0");
		record.put("errorMessage", "-1");
		record.put("path", "a,b");

		byte[] bytes = service.exportCsv(List.of(record));
		String csv = new String(bytes, StandardCharsets.UTF_8);

		assertTrue(csv.contains("'=cmd"));
		assertTrue(csv.contains("'-1"));
		assertTrue(csv.contains("\"a,b\""));
	}
}

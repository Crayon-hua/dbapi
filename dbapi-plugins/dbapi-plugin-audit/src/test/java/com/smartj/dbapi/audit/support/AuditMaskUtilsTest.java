package com.smartj.dbapi.audit.support;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditMaskUtilsTest {

	@Test
	void masksSensitiveKeysInJson() {
		Map<String, Object> value = new LinkedHashMap<>();
		value.put("username", "alice");
		value.put("password", "secret-value");

		String json = AuditMaskUtils.toMaskedJson(value, List.of("password"));

		assertTrue(json.contains("***"));
		assertFalse(json.contains("secret-value"));
	}

	@Test
	void masksValuesBeyondMaxDepth() {
		Object value = "deep-secret";
		for (int i = 0; i < 10; i++) {
			Map<String, Object> wrapper = new LinkedHashMap<>();
			wrapper.put("nested", value);
			value = wrapper;
		}

		String json = AuditMaskUtils.toMaskedJson(value, List.of());

		assertFalse(json.contains("deep-secret"));
		assertTrue(json.contains("***"));
	}
}

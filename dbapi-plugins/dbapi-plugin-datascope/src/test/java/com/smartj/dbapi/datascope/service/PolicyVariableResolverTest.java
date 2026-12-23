package com.smartj.dbapi.datascope.service;

import com.smartj.dbapi.datascope.exception.DataScopeDeniedException;
import com.smartj.dbapi.ext.context.Principal;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PolicyVariableResolverTest {

	@Test
	void bindsCollectionAndScalarValuesAsParameters() {
		Principal principal = new Principal();
		principal.setUsername("alice");
		principal.setDeptIds(new LinkedHashSet<>(List.of("d1", "d2")));
		PolicyVariableResolver resolver = new PolicyVariableResolver();
		PolicyVariableResolver.VariableContext context = new PolicyVariableResolver.VariableContext(principal, null, null, null);

		PolicyVariableResolver.ResolvedFilter filter = resolver.resolve(
				"dept_id IN (#{principal.deptIds}) AND created_by = #{principal.username}", context);

		assertEquals("dept_id IN (?, ?) AND created_by = ?", filter.getSql());
		assertEquals(List.of("d1", "d2", "alice"), filter.getParameters());
	}

	@Test
	void rejectsStringInterpolationAndUnknownRoots() {
		PolicyVariableResolver resolver = new PolicyVariableResolver();
		PolicyVariableResolver.VariableContext context = new PolicyVariableResolver.VariableContext(
				Principal.system(), null, null, null);

		assertThrows(DataScopeDeniedException.class, () -> resolver.resolve("1 = 1 ${evil}", context));
		assertThrows(DataScopeDeniedException.class, () -> resolver.resolve("x = #{unknown.id}", context));
	}
}

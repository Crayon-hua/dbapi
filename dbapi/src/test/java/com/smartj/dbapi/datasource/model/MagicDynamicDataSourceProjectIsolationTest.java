package com.smartj.dbapi.datasource.model;

import com.smartj.dbapi.core.exception.MagicAPIException;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class MagicDynamicDataSourceProjectIsolationTest {

	@Test
	void resolvesProjectScopedDataSourceAndRejectsCrossProjectAccess() {
		MagicDynamicDataSource dataSource = new MagicDynamicDataSource();
		DataSource mock = mock(DataSource.class);
		dataSource.put(null, MagicDynamicDataSource.namespacedKey("p1", "db"), "p1db", mock, -1);
		dataSource.put(null, MagicDynamicDataSource.namespacedKey("p2", "db"), "p2db", mock, -1);

		assertEquals("p1db", dataSource.getDataSource("db", "p1").getName());
		assertEquals("p2db", dataSource.getDataSource("db", "p2").getName());

		assertThrows(MagicAPIException.class, () -> dataSource.getDataSource("p2::db", "p1"));
		assertThrows(MagicAPIException.class, () -> dataSource.getDataSource("db", "p1", List.of("other")));
		assertThrows(MagicAPIException.class, () -> dataSource.getDataSource("missing", "p1"));

		assertEquals("p1db", dataSource.getDataSource("db", "p1", List.of("db")).getName());
	}
}

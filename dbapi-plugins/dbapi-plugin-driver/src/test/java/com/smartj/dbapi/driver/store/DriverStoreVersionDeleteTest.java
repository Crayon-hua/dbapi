package com.smartj.dbapi.driver.store;

import com.smartj.dbapi.driver.DriverException;
import com.smartj.dbapi.driver.model.DriverInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DriverStoreVersionDeleteTest {

	@TempDir
	Path tempDir;

	@Test
	void deletesOnlyTargetVersionAndPrunesEmptyDirectories() throws IOException {
		Path root = tempDir.resolve("drivers");
		DriverStore store = new DriverStore(root);
		Path version1 = root.resolve("mysql").resolve("8.0.33");
		Path version2 = root.resolve("mysql").resolve("5.7.44");
		Files.createDirectories(version1);
		Files.createDirectories(version2);
		Files.writeString(version1.resolve("mysql.jar"), "v1");
		Files.writeString(version2.resolve("mysql.jar"), "v2");

		DriverInfo first = new DriverInfo();
		first.setDbType("mysql");
		first.setFilePath("mysql/8.0.33");
		store.deleteVersionFiles(first);

		assertFalse(Files.exists(version1));
		assertTrue(Files.exists(version2.resolve("mysql.jar")));

		DriverInfo second = new DriverInfo();
		second.setDbType("mysql");
		second.setFilePath("mysql/5.7.44");
		store.deleteVersionFiles(second);

		assertFalse(Files.exists(version2));
		assertFalse(Files.exists(root.resolve("mysql")));
	}

	@Test
	void rejectsPathTraversal() {
		DriverStore store = new DriverStore(tempDir.resolve("drivers"));
		assertThrows(DriverException.class, () -> store.resolveFilePath("../outside"));
	}
}

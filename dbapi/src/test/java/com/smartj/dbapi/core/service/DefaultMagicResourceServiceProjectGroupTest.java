package com.smartj.dbapi.core.service;

import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.Group;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.resource.FileResource;
import com.smartj.dbapi.core.resource.Resource;
import com.smartj.dbapi.core.service.impl.DefaultMagicResourceService;
import com.smartj.dbapi.core.servlet.MagicRequestContextHolder;
import com.smartj.dbapi.utils.WebUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DefaultMagicResourceServiceProjectGroupTest {

	@TempDir
	Path tempDir;

	private DefaultMagicResourceService service;

	@BeforeEach
	void setUp() {
		WebUtils.magicRequestContextHolder = mock(MagicRequestContextHolder.class);
		MagicResourceStorage<MagicEntity> storage = new MagicResourceStorage<>() {
			@Override
			public String folder() {
				return "api";
			}

			@Override
			public String suffix() {
				return ".ms";
			}

			@Override
			public Class<MagicEntity> magicClass() {
				return MagicEntity.class;
			}

			@Override
			public boolean requirePath() {
				return false;
			}

			@Override
			public String buildMappingKey(MagicEntity entity) {
				return entity.getName();
			}

			@Override
			public void setMagicResourceService(MagicResourceService magicResourceService) {
			}
		};
		Resource root = new FileResource(tempDir.toFile(), false, tempDir.toAbsolutePath().toString());
		service = new DefaultMagicResourceService(root, List.of(storage), mock(ApplicationEventPublisher.class));
		service.refresh();
	}

	@AfterEach
	void tearDown() {
		WebUtils.magicRequestContextHolder = null;
	}

	@Test
	void isolatesGroupsByProjectAndPropagatesProjectCode() throws Exception {
		Group defaultGroup = newGroup("common", "0", null);
		assertTrue(service.saveGroup(defaultGroup));
		assertTrue(Files.exists(tempDir.resolve("api/common/group.json")));

		Group p1Group = newGroup("common", "0", "p1");
		assertTrue(service.saveGroup(p1Group));
		assertEquals("p1", service.getGroup(p1Group.getId()).getProjectCode());
		assertTrue(Files.exists(tempDir.resolve("api/__projects__/p1/common/group.json")));

		Group p2Group = newGroup("common", "0", "p2");
		assertTrue(service.saveGroup(p2Group));
		assertEquals("p2", service.getGroup(p2Group.getId()).getProjectCode());
		assertTrue(Files.exists(tempDir.resolve("api/__projects__/p2/common/group.json")));
		assertNotEquals(p1Group.getId(), p2Group.getId());

		Group child = newGroup("sub", p1Group.getId(), null);
		assertTrue(service.saveGroup(child));
		assertEquals("p1", service.getGroup(child.getId()).getProjectCode());
		assertTrue(Files.exists(tempDir.resolve("api/__projects__/p1/common/sub/group.json")));

		MagicEntity entity = new MagicEntity();
		entity.setName("demo");
		entity.setScript("return 1;");
		entity.setGroupId(p1Group.getId());
		entity.setProjectCode("p2");
		assertTrue(service.saveFile(entity));
		assertEquals("p1", service.file(entity.getId()).getProjectCode());

		InvalidArgumentException groupMove = assertThrows(InvalidArgumentException.class, () -> service.move(child.getId(), p2Group.getId()));
		assertTrue(groupMove.getMessage().contains("禁止跨项目"));

		InvalidArgumentException fileMove = assertThrows(InvalidArgumentException.class, () -> service.move(entity.getId(), p2Group.getId()));
		assertTrue(fileMove.getMessage().contains("禁止跨项目"));

		assertFalse(Files.exists(tempDir.resolve("api/__projects__/p2/common/sub/group.json")));
	}

	private Group newGroup(String name, String parentId, String projectCode) {
		Group group = new Group();
		group.setName(name);
		group.setType("api");
		group.setParentId(parentId);
		group.setProjectCode(projectCode);
		return group;
	}
}

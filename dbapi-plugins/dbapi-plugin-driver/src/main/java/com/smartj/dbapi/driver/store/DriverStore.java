package com.smartj.dbapi.driver.store;

import com.smartj.dbapi.driver.DriverException;
import com.smartj.dbapi.driver.model.DriverInfo;
import com.smartj.dbapi.utils.JsonUtils;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Driver;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 驱动本地仓库：{root}/{dbType}/{version}/*.jar + meta.json
 */
public class DriverStore {

	private final Path root;

	public DriverStore(Path root) {
		this.root = root;
		try {
			Files.createDirectories(root);
		} catch (IOException e) {
			throw new DriverException("驱动仓库目录创建失败: " + root, e);
		}
	}

	public Path root() {
		return root;
	}

	public Path install(DriverInfo descriptor, String version, List<Path> jars) {
		if (jars == null || jars.isEmpty()) {
			throw new DriverException("驱动 jar 列表为空");
		}
		String ver = version == null || version.isBlank() ? "custom" : sanitize(version);
		Path dir = root.resolve(sanitize(descriptor.getDbType())).resolve(ver);
		try {
			Files.createDirectories(dir);
			List<String> names = new ArrayList<>();
			List<String> hashes = new ArrayList<>();
			for (Path jar : jars) {
				String name = jar.getFileName().toString();
				Path target = dir.resolve(name);
				if (!jar.toAbsolutePath().equals(target.toAbsolutePath())) {
					Files.copy(jar, target, StandardCopyOption.REPLACE_EXISTING);
				}
				names.add(name);
				hashes.add(MavenResolver.sha256Hex(target));
			}
			writeMeta(dir, descriptor, names, hashes);
			return dir;
		} catch (IOException e) {
			throw new DriverException("驱动安装失败: " + e.getMessage(), e);
		}
	}

	public Path resolveAndInstall(DriverInfo descriptor, MavenResolver resolver, String gav, String sha256, boolean withDependencies) {
		MavenResolver.Coord coord = MavenResolver.Coord.parse(gav);
		Path dir = root.resolve(sanitize(descriptor.getDbType())).resolve(sanitize(coord.version()));
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			throw new DriverException("目录创建失败", e);
		}
		Path main = dir.resolve(coord.artifactId() + "-" + coord.version() + ".jar");
		resolver.download(coord, main, sha256);
		List<Path> jars = new ArrayList<>();
		jars.add(main);
		if (withDependencies) {
			for (MavenResolver.Coord dep : resolver.directDependencies(coord)) {
				Path depJar = dir.resolve(dep.artifactId() + "-" + dep.version() + ".jar");
				try {
					resolver.download(dep, depJar, null);
					jars.add(depJar);
				} catch (DriverException ignored) {
					// 传递依赖下载失败时保留主 jar，后续可手动补传
				}
			}
		}
		return install(descriptor, coord.version(), jars);
	}

	public DriverRegistry.DriverHandle load(DriverInfo descriptor, Path installedDir, DriverRegistry driverRegistry) {
		List<Path> jars = listJars(installedDir);
		if (jars.isEmpty()) {
			throw new DriverException("驱动目录内无 jar: " + installedDir);
		}
		ChildFirstClassLoader loader = null;
		try {
			URL[] urls = new URL[jars.size()];
			for (int i = 0; i < jars.size(); i++) {
				urls[i] = jars.get(i).toUri().toURL();
			}
			loader = new ChildFirstClassLoader(urls, Thread.currentThread().getContextClassLoader());
			Class<?> clazz = Class.forName(descriptor.getDriverClass(), true, loader);
			Object instance = clazz.getDeclaredConstructor().newInstance();
			if (!(instance instanceof Driver driver)) {
				throw new DriverException("类不是 java.sql.Driver: " + descriptor.getDriverClass());
			}
			DriverRegistry.DriverHandle handle = new DriverRegistry.DriverHandle(descriptor, driver, loader);
			driverRegistry.register(handle);
			loader = null;
			return handle;
		} catch (ReflectiveOperationException | DriverException e) {
			closeQuietly(loader);
			throw new DriverException("动态驱动加载失败 [" + descriptor.getDbType() + "]: " + e.getMessage(), e);
		} catch (Exception e) {
			closeQuietly(loader);
			throw new DriverException("动态驱动加载失败 [" + descriptor.getDbType() + "]: " + e.getMessage(), e);
		} finally {
			// 成功时所有权移交 handle
		}
	}

	public DriverRegistry.DriverHandle loadBuiltin(DriverInfo descriptor, DriverRegistry driverRegistry) {
		try {
			Class<?> clazz = Class.forName(descriptor.getDriverClass(), true, Thread.currentThread().getContextClassLoader());
			Object instance = clazz.getDeclaredConstructor().newInstance();
			if (!(instance instanceof Driver driver)) {
				throw new DriverException("类不是 java.sql.Driver: " + descriptor.getDriverClass());
			}
			DriverRegistry.DriverHandle handle = new DriverRegistry.DriverHandle(descriptor, driver, null);
			driverRegistry.register(handle);
			return handle;
		} catch (ReflectiveOperationException e) {
			throw new DriverException("内置驱动类加载失败 ["
					+ descriptor.getDbType() + "]: " + descriptor.getDriverClass());
		}
	}

	public void unload(String dbType, DriverRegistry driverRegistry, boolean deleteFiles) {
		driverRegistry.unregister(dbType);
		if (deleteFiles) {
			Path dir = root.resolve(sanitize(dbType));
			try (Stream<Path> walk = Files.walk(dir)) {
				walk.sorted(Comparator.reverseOrder()).forEach(p -> {
					try {
						Files.deleteIfExists(p);
					} catch (IOException ignored) {
						// 占用中的 jar 留待重启清理
					}
				});
			} catch (IOException ignored) {
				// ignore
			}
		}
	}

	public void deleteVersionFiles(DriverInfo info) {
		if (info.getFilePath() == null || info.getFilePath().isBlank()) {
			return;
		}
		Path dir = resolveFilePath(info.getFilePath());
		Path rootPath = root.normalize();
		if (dir.equals(rootPath)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			walk.sorted(Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.deleteIfExists(p);
				} catch (IOException ignored) {
					// ignore
				}
			});
		} catch (IOException ignored) {
			// ignore
		}
		Path parent = dir.getParent();
		while (parent != null && !parent.equals(rootPath) && parent.startsWith(rootPath)) {
			try (Stream<Path> children = Files.list(parent)) {
				if (children.findAny().isPresent()) {
					break;
				}
			} catch (IOException e) {
				break;
			}
			try {
				Files.deleteIfExists(parent);
			} catch (IOException e) {
				break;
			}
			parent = parent.getParent();
		}
	}

	public List<String> installedVersions(String type) {
		Path dir = root.resolve(sanitize(type));
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> walk = Files.list(dir)) {
			return walk.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	public Path resolveFilePath(String filePath) {
		Path dir = root.resolve(filePath).normalize();
		if (!dir.startsWith(root.normalize())) {
			throw new DriverException("非法驱动文件路径: " + filePath);
		}
		return dir;
	}

	public List<Path> listJars(Path dir) {
		try (Stream<Path> walk = Files.list(dir)) {
			return walk.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
					.sorted().toList();
		} catch (IOException e) {
			throw new DriverException("驱动目录读取失败: " + dir, e);
		}
	}

	public List<String> jarNames(Path dir) {
		if (dir == null || !Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> walk = Files.list(dir)) {
			return walk.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
					.map(p -> p.getFileName().toString()).sorted().toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	private void writeMeta(Path dir, DriverInfo d, List<String> jars, List<String> hashes) throws IOException {
		Map<String, Object> meta = new LinkedHashMap<>();
		meta.put("dbType", d.getDbType());
		meta.put("driverClass", d.getDriverClass());
		meta.put("urlTemplate", d.getUrlTemplate());
		List<Map<String, Object>> jarList = new ArrayList<>();
		for (int i = 0; i < jars.size(); i++) {
			Map<String, Object> jar = new LinkedHashMap<>();
			jar.put("name", jars.get(i));
			jar.put("sha256", hashes.get(i));
			jarList.add(jar);
		}
		meta.put("jars", jarList);
		Files.writeString(dir.resolve("meta.json"), JsonUtils.toJsonString(meta), StandardCharsets.UTF_8);
	}

	public DriverInfo readMeta(Path dir) {
		Path metaFile = dir.resolve("meta.json");
		if (!Files.exists(metaFile)) {
			return null;
		}
		try {
			String json = Files.readString(metaFile, StandardCharsets.UTF_8);
			@SuppressWarnings("unchecked")
			Map<String, Object> map = JsonUtils.readValue(json, Map.class);
			if (map == null) {
				return null;
			}
			DriverInfo info = new DriverInfo();
			info.setDbType((String) map.get("dbType"));
			info.setDriverClass((String) map.get("driverClass"));
			info.setUrlTemplate((String) map.get("urlTemplate"));
			return info;
		} catch (Exception e) {
			return null;
		}
	}

	private static void closeQuietly(AutoCloseable closeable) {
		if (closeable != null) {
			try {
				closeable.close();
			} catch (Exception ignored) {
				// ignore
			}
		}
	}

	private static String sanitize(String s) {
		return s == null ? "unknown" : s.replaceAll("[^a-zA-Z0-9._-]", "_").toLowerCase(Locale.ROOT);
	}
}

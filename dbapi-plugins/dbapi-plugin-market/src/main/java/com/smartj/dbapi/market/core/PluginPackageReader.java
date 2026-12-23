package com.smartj.dbapi.market.core;

import com.smartj.dbapi.ext.plugin.PluginDescriptor;
import com.smartj.dbapi.utils.JsonUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 插件包解析与安全解压。
 */
public class PluginPackageReader {

	public static class ExtractedPackage {

		private final Path tempRoot;

		private final Path contentDir;

		private final PluginDescriptor descriptor;

		private final String sha256;

		ExtractedPackage(Path tempRoot, Path contentDir, PluginDescriptor descriptor, String sha256) {
			this.tempRoot = tempRoot;
			this.contentDir = contentDir;
			this.descriptor = descriptor;
			this.sha256 = sha256;
		}

		public Path getTempRoot() {
			return tempRoot;
		}

		public Path getContentDir() {
			return contentDir;
		}

		public PluginDescriptor getDescriptor() {
			return descriptor;
		}

		public String getSha256() {
			return sha256;
		}

		public void cleanup() {
			deleteRecursively(tempRoot);
		}
	}

	public static String sha256(byte[] bytes) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(bytes);
			StringBuilder builder = new StringBuilder(hash.length * 2);
			for (byte b : hash) {
				builder.append(Character.forDigit((b >> 4) & 0xF, 16));
				builder.append(Character.forDigit(b & 0xF, 16));
			}
			return builder.toString();
		} catch (Exception e) {
			throw new IllegalStateException("计算SHA-256失败", e);
		}
	}

	public static ExtractedPackage extract(byte[] zipBytes, Path workRoot) {
		if (zipBytes == null || zipBytes.length == 0) {
			throw new IllegalArgumentException("插件包内容为空");
		}
		Path tempRoot = workRoot.resolve(".tmp-" + UUID.randomUUID().toString().replace("-", ""));
		try {
			Files.createDirectories(tempRoot);
			try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
				ZipEntry entry;
				while ((entry = zis.getNextEntry()) != null) {
					String rawName = entry.getName();
					if (rawName == null || rawName.isEmpty()) {
						continue;
					}
					String name = rawName.replace('\\', '/');
					if (name.startsWith("/") || name.matches("^[A-Za-z]:.*")) {
						throw new IllegalArgumentException("插件包包含非法绝对路径：" + rawName);
					}
					for (String segment : name.split("/")) {
						if ("..".equals(segment)) {
							throw new IllegalArgumentException("插件包包含非法路径：" + rawName);
						}
					}
					Path target = tempRoot.resolve(name).normalize();
					if (!target.startsWith(tempRoot)) {
						throw new IllegalArgumentException("插件包包含非法路径：" + rawName);
					}
					if (entry.isDirectory() || name.endsWith("/")) {
						Files.createDirectories(target);
					} else {
						Path parent = target.getParent();
						if (parent != null) {
							Files.createDirectories(parent);
						}
						copy(zis, target);
					}
					zis.closeEntry();
				}
			}
			Path contentDir = locateContentDir(tempRoot);
			Path descriptorFile = contentDir.resolve("magic-plugin.json");
			if (!Files.isRegularFile(descriptorFile)) {
				throw new IllegalArgumentException("插件包缺少 magic-plugin.json");
			}
			PluginDescriptor descriptor = JsonUtils.readValue(Files.readAllBytes(descriptorFile), PluginDescriptor.class);
			if (descriptor == null) {
				throw new IllegalArgumentException("无法解析 magic-plugin.json");
			}
			return new ExtractedPackage(tempRoot, contentDir, descriptor, sha256(zipBytes));
		} catch (RuntimeException e) {
			deleteRecursively(tempRoot);
			throw e;
		} catch (IOException e) {
			deleteRecursively(tempRoot);
			throw new IllegalArgumentException("解压插件包失败：" + e.getMessage(), e);
		}
	}

	private static Path locateContentDir(Path tempRoot) throws IOException {
		if (Files.isRegularFile(tempRoot.resolve("magic-plugin.json"))) {
			return tempRoot;
		}
		List<Path> candidates = new ArrayList<>();
		try (Stream<Path> stream = Files.list(tempRoot)) {
			stream.forEach(path -> {
				if (Files.isDirectory(path) && Files.isRegularFile(path.resolve("magic-plugin.json"))) {
					candidates.add(path);
				}
			});
		}
		if (candidates.size() == 1) {
			return candidates.get(0);
		}
		return tempRoot;
	}

	private static void copy(InputStream in, Path target) throws IOException {
		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		byte[] chunk = new byte[8192];
		int len;
		while ((len = in.read(chunk)) != -1) {
			buffer.write(chunk, 0, len);
		}
		Files.write(target, buffer.toByteArray());
	}

	public static void deleteRecursively(Path path) {
		if (path == null || !Files.exists(path)) {
			return;
		}
		try (Stream<Path> stream = Files.walk(path)) {
			stream.sorted(Comparator.reverseOrder()).forEach(item -> {
				try {
					Files.deleteIfExists(item);
				} catch (IOException ignored) {
				}
			});
		} catch (IOException ignored) {
		}
	}

	public static void moveDirectory(Path source, Path target) throws IOException {
		Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
	}
}

package com.smartj.dbapi.driver.store;

import com.smartj.dbapi.driver.DriverException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Maven 坐标下载器：按 groupId:artifactId:version 从白名单仓库拉取驱动 jar。
 */
public class MavenResolver {

	public record Coord(String groupId, String artifactId, String version) {

		public static Coord parse(String gav) {
			String[] parts = gav == null ? new String[0] : gav.trim().split(":");
			if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
				throw new DriverException("非法 Maven 坐标（应为 groupId:artifactId:version）: " + gav);
			}
			return new Coord(parts[0], parts[1], parts[2]);
		}

		@Override
		public String toString() {
			return groupId + ":" + artifactId + ":" + version;
		}
	}

	private final List<String> repos;
	private final HttpClient client;

	public MavenResolver(List<String> repos) {
		if (repos == null || repos.isEmpty()) {
			throw new DriverException("未配置驱动下载仓库白名单（dbapi.driver.repos）");
		}
		this.repos = List.copyOf(repos);
		this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
				.followRedirects(HttpClient.Redirect.NORMAL).build();
	}

	public String download(Coord coord, Path target, String sha256) {
		String relative = coord.groupId().replace('.', '/') + "/" + coord.artifactId()
				+ "/" + coord.version() + "/" + coord.artifactId() + "-" + coord.version() + ".jar";
		IOException last = null;
		for (String repo : repos) {
			URI uri = URI.create(trimSlash(repo) + "/" + relative);
			try {
				HttpResponse<InputStream> resp = client.send(
						HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(120)).GET().build(),
						HttpResponse.BodyHandlers.ofInputStream());
				if (resp.statusCode() != 200) {
					last = new IOException("HTTP " + resp.statusCode() + " " + uri);
					continue;
				}
				Files.createDirectories(target.getParent());
				Path temp = target.resolveSibling(target.getFileName() + ".part");
				try (InputStream in = resp.body()) {
					Files.copy(in, temp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				}
				String actual = sha256Hex(temp);
				if (sha256 != null && !sha256.isBlank()
						&& !sha256.trim().toLowerCase(Locale.ROOT).equals(actual)) {
					Files.deleteIfExists(temp);
					throw new DriverException("驱动 jar SHA-256 校验失败: 期望 " + sha256 + " 实际 " + actual);
				}
				Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				return actual;
			} catch (IOException e) {
				last = e;
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new DriverException("驱动下载被中断", e);
			}
		}
		throw new DriverException("所有白名单仓库均无法下载 " + coord + ": "
				+ (last == null ? "" : last.getMessage()), last);
	}

	public List<Coord> directDependencies(Coord coord) {
		String relative = coord.groupId().replace('.', '/') + "/" + coord.artifactId()
				+ "/" + coord.version() + "/" + coord.artifactId() + "-" + coord.version() + ".pom";
		for (String repo : repos) {
			try {
				HttpResponse<String> resp = client.send(HttpRequest.newBuilder(
								URI.create(trimSlash(repo) + "/" + relative))
						.timeout(Duration.ofSeconds(30)).GET().build(),
						HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (resp.statusCode() == 200) {
					return parseDependencies(resp.body());
				}
			} catch (Exception ignored) {
				// ignore
			}
		}
		return List.of();
	}

	private List<Coord> parseDependencies(String pom) {
		List<Coord> list = new ArrayList<>();
		String body = pom.replaceAll("(?s)<!--.*?-->", "");
		int depEnd = body.indexOf("</dependencies>");
		int scanFrom = depEnd < 0 ? 0 : Math.max(0, body.lastIndexOf("<dependencies>", depEnd));
		int scanTo = depEnd < 0 ? body.length() : depEnd;
		Matcher m = Pattern.compile("(?s)<dependency>(.*?)</dependency>").matcher(body.substring(scanFrom, scanTo));
		while (m.find()) {
			String block = m.group(1);
			if (block.contains("<optional>true</optional>")
					|| tag(block, "scope").matches("(test|provided|runtime-?system|system)")) {
				continue;
			}
			String g = tag(block, "groupId");
			String a = tag(block, "artifactId");
			String v = tag(block, "version");
			if (!g.isEmpty() && !a.isEmpty() && !v.isEmpty() && !v.contains("$")) {
				list.add(new Coord(g, a, v));
			}
		}
		return list;
	}

	private static String tag(String xml, String name) {
		Matcher m = Pattern.compile("<" + name + ">(.*?)</" + name + ">").matcher(xml);
		return m.find() ? m.group(1).trim() : "";
	}

	public static String sha256Hex(Path path) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			try (InputStream in = Files.newInputStream(path)) {
				byte[] buf = new byte[8192];
				int n;
				while ((n = in.read(buf)) > 0) {
					digest.update(buf, 0, n);
				}
			}
			StringBuilder sb = new StringBuilder();
			for (byte b : digest.digest()) {
				sb.append(String.format("%02x", b));
			}
			return sb.toString();
		} catch (Exception e) {
			throw new DriverException("SHA-256 计算失败: " + path, e);
		}
	}

	private static String trimSlash(String repo) {
		return repo.endsWith("/") ? repo.substring(0, repo.length() - 1) : repo;
	}
}

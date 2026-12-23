package com.smartj.dbapi.market.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartj.dbapi.market.model.RepositoryPlugin;
import com.smartj.dbapi.market.starter.MagicPluginMarketConfig;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 插件仓库客户端：读取 plugins.json 并下载插件包。
 */
public class PluginRepositoryClient {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private final MagicPluginMarketConfig config;

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(10))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();

	public PluginRepositoryClient(MagicPluginMarketConfig config) {
		this.config = config;
	}

	public boolean isConfigured() {
		String repository = config.getRepository();
		return repository != null && !repository.isBlank();
	}

	public List<RepositoryPlugin> list() {
		if (!isConfigured()) {
			return new ArrayList<>();
		}
		try {
			byte[] bytes = readIndex();
			JsonNode root = MAPPER.readTree(bytes);
			JsonNode array = root;
			if (!root.isArray()) {
				array = root.path("plugins");
			}
			List<RepositoryPlugin> result = new ArrayList<>();
			if (array != null && array.isArray()) {
				for (JsonNode node : array) {
					RepositoryPlugin plugin = MAPPER.treeToValue(node, RepositoryPlugin.class);
					if (plugin != null) {
						result.add(plugin);
					}
				}
			}
			return result;
		} catch (Exception e) {
			throw new IllegalStateException("读取插件仓库失败：" + e.getMessage(), e);
		}
	}

	public RepositoryPlugin find(String id, String version) {
		List<RepositoryPlugin> plugins = list();
		RepositoryPlugin matched = null;
		for (RepositoryPlugin plugin : plugins) {
			if (!id.equals(plugin.getId())) {
				continue;
			}
			if (version == null || version.isBlank() || version.equals(plugin.getVersion())) {
				if (matched == null || compareVersion(plugin.getVersion(), matched.getVersion()) > 0) {
					matched = plugin;
				}
			}
		}
		if (matched == null) {
			throw new IllegalArgumentException("仓库中未找到插件：" + id + (version == null ? "" : " " + version));
		}
		return matched;
	}

	public byte[] download(RepositoryPlugin plugin) {
		if (plugin.getUrl() == null || plugin.getUrl().isBlank()) {
			throw new IllegalArgumentException("插件下载地址为空：" + plugin.getId());
		}
		try {
			byte[] bytes = readBytes(resolveLocation(plugin.getUrl()));
			if (plugin.getSha256() != null && !plugin.getSha256().isBlank()) {
				String actual = PluginPackageReader.sha256(bytes);
				if (!plugin.getSha256().equalsIgnoreCase(actual)) {
					throw new IllegalArgumentException("插件包SHA-256校验失败：" + plugin.getId());
				}
			}
			return bytes;
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("下载插件失败：" + e.getMessage(), e);
		}
	}

	private byte[] readIndex() throws IOException, InterruptedException {
		String repository = config.getRepository().trim();
		if (repository.startsWith("http://") || repository.startsWith("https://")) {
			String indexUrl = repository.endsWith(".json") ? repository : (repository.endsWith("/") ? repository + "plugins.json" : repository + "/plugins.json");
			return readBytes(indexUrl);
		}
		Path path = Path.of(repository);
		if (Files.isDirectory(path)) {
			path = path.resolve("plugins.json");
		}
		if (!Files.isRegularFile(path)) {
			throw new IllegalArgumentException("插件仓库索引不存在：" + path);
		}
		return Files.readAllBytes(path);
	}

	private String resolveLocation(String url) {
		if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file:")) {
			return url;
		}
		String repository = config.getRepository().trim();
		if (repository.startsWith("http://") || repository.startsWith("https://")) {
			try {
				String base = repository.endsWith(".json") ? repository.substring(0, repository.lastIndexOf('/') + 1) : (repository.endsWith("/") ? repository : repository + "/");
				return URI.create(base).resolve(url).toString();
			} catch (Exception e) {
				throw new IllegalArgumentException("无法解析插件下载地址：" + url, e);
			}
		}
		Path basePath = Path.of(repository);
		if (Files.isRegularFile(basePath)) {
			basePath = basePath.getParent();
		}
		if (basePath == null) {
			basePath = Path.of(".");
		}
		return basePath.resolve(url).toAbsolutePath().toString();
	}

	private byte[] readBytes(String location) throws IOException, InterruptedException {
		if (location.startsWith("http://") || location.startsWith("https://")) {
			HttpRequest request = HttpRequest.newBuilder(URI.create(location))
					.timeout(Duration.ofSeconds(30))
					.GET()
					.build();
			HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
			if (response.statusCode() / 100 != 2) {
				throw new IOException("HTTP " + response.statusCode() + "：" + location);
			}
			return response.body();
		}
		Path path;
		if (location.startsWith("file:")) {
			path = Path.of(URI.create(location));
		} else {
			path = Path.of(location);
		}
		return Files.readAllBytes(path);
	}

	static int compareVersion(String left, String right) {
		int[] a = parseVersion(left);
		int[] b = parseVersion(right);
		int length = Math.max(a.length, b.length);
		for (int i = 0; i < length; i++) {
			int av = i < a.length ? a[i] : 0;
			int bv = i < b.length ? b[i] : 0;
			if (av != bv) {
				return Integer.compare(av, bv);
			}
		}
		return 0;
	}

	private static int[] parseVersion(String version) {
		if (version == null) {
			return new int[0];
		}
		String[] parts = version.trim().split("[^0-9]+");
		List<Integer> numbers = new ArrayList<>();
		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}
			try {
				numbers.add(Integer.parseInt(part));
			} catch (NumberFormatException ignored) {
			}
		}
		int[] result = new int[numbers.size()];
		for (int i = 0; i < numbers.size(); i++) {
			result[i] = numbers.get(i);
		}
		return result;
	}
}

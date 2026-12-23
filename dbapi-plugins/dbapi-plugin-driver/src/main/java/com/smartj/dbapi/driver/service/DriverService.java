package com.smartj.dbapi.driver.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.ClassUtils;
import com.smartj.dbapi.core.exception.MagicAPIException;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.datasource.model.DataSourceInfo;
import com.smartj.dbapi.datasource.service.DataSourceMagicDynamicRegistry;
import com.smartj.dbapi.driver.DriverException;
import com.smartj.dbapi.driver.model.DriverInfo;
import com.smartj.dbapi.driver.store.DriverRegistry;
import com.smartj.dbapi.driver.store.DriverStore;
import com.smartj.dbapi.driver.store.MavenResolver;
import com.smartj.dbapi.driver.starter.MagicDriverConfig;
import com.smartj.dbapi.driver.web.DriverDownloadRequest;
import com.smartj.dbapi.utils.JsonUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 动态驱动管理服务：描述符 CRUD、在线下载、上传安装、状态汇总。
 */
public class DriverService {

	private static final Logger logger = LoggerFactory.getLogger(DriverService.class);

	private static final String DRIVER_GROUP_ID = "driver:0";

	private final MagicResourceService magicResourceService;

	private final DriverStore driverStore;

	private final DriverRegistry driverRegistry;

	private final MagicDriverConfig config;

	private final ObjectProvider<DataSourceMagicDynamicRegistry> dataSourceRegistryProvider;

	public DriverService(MagicResourceService magicResourceService,
						 DriverStore driverStore,
						 DriverRegistry driverRegistry,
						 MagicDriverConfig config,
						 ObjectProvider<DataSourceMagicDynamicRegistry> dataSourceRegistryProvider) {
		this.magicResourceService = magicResourceService;
		this.driverStore = driverStore;
		this.driverRegistry = driverRegistry;
		this.config = config;
		this.dataSourceRegistryProvider = dataSourceRegistryProvider;
	}

	public List<DriverInfo> all() {
		return magicResourceService.<DriverInfo>listFiles(DRIVER_GROUP_ID).stream()
				.map(this::decorate)
				.sorted(Comparator.comparing(it -> StringUtils.defaultString(it.getDbType())))
				.toList();
	}

	public DriverInfo findById(String id) {
		if (StringUtils.isBlank(id)) {
			return null;
		}
		MagicEntity entity = magicResourceService.file(id);
		return entity instanceof DriverInfo ? (DriverInfo) entity : null;
	}

	public DriverInfo findByDbType(String dbType) {
		if (StringUtils.isBlank(dbType)) {
			return null;
		}
		return magicResourceService.<DriverInfo>listFiles(DRIVER_GROUP_ID).stream()
				.filter(it -> it.getDbType() != null && it.getDbType().trim().equalsIgnoreCase(dbType.trim()))
				.findFirst()
				.orElse(null);
	}

	public Map<String, Object> page(String keyword, String status, Integer source, int current, int size) {
		List<DriverInfo> list = all().stream()
				.filter(it -> StringUtils.isBlank(keyword)
						|| StringUtils.defaultString(it.getName()).toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))
						|| StringUtils.defaultString(it.getDbType()).toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))
						|| StringUtils.defaultString(it.getDisplayName()).toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))
						|| StringUtils.defaultString(it.getDriverClass()).toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT)))
				.filter(it -> StringUtils.isBlank(status) || Objects.equals(status, resolveStatus(it)))
				.filter(it -> source == null || source == it.getSource())
				.toList();
		int total = list.size();
		int page = Math.max(current, 1);
		int pageSize = Math.max(size, 1);
		int from = Math.min((page - 1) * pageSize, total);
		int to = Math.min(from + pageSize, total);
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("records", list.subList(from, to));
		result.put("total", total);
		result.put("current", page);
		result.put("size", pageSize);
		return result;
	}

	public DriverInfo decorate(DriverInfo info) {
		DriverInfo copy = (DriverInfo) info.copy();
		boolean loaded = info.getDbType() != null && driverRegistry.get(info.getDbType()) != null;
		copy.setLoaded(loaded);
		if (StringUtils.isBlank(copy.getMavenCoord()) && info.getSource() == 0) {
			copy.setMavenCoord(BuiltinDrivers.defaultMavenCoord(info.getDbType()));
		}
		if (StringUtils.isBlank(info.getFilePath())) {
			copy.setBuiltinOnClasspath(isClassPresent(info.getDriverClass()));
			copy.setJars(List.of());
		} else {
			copy.setBuiltinOnClasspath(false);
			try {
				Path dir = driverStore.resolveFilePath(info.getFilePath());
				copy.setJars(driverStore.jarNames(dir));
			} catch (Exception e) {
				copy.setJars(List.of());
			}
		}
		return copy;
	}

	public String resolveStatus(DriverInfo info) {
		if (info.isDisabled()) {
			return "disabled";
		}
		if (Boolean.TRUE.equals(info.getLoaded())) {
			return "loaded";
		}
		if (Boolean.TRUE.equals(info.getBuiltinOnClasspath())) {
			return "builtin";
		}
		if (StringUtils.isNotBlank(info.getFilePath())) {
			try {
				return Files.isDirectory(driverStore.resolveFilePath(info.getFilePath())) ? "not_loaded" : "missing";
			} catch (Exception e) {
				return "missing";
			}
		}
		return "missing";
	}

	public List<DriverInfo> syncCatalog() {
		List<DriverInfo> created = new ArrayList<>();
		for (DriverInfo builtin : BuiltinDrivers.all()) {
			if (findByDbType(builtin.getDbType()) == null) {
				builtin.setId(null);
				builtin.setGroupId(DRIVER_GROUP_ID);
				builtin.setName(builtin.getDbType());
				if (magicResourceService.saveFile(builtin)) {
					created.add(decorate(builtin));
				}
			}
		}
		return all();
	}

	public DriverInfo download(DriverDownloadRequest request) {
		if (!config.isAllowDownload()) {
			throw new DriverException("已禁用驱动在线下载（dbapi.driver.allow-download=false）");
		}
		if (request == null) {
			throw new DriverException("下载参数不能为空");
		}
		if (StringUtils.isBlank(request.getDbType())) {
			throw new DriverException("dbType不能为空");
		}
		String mavenCoord = request.getMavenCoord();
		if (StringUtils.isBlank(mavenCoord)) {
			mavenCoord = BuiltinDrivers.defaultMavenCoord(request.getDbType());
		}
		if (StringUtils.isBlank(mavenCoord)) {
			throw new DriverException("mavenCoord不能为空");
		}
		MavenResolver.Coord coord = MavenResolver.Coord.parse(mavenCoord);
		DriverInfo existing = findByDbType(request.getDbType());
		DriverInfo descriptor = existing == null ? new DriverInfo() : (DriverInfo) existing.copy();
		String driverClass = StringUtils.defaultIfBlank(request.getDriverClass(), descriptor.getDriverClass());
		if (StringUtils.isBlank(driverClass)) {
			throw new DriverException("driverClass不能为空");
		}
		applyDescriptorFields(descriptor, request, driverClass);
		descriptor.setDbType(request.getDbType().trim());
		descriptor.setSource(existing != null && existing.getSource() == 0 ? 0 : 1);
		descriptor.setMavenCoord(mavenCoord.trim());
		descriptor.setDriverVersion(coord.version());
		descriptor.setDisabled(false);

		MavenResolver resolver = new MavenResolver(config.getRepos());
		String expectedSha = StringUtils.isBlank(request.getSha256()) ? null : request.getSha256().trim();
		Path dir = driverStore.resolveAndInstall(descriptor, resolver, mavenCoord, expectedSha, request.isWithDependencies());
		Path mainJar = dir.resolve(coord.artifactId() + "-" + coord.version() + ".jar");
		try {
			descriptor.setSha256(Files.exists(mainJar) ? MavenResolver.sha256Hex(mainJar) : null);
		} catch (Exception e) {
			descriptor.setSha256(null);
		}
		descriptor.setFilePath(relativePath(dir));
		return saveDescriptor(descriptor);
	}

	public DriverInfo upload(DriverInfo info, byte[] bytes, String originalFilename) {
		if (!config.isAllowUpload()) {
			throw new DriverException("已禁用驱动上传（dbapi.driver.allow-upload=false）");
		}
		if (info == null) {
			throw new DriverException("驱动描述不能为空");
		}
		if (StringUtils.isBlank(info.getDbType())) {
			throw new DriverException("dbType不能为空");
		}
		if (StringUtils.isBlank(info.getDriverClass())) {
			throw new DriverException("driverClass不能为空");
		}
		if (bytes == null || bytes.length == 0) {
			throw new DriverException("驱动文件不能为空");
		}
		if (bytes.length > config.getMaxSize().toBytes()) {
			throw new DriverException("驱动文件超过大小限制: " + config.getMaxSize());
		}
		String filename = StringUtils.defaultString(originalFilename).toLowerCase(Locale.ROOT);
		if (!filename.endsWith(".jar") && !filename.endsWith(".zip")) {
			throw new DriverException("仅支持 .jar 或 .zip 文件");
		}
		Path tempDir = null;
		try {
			tempDir = Files.createTempDirectory("magic-driver-upload-");
			Path uploadFile = tempDir.resolve(filename.endsWith(".zip") ? "bundle.zip" : "driver.jar");
			Files.write(uploadFile, bytes);
			List<Path> jars = new ArrayList<>();
			if (filename.endsWith(".zip")) {
				extractJars(uploadFile, tempDir.resolve("jars"), jars);
			} else {
				jars.add(uploadFile);
			}
			if (jars.isEmpty()) {
				throw new DriverException("压缩包内未找到 jar 文件");
			}
			String expectedSha = imageSha(info.getSha256());
			if (config.isVerifySha256() && StringUtils.isNotBlank(expectedSha)) {
				String actual = MavenResolver.sha256Hex(jars.get(0));
				if (!expectedSha.trim().equalsIgnoreCase(actual)) {
					throw new DriverException("驱动 jar SHA-256 校验失败: 期望 " + expectedSha + " 实际 " + actual);
				}
			}
			DriverInfo existing = findByDbType(info.getDbType());
			DriverInfo descriptor = existing == null ? new DriverInfo() : (DriverInfo) existing.copy();
			descriptor.setDbType(info.getDbType().trim());
			descriptor.setDisplayName(StringUtils.defaultIfBlank(info.getDisplayName(), descriptor.getDisplayName()));
			descriptor.setDriverClass(info.getDriverClass().trim());
			if (info.getUrlTemplate() != null) {
				descriptor.setUrlTemplate(info.getUrlTemplate());
			}
			if (info.getDefaultPort() > 0) {
				descriptor.setDefaultPort(info.getDefaultPort());
			}
			if (info.getIdentifierQuote() != null) {
				descriptor.setIdentifierQuote(info.getIdentifierQuote());
			}
			if (info.getValidationQuery() != null) {
				descriptor.setValidationQuery(info.getValidationQuery());
			}
			if (info.getSystemSchemas() != null) {
				descriptor.setSystemSchemas(info.getSystemSchemas());
			}
			if (info.getDialect() != null) {
				descriptor.setDialect(info.getDialect());
			}
			if (info.getRemark() != null) {
				descriptor.setRemark(info.getRemark());
			}
			String version = StringUtils.defaultIfBlank(info.getDriverVersion(), "custom");
			descriptor.setDriverVersion(version);
			descriptor.setSource(2);
			descriptor.setDisabled(false);
			descriptor.setMavenCoord(info.getMavenCoord());
			Path dir = driverStore.install(descriptor, version, jars);
			descriptor.setFilePath(relativePath(dir));
			descriptor.setSha256(MavenResolver.sha256Hex(jars.get(0)));
			return saveDescriptor(descriptor);
		} catch (IOException e) {
			throw new DriverException("驱动上传失败: " + e.getMessage(), e);
		} finally {
			deleteQuietly(tempDir);
		}
	}

	public DriverInfo update(DriverInfo request) {
		if (request == null || StringUtils.isBlank(request.getId())) {
			throw new DriverException("驱动ID不能为空");
		}
		DriverInfo existing = findById(request.getId());
		if (existing == null) {
			throw new MagicAPIException("驱动不存在: " + request.getId());
		}
		DriverInfo descriptor = (DriverInfo) existing.copy();
		if (StringUtils.isNotBlank(request.getDbType()) && !existing.getDbType().trim().equalsIgnoreCase(request.getDbType().trim())) {
			throw new DriverException("dbType不允许修改");
		}
		if (StringUtils.isNotBlank(request.getDriverClass())) {
			descriptor.setDriverClass(request.getDriverClass().trim());
		}
		if (request.getDisplayName() != null) {
			descriptor.setDisplayName(request.getDisplayName());
		}
		if (request.getUrlTemplate() != null) {
			descriptor.setUrlTemplate(request.getUrlTemplate());
		}
		if (request.getDefaultPort() > 0) {
			descriptor.setDefaultPort(request.getDefaultPort());
		}
		if (request.getIdentifierQuote() != null) {
			descriptor.setIdentifierQuote(request.getIdentifierQuote());
		}
		if (request.getValidationQuery() != null) {
			descriptor.setValidationQuery(request.getValidationQuery());
		}
		if (request.getSystemSchemas() != null) {
			descriptor.setSystemSchemas(request.getSystemSchemas());
		}
		if (request.getMavenCoord() != null) {
			descriptor.setMavenCoord(request.getMavenCoord());
		}
		if (request.getDialect() != null) {
			descriptor.setDialect(request.getDialect());
		}
		if (request.getRemark() != null) {
			descriptor.setRemark(request.getRemark());
		}
		descriptor.setDisabled(request.isDisabled());
		return saveDescriptor(descriptor);
	}

	public DriverInfo enable(String id) {
		DriverInfo info = findById(id);
		if (info == null) {
			throw new MagicAPIException("驱动不存在: " + id);
		}
		if (StringUtils.isNotBlank(info.getFilePath())) {
			Path dir = driverStore.resolveFilePath(info.getFilePath());
			if (!Files.isDirectory(dir)) {
				throw new DriverException("驱动文件不存在: " + info.getFilePath());
			}
		}
		if (!info.isDisabled() && driverRegistry.get(info.getDbType()) != null) {
			return decorate(info);
		}
		info.setDisabled(false);
		return saveDescriptor(info);
	}

	public DriverInfo disable(String id) {
		DriverInfo info = findById(id);
		if (info == null) {
			throw new MagicAPIException("驱动不存在: " + id);
		}
		info.setDisabled(true);
		return saveDescriptor(info);
	}

	public int delete(List<String> ids, boolean force) {
		if (ids == null || ids.isEmpty()) {
			return 0;
		}
		int count = 0;
		for (String id : ids) {
			DriverInfo info = findById(id);
			if (info == null) {
				continue;
			}
			if (!force) {
				DataSourceInfo ref = findReferencedDataSource(info);
				if (ref != null) {
					throw new MagicAPIException("驱动 [" + info.getDbType() + "] 正被数据源 [" + ref.getName() + "] 引用，无法删除");
				}
			}
			if (magicResourceService.delete(id)) {
				count++;
			}
		}
		return count;
	}

	private DataSourceInfo findReferencedDataSource(DriverInfo info) {
		for (DataSourceInfo ds : magicResourceService.<DataSourceInfo>files("datasource")) {
			if (StringUtils.isNotBlank(ds.getDbType()) && ds.getDbType().trim().equalsIgnoreCase(info.getDbType().trim())) {
				return ds;
			}
			if (StringUtils.isNotBlank(ds.getDriverClassName()) && StringUtils.isNotBlank(info.getDriverClass())
					&& ds.getDriverClassName().trim().equals(info.getDriverClass().trim())) {
				return ds;
			}
		}
		return null;
	}

	private DriverInfo saveDescriptor(DriverInfo info) {
		info.setGroupId(DRIVER_GROUP_ID);
		info.setName(info.getDbType().trim());
		if (!magicResourceService.saveFile(info)) {
			throw new DriverException("驱动描述保存失败");
		}
		DriverInfo saved = findById(info.getId());
		return decorate(saved == null ? info : saved);
	}

	private void applyDescriptorFields(DriverInfo descriptor, DriverDownloadRequest request, String driverClass) {
		descriptor.setDriverClass(driverClass);
		descriptor.setDisplayName(StringUtils.defaultIfBlank(request.getDisplayName(), descriptor.getDisplayName()));
		if (request.getUrlTemplate() != null) {
			descriptor.setUrlTemplate(request.getUrlTemplate());
		}
		if (request.getDefaultPort() > 0) {
			descriptor.setDefaultPort(request.getDefaultPort());
		}
		if (request.getIdentifierQuote() != null) {
			descriptor.setIdentifierQuote(request.getIdentifierQuote());
		}
		if (request.getValidationQuery() != null) {
			descriptor.setValidationQuery(request.getValidationQuery());
		}
		if (request.getSystemSchemas() != null) {
			descriptor.setSystemSchemas(request.getSystemSchemas());
		}
		if (request.getDialect() != null) {
			descriptor.setDialect(request.getDialect());
		}
		if (request.getRemark() != null) {
			descriptor.setRemark(request.getRemark());
		}
	}

	private void extractJars(Path zipFile, Path targetDir, List<Path> jars) throws IOException {
		Files.createDirectories(targetDir);
		try (InputStream in = Files.newInputStream(zipFile); ZipInputStream zis = new ZipInputStream(in)) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (entry.isDirectory()) {
					continue;
				}
				String name = entry.getName().replace('\\', '/');
				if (!name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
					continue;
				}
				if (name.startsWith("/") || name.contains("..")) {
					throw new DriverException("压缩包内路径非法: " + entry.getName());
				}
				String fileName = name.substring(name.lastIndexOf('/') + 1);
				if (fileName.isEmpty()) {
					continue;
				}
				Path jarPath = targetDir.resolve(fileName);
				try (OutputStream out = Files.newOutputStream(jarPath)) {
					byte[] buffer = new byte[8192];
					int read;
					long total = 0;
					long limit = config.getMaxSize().toBytes();
					while ((read = zis.read(buffer)) != -1) {
						total += read;
						if (total > limit) {
							throw new DriverException("压缩包内文件超过大小限制: " + fileName);
						}
						out.write(buffer, 0, read);
					}
				}
				jars.add(jarPath);
			}
		}
	}

	private String relativePath(Path dir) {
		return driverStore.root().relativize(dir).toString().replace('\\', '/');
	}

	private boolean isClassPresent(String className) {
		if (StringUtils.isBlank(className)) {
			return false;
		}
		try {
			Class.forName(className, false, ClassUtils.getDefaultClassLoader());
			return true;
		} catch (Throwable e) {
			return false;
		}
	}

	private static String imageSha(String sha) {
		return sha == null ? null : sha.trim();
	}

	private static void deleteQuietly(Path tempDir) {
		if (tempDir == null) {
			return;
		}
		try {
			Files.walk(tempDir).sorted(Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.deleteIfExists(p);
				} catch (IOException ignored) {
					// ignore
				}
			});
		} catch (IOException ignored) {
			// ignore
		}
	}
}

package com.smartj.dbapi.market.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.model.Plugin;
import com.smartj.dbapi.core.plugin.MagicExtensionRegistry;
import com.smartj.dbapi.ext.plugin.MagicApiPlugin;
import com.smartj.dbapi.ext.plugin.PluginDependency;
import com.smartj.dbapi.ext.plugin.PluginDescriptor;
import com.smartj.dbapi.market.model.InstalledPlugin;
import com.smartj.dbapi.market.model.PluginState;
import com.smartj.dbapi.market.model.PluginStateFile;
import com.smartj.dbapi.market.starter.MagicPluginMarketConfig;
import com.smartj.dbapi.utils.JsonUtils;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 插件生命周期管理：安装、启停、升级、卸载与启动恢复。
 */
public class PluginManager implements DisposableBean {

	private static final Logger logger = LoggerFactory.getLogger(PluginManager.class);

	private final MagicPluginMarketConfig config;

	private final MagicExtensionRegistry extensionRegistry;

	private final ObjectProvider<MagicConfiguration> configurationProvider;

	private final MagicAPIProperties properties;

	private final Path root;

	private final Path stateFile;

	private final LegacyPluginAdapter legacyAdapter;

	private final PluginAuditRecorder auditRecorder;

	private final Map<String, LoadedPlugin> loaded = new ConcurrentHashMap<>();

	private final List<PluginState> states = new ArrayList<>();

	public PluginManager(MagicPluginMarketConfig config,
						 MagicExtensionRegistry extensionRegistry,
						 ObjectProvider<MagicConfiguration> configurationProvider,
						 ObjectProvider<List<com.smartj.dbapi.core.config.MagicPluginConfiguration>> legacyPluginsProvider,
						 MagicAPIProperties properties,
						 ApplicationContext applicationContext) {
		this.config = config;
		this.extensionRegistry = extensionRegistry;
		this.configurationProvider = configurationProvider;
		this.properties = properties;
		this.auditRecorder = new PluginAuditRecorder(applicationContext);
		this.root = config.getRootPath();
		this.stateFile = root.resolve(".state.json");
		List<com.smartj.dbapi.core.config.MagicPluginConfiguration> legacyPlugins = legacyPluginsProvider.getIfAvailable(Collections::emptyList);
		this.legacyAdapter = new LegacyPluginAdapter(legacyPlugins, com.smartj.dbapi.market.starter.MagicPluginMarketConfiguration.class, properties.getVersion());
		loadStates();
	}

	public synchronized void restore() {
		loadStates();
		Map<String, PluginState> enabled = new LinkedHashMap<>();
		for (PluginState state : states) {
			if (state.isEnabled()) {
				enabled.put(state.getId(), state);
			}
		}
		if (enabled.isEmpty()) {
			return;
		}
		Set<String> done = new HashSet<>();
		Set<String> failed = new HashSet<>();
		Set<String> visiting = new HashSet<>();
		for (PluginState state : enabled.values()) {
			restorePlugin(state.getId(), enabled, done, failed, visiting);
		}
		if (!done.isEmpty()) {
			logger.info("已恢复运行插件：{}", String.join(", ", done));
		}
	}

	@EventListener(ApplicationStartedEvent.class)
	@Order(Ordered.LOWEST_PRECEDENCE)
	public void onApplicationStarted() {
		if (!config.isEnable()) {
			return;
		}
		try {
			restore();
		} catch (Throwable e) {
			logger.error("恢复插件失败", e);
		}
	}

	@Override
	public synchronized void destroy() {
		for (String id : new ArrayList<>(loaded.keySet())) {
			try {
				stopLoaded(id);
			} catch (Throwable e) {
				logger.warn("关闭插件异常：{}", id, e);
			}
		}
	}

	private void restorePlugin(String id, Map<String, PluginState> enabled, Set<String> done, Set<String> failed, Set<String> visiting) {
		if (done.contains(id) || failed.contains(id)) {
			return;
		}
		PluginState state = enabled.get(id);
		if (state == null) {
			failed.add(id);
			return;
		}
		if (!visiting.add(id)) {
			markFailed(state, "插件依赖存在循环引用");
			failed.add(id);
			return;
		}
		Path dir = pluginDir(state.getId(), state.getVersion());
		PluginDescriptor descriptor = readDescriptor(dir);
		if (descriptor == null) {
			if (!Files.isDirectory(dir)) {
				markFailed(state, "插件目录缺失");
			} else {
				markFailed(state, "插件描述文件缺失或损坏");
			}
			saveStates();
			failed.add(id);
			visiting.remove(id);
			return;
		}
		boolean dependencyFailed = false;
		for (PluginDependency dependency : safeDependencies(descriptor)) {
			if (dependency.getId().equals(id)) {
				markFailed(state, "插件依赖自身：" + id);
				dependencyFailed = true;
				break;
			}
			PluginState depState = enabled.get(dependency.getId());
			if (depState == null) {
				PluginState anyState = findState(dependency.getId());
				String reason = anyState == null ? "缺少依赖插件：" + dependency.getId() : "依赖插件未启用：" + dependency.getId();
				markFailed(state, reason);
				dependencyFailed = true;
				break;
			}
			restorePlugin(dependency.getId(), enabled, done, failed, visiting);
			if (failed.contains(dependency.getId()) || !loadedStarted(dependency.getId())) {
				markFailed(state, "依赖插件启动失败：" + dependency.getId());
				dependencyFailed = true;
				break;
			}
			PluginState depStateNow = findState(dependency.getId());
			String depVersion = depStateNow == null ? null : depStateNow.getVersion();
			PluginDescriptor depDescriptor = depStateNow == null ? null : readDescriptor(pluginDir(depStateNow.getId(), depStateNow.getVersion()));
			if (depDescriptor != null) {
				depVersion = depDescriptor.getVersion();
			}
			if (!versionSatisfies(dependency.getVersion(), depVersion)) {
				markFailed(state, "依赖插件版本不满足：" + dependency.getId() + " 需要 " + dependency.getVersion());
				dependencyFailed = true;
				break;
			}
		}
		visiting.remove(id);
		if (dependencyFailed) {
			failed.add(id);
			saveStates();
			return;
		}
		try {
			startPlugin(state.getId(), state.getVersion(), descriptor);
			state.setEnabled(true);
			state.setLifecycle("STARTED");
			state.setError(null);
			state.setUpdateTime(System.currentTimeMillis());
			saveStates();
			done.add(id);
		} catch (Exception e) {
			markFailed(state, rootMessage(e));
			saveStates();
			failed.add(id);
		}
	}

	private void markFailed(PluginState state, String error) {
		state.setEnabled(false);
		state.setLifecycle("FAILED");
		state.setError(error);
		state.setUpdateTime(System.currentTimeMillis());
		logger.warn("插件启动失败：id={}, version={}, error={}", state.getId(), state.getVersion(), error);
	}

	public synchronized List<InstalledPlugin> list() {
		List<InstalledPlugin> result = new ArrayList<>();
		for (PluginState state : states) {
			result.add(toInstalled(state));
		}
		result.addAll(legacyAdapter.list());
		return result;
	}

	public synchronized InstalledPlugin install(byte[] zipBytes, String source) {
		try {
			return doInstall(zipBytes, source);
		} catch (RuntimeException e) {
			auditRecorder.record("PLUGIN_INSTALL", null, null, source, null, false, rootMessage(e));
			throw e;
		}
	}

	private InstalledPlugin doInstall(byte[] zipBytes, String source) {
		PluginPackageReader.ExtractedPackage pkg = PluginPackageReader.extract(zipBytes, root);
		try {
			PluginDescriptor descriptor = pkg.getDescriptor();
			validateDescriptor(descriptor);
			String id = descriptor.getId();
			String version = descriptor.getVersion();
			if (findState(id) != null) {
				throw new IllegalArgumentException("插件已安装：" + id + "，如需升级请使用升级接口");
			}
			Path target = pluginDir(id, version);
			if (Files.exists(target)) {
				throw new IllegalArgumentException("插件版本目录已存在：" + id + "/" + version);
			}
			moveInto(pkg.getContentDir(), target);
			long now = System.currentTimeMillis();
			PluginState state = new PluginState();
			state.setId(id);
			state.setVersion(version);
			state.setEnabled(false);
			state.setLifecycle("INSTALLED");
			state.setSource(source == null ? "upload" : source);
			state.setSha256(pkg.getSha256());
			state.setInstallTime(now);
			state.setUpdateTime(now);
			states.add(state);
			saveStates();
			logger.info("插件已安装：{} {}，来源={}", id, version, state.getSource());
			auditRecorder.record("PLUGIN_INSTALL", id, version, state.getSource(), state.getSha256(), true, null);
			return toInstalled(state);
		} catch (IOException e) {
			throw new IllegalStateException("安装插件失败：" + e.getMessage(), e);
		} finally {
			pkg.cleanup();
		}
	}

	public synchronized InstalledPlugin enable(String id) {
		PluginState state = requireState(id);
		if (state.isEnabled() && loadedStarted(id)) {
			return toInstalled(state);
		}
		Path dir = pluginDir(state.getId(), state.getVersion());
		PluginDescriptor descriptor = readDescriptor(dir);
		if (descriptor == null) {
			throw new IllegalArgumentException(Files.isDirectory(dir) ? "插件描述文件缺失或损坏" : "插件目录缺失");
		}
		try {
			validateDescriptor(descriptor);
			checkDependencies(descriptor);
			startPlugin(state.getId(), state.getVersion(), descriptor);
			state.setEnabled(true);
			state.setLifecycle("STARTED");
			state.setError(null);
			state.setUpdateTime(System.currentTimeMillis());
			saveStates();
			logger.info("插件已启用：{} {}", id, state.getVersion());
			auditRecorder.record("PLUGIN_ENABLE", id, state.getVersion(), state.getSource(), state.getSha256(), true, null);
			return toInstalled(state);
		} catch (Exception e) {
			state.setEnabled(false);
			state.setLifecycle("FAILED");
			state.setError(rootMessage(e));
			state.setUpdateTime(System.currentTimeMillis());
			saveStates();
			auditRecorder.record("PLUGIN_ENABLE", state.getId(), state.getVersion(), state.getSource(), state.getSha256(), false, rootMessage(e));
			throw new IllegalStateException("插件启动失败：" + rootMessage(e), e);
		}
	}

	public synchronized InstalledPlugin disable(String id) {
		PluginState state = requireState(id);
		stopLoaded(id);
		state.setEnabled(false);
		state.setLifecycle("STOPPED");
		state.setError(null);
		state.setUpdateTime(System.currentTimeMillis());
		saveStates();
		logger.info("插件已停用：{}", id);
		auditRecorder.record("PLUGIN_DISABLE", id, state.getVersion(), state.getSource(), state.getSha256(), true, null);
		return toInstalled(state);
	}

	public synchronized void uninstall(String id) {
		try {
			doUninstall(id);
		} catch (RuntimeException e) {
			PluginState state = findState(id);
			auditRecorder.record("PLUGIN_UNINSTALL", id, state == null ? null : state.getVersion(),
					state == null ? null : state.getSource(), state == null ? null : state.getSha256(), false, rootMessage(e));
			throw e;
		}
	}

	private void doUninstall(String id) {
		PluginState state = requireState(id);
		for (PluginState other : states) {
			if (!other.getId().equals(id) && other.isEnabled()) {
				PluginDescriptor descriptor = readDescriptor(pluginDir(other.getId(), other.getVersion()));
				if (descriptor != null && safeDependencies(descriptor).stream().anyMatch(dep -> id.equals(dep.getId()))) {
					throw new IllegalArgumentException("插件被其他已启用插件依赖，无法卸载：" + other.getId());
				}
			}
		}
		stopLoaded(id);
		states.remove(state);
		saveStates();
		PluginPackageReader.deleteRecursively(root.resolve(id));
		logger.info("插件已卸载：{}", id);
		auditRecorder.record("PLUGIN_UNINSTALL", id, state.getVersion(), state.getSource(), state.getSha256(), true, null);
	}

	public synchronized InstalledPlugin upgrade(String id, byte[] zipBytes, String source) {
		try {
			return doUpgrade(id, zipBytes, source);
		} catch (RuntimeException e) {
			PluginState state = findState(id);
			auditRecorder.record("PLUGIN_UPGRADE", id, state == null ? null : state.getVersion(), source,
					state == null ? null : state.getSha256(), false, rootMessage(e));
			throw e;
		}
	}

	private InstalledPlugin doUpgrade(String id, byte[] zipBytes, String source) {
		PluginState state = requireState(id);
		PluginPackageReader.ExtractedPackage pkg = PluginPackageReader.extract(zipBytes, root);
		String oldVersion = state.getVersion();
		String oldSha256 = state.getSha256();
		String oldSource = state.getSource();
		String oldLifecycle = state.getLifecycle();
		String oldError = state.getError();
		boolean wasEnabled = state.isEnabled();
		try {
			PluginDescriptor descriptor = pkg.getDescriptor();
			validateDescriptor(descriptor);
			if (!id.equals(descriptor.getId())) {
				throw new IllegalArgumentException("升级包插件ID不匹配，期望 " + id + " 实际 " + descriptor.getId());
			}
			String newVersion = descriptor.getVersion();
			boolean sameVersion = newVersion.equals(oldVersion);
			Path oldDir = pluginDir(id, oldVersion);
			Path target = pluginDir(id, newVersion);
			if (wasEnabled) {
				stopLoaded(id);
			}
			if (sameVersion) {
				PluginPackageReader.deleteRecursively(oldDir);
			} else if (Files.exists(target)) {
				throw new IllegalArgumentException("目标版本目录已存在：" + id + "/" + newVersion);
			}
			moveInto(pkg.getContentDir(), target);
			state.setVersion(newVersion);
			state.setSha256(pkg.getSha256());
			state.setSource(source == null ? "upload" : source);
			state.setUpdateTime(System.currentTimeMillis());
			state.setError(null);
			state.setLifecycle(wasEnabled ? "INSTALLED" : oldLifecycle);
			saveStates();
			if (wasEnabled) {
				try {
					startPlugin(id, newVersion, descriptor);
					state.setEnabled(true);
					state.setLifecycle("STARTED");
					state.setError(null);
					state.setUpdateTime(System.currentTimeMillis());
					saveStates();
				} catch (Exception e) {
					String error = rootMessage(e);
					if (!sameVersion && Files.isDirectory(oldDir)) {
						PluginPackageReader.deleteRecursively(target);
						state.setVersion(oldVersion);
						state.setSha256(oldSha256);
						state.setSource(oldSource);
						PluginDescriptor oldDescriptor = readDescriptor(oldDir);
						if (oldDescriptor != null) {
							try {
								startPlugin(id, oldVersion, oldDescriptor);
								state.setEnabled(true);
								state.setLifecycle("STARTED");
								state.setError("升级失败已回滚：" + error);
								saveStates();
								throw new IllegalStateException("插件升级失败，已回滚到版本 " + oldVersion + "：" + error, e);
							} catch (IllegalStateException rollbackSignal) {
								if (rollbackSignal.getCause() == e) {
									throw rollbackSignal;
								}
								logger.warn("回滚启动旧版本失败：id={}, version={}", id, oldVersion, rollbackSignal);
							} catch (Exception rollbackError) {
								logger.warn("回滚启动旧版本失败：id={}, version={}", id, oldVersion, rollbackError);
							}
						}
						state.setEnabled(false);
						state.setLifecycle("FAILED");
						state.setError(error);
						saveStates();
					} else {
						state.setEnabled(false);
						state.setLifecycle("FAILED");
						state.setError(error);
						saveStates();
					}
					throw new IllegalStateException("插件升级失败：" + error, e);
				}
			}
			if (!sameVersion) {
				PluginPackageReader.deleteRecursively(oldDir);
			}
			logger.info("插件已升级：{} {} -> {}", id, oldVersion, newVersion);
			auditRecorder.record("PLUGIN_UPGRADE", id, newVersion, state.getSource(), state.getSha256(), true, null);
			return toInstalled(state);
		} catch (IOException e) {
			throw new IllegalStateException("升级插件失败：" + e.getMessage(), e);
		} catch (IllegalStateException e) {
			throw e;
		} catch (RuntimeException e) {
			// 恢复 install/move 之前的启停状态不改变；仅包装错误
			throw e;
		} finally {
			pkg.cleanup();
		}
	}

	public synchronized boolean has(String id) {
		return findState(id) != null;
	}

	public synchronized byte[] readEditorScript(String id) {
		PluginState state = requireState(id);
		Path dir = pluginDir(state.getId(), state.getVersion());
		PluginDescriptor descriptor = readDescriptor(dir);
		String editorFile = descriptor == null || descriptor.getEditorJs() == null || descriptor.getEditorJs().isBlank()
				? "editor.js" : descriptor.getEditorJs();
		Path candidate = dir.resolve(editorFile).normalize();
		if (!candidate.startsWith(dir) || !Files.isRegularFile(candidate)) {
			Path alt = dir.resolve("editor").resolve(editorFile).normalize();
			if (alt.startsWith(dir) && Files.isRegularFile(alt)) {
				candidate = alt;
			} else {
				return null;
			}
		}
		try {
			return Files.readAllBytes(candidate);
		} catch (IOException e) {
			throw new IllegalStateException("读取插件编辑器脚本失败：" + e.getMessage(), e);
		}
	}

	private void startPlugin(String id, String version, PluginDescriptor descriptor) throws Exception {
		if (loaded.containsKey(id)) {
			stopLoaded(id);
		}
		Path dir = pluginDir(id, version);
		if (!Files.isDirectory(dir)) {
			throw new IllegalArgumentException("插件目录不存在：" + dir);
		}
		List<URL> urls = new ArrayList<>();
		urls.add(dir.toUri().toURL());
		Path libDir = dir.resolve("lib");
		if (Files.isDirectory(libDir)) {
			try (Stream<Path> stream = Files.list(libDir)) {
				stream.filter(path -> Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
						.sorted()
						.forEach(path -> {
							try {
								urls.add(path.toUri().toURL());
							} catch (Exception ignored) {
							}
						});
			}
		}
		PluginClassLoader classLoader = new PluginClassLoader(urls.toArray(new URL[0]), PluginManager.class.getClassLoader());
		PluginContextImpl context = new PluginContextImpl(extensionRegistry, classLoader);
		MagicApiPlugin instance = null;
		try {
			Class<?> entryClass = Class.forName(descriptor.getEntryClass(), true, classLoader);
			if (!MagicApiPlugin.class.isAssignableFrom(entryClass)) {
				throw new IllegalArgumentException("插件入口类未实现 " + MagicApiPlugin.class.getName() + "：" + descriptor.getEntryClass());
			}
			instance = (MagicApiPlugin) entryClass.getDeclaredConstructor().newInstance();
			instance.start(context);
			MagicConfiguration configuration = configurationProvider.getIfAvailable();
			Plugin runtimePlugin = new Plugin(descriptor.getName() == null ? id : descriptor.getName(),
					globalName(id), editorFilename(id, descriptor));
			if (configuration != null) {
				configuration.addRuntimePlugin(runtimePlugin);
			}
			LoadedPlugin loadedPlugin = new LoadedPlugin();
			loadedPlugin.id = id;
			loadedPlugin.version = version;
			loadedPlugin.dir = dir;
			loadedPlugin.descriptor = descriptor;
			loadedPlugin.classLoader = classLoader;
			loadedPlugin.context = context;
			loadedPlugin.instance = instance;
			loadedPlugin.runtimePlugin = runtimePlugin;
			loaded.put(id, loadedPlugin);
		} catch (Exception e) {
			try {
				if (instance != null) {
					instance.stop();
				}
			} catch (Throwable ignored) {
			}
			try {
				context.close();
			} catch (Throwable ignored) {
			}
			try {
				classLoader.close();
			} catch (Throwable ignored) {
			}
			throw e;
		}
	}

	private String globalName(String id) {
		StringBuilder builder = new StringBuilder("magicPlugin_");
		for (char c : id.toCharArray()) {
			if (Character.isLetterOrDigit(c)) {
				builder.append(c);
			} else {
				builder.append('_');
			}
		}
		return builder.toString();
	}

	private String editorFilename(String id, PluginDescriptor descriptor) {
		if (descriptor.getEditorJs() == null || descriptor.getEditorJs().isBlank()) {
			return null;
		}
		String web = properties.getWeb();
		if (web == null || web.isBlank()) {
			return descriptor.getEditorJs();
		}
		String prefix = web.endsWith("/") ? web.substring(0, web.length() - 1) : web;
		return prefix + "/plugin/" + id + "/editor.js";
	}

	private void stopLoaded(String id) {
		LoadedPlugin loadedPlugin = loaded.remove(id);
		if (loadedPlugin == null) {
			return;
		}
		if (loadedPlugin.instance != null) {
			try {
				loadedPlugin.instance.stop();
			} catch (Throwable e) {
				logger.warn("插件停止回调异常：{}", id, e);
			}
		}
		if (loadedPlugin.context != null) {
			try {
				loadedPlugin.context.close();
			} catch (Throwable e) {
				logger.warn("清理插件注册项异常：{}", id, e);
			}
		}
		if (loadedPlugin.classLoader != null) {
			try {
				loadedPlugin.classLoader.close();
			} catch (Throwable e) {
				logger.warn("关闭插件类加载器异常：{}", id, e);
			}
		}
		MagicConfiguration configuration = configurationProvider.getIfAvailable();
		if (configuration != null && loadedPlugin.runtimePlugin != null) {
			configuration.removeRuntimePlugin(loadedPlugin.runtimePlugin);
		}
	}

	private boolean loadedStarted(String id) {
		LoadedPlugin loadedPlugin = loaded.get(id);
		return loadedPlugin != null && loadedPlugin.instance != null && loadedPlugin.context != null;
	}

	private void checkDependencies(PluginDescriptor descriptor) {
		for (PluginDependency dependency : safeDependencies(descriptor)) {
			if (dependency.getId().equals(descriptor.getId())) {
				throw new IllegalArgumentException("插件依赖自身：" + descriptor.getId());
			}
			PluginState depState = findState(dependency.getId());
			if (depState == null) {
				throw new IllegalArgumentException("缺少依赖插件：" + dependency.getId());
			}
			if (!depState.isEnabled() || !loadedStarted(depState.getId())) {
				throw new IllegalArgumentException("依赖插件未启用：" + dependency.getId());
			}
			PluginDescriptor depDescriptor = readDescriptor(pluginDir(depState.getId(), depState.getVersion()));
			String depVersion = depDescriptor != null ? depDescriptor.getVersion() : depState.getVersion();
			if (!versionSatisfies(dependency.getVersion(), depVersion)) {
				throw new IllegalArgumentException("依赖插件版本不满足：" + dependency.getId() + " 需要 " + dependency.getVersion() + " 实际 " + depVersion);
			}
		}
	}

	private void validateDescriptor(PluginDescriptor descriptor) {
		if (descriptor == null) {
			throw new IllegalArgumentException("插件描述符为空");
		}
		String id = descriptor.getId();
		if (id == null || !id.matches("^[A-Za-z0-9._-]+$") || ".".equals(id) || "..".equals(id)) {
			throw new IllegalArgumentException("插件ID不合法：" + id);
		}
		String version = descriptor.getVersion();
		if (version == null || !version.matches("^[A-Za-z0-9._+-]+$")) {
			throw new IllegalArgumentException("插件版本不合法：" + version);
		}
		if (descriptor.getEntryClass() == null || descriptor.getEntryClass().isBlank()) {
			throw new IllegalArgumentException("插件入口类不能为空");
		}
		String apiVersion = descriptor.getApiVersion();
		if (apiVersion != null && !apiVersion.isBlank() && !apiVersion.equals("1") && !apiVersion.startsWith("1.")) {
			throw new IllegalArgumentException("不支持的插件API版本：" + apiVersion);
		}
		String minCoreVersion = descriptor.getMinCoreVersion();
		String coreVersion = properties.getVersion();
		if (minCoreVersion != null && !minCoreVersion.isBlank() && coreVersion != null && !coreVersion.isBlank()) {
			if (compareVersion(coreVersion, minCoreVersion) < 0) {
				throw new IllegalArgumentException("插件要求最低核心版本 " + minCoreVersion + "，当前为 " + coreVersion);
			}
		}
		for (PluginDependency dependency : safeDependencies(descriptor)) {
			if (dependency == null || dependency.getId() == null || !dependency.getId().matches("^[A-Za-z0-9._-]+$")) {
				throw new IllegalArgumentException("插件依赖项不合法");
			}
			if (dependency.getId().equals(id)) {
				throw new IllegalArgumentException("插件不能依赖自身：" + id);
			}
		}
	}

	private List<PluginDependency> safeDependencies(PluginDescriptor descriptor) {
		if (descriptor == null || descriptor.getDependencies() == null) {
			return Collections.emptyList();
		}
		return descriptor.getDependencies();
	}

	private Path pluginDir(String id, String version) {
		return root.resolve(id).resolve(version);
	}

	private PluginState requireState(String id) {
		PluginState state = findState(id);
		if (state == null) {
			throw new IllegalArgumentException("插件未安装：" + id);
		}
		return state;
	}

	private PluginState findState(String id) {
		for (PluginState state : states) {
			if (state.getId().equals(id)) {
				return state;
			}
		}
		return null;
	}

	private PluginDescriptor readDescriptor(Path dir) {
		Path descriptorFile = dir.resolve("magic-plugin.json");
		if (!Files.isRegularFile(descriptorFile)) {
			return null;
		}
		try {
			return JsonUtils.readValue(Files.readAllBytes(descriptorFile), PluginDescriptor.class);
		} catch (Exception e) {
			logger.warn("读取插件描述符失败：{}", descriptorFile, e);
			return null;
		}
	}

	private void loadStates() {
		states.clear();
		if (!Files.isRegularFile(stateFile)) {
			return;
		}
		try {
			PluginStateFile stateFileContent = JsonUtils.readValue(Files.readAllBytes(stateFile), PluginStateFile.class);
			if (stateFileContent != null && stateFileContent.getPlugins() != null) {
				states.addAll(stateFileContent.getPlugins());
			}
		} catch (Exception e) {
			logger.error("读取插件状态文件失败：{}", stateFile, e);
		}
	}

	private void saveStates() {
		try {
			if (!Files.exists(root)) {
				Files.createDirectories(root);
			}
			PluginStateFile content = new PluginStateFile();
			content.setPlugins(states);
			byte[] bytes = JsonUtils.toJsonBytes(content);
			Path temp = root.resolve(".state.json.tmp-" + System.nanoTime());
			Files.write(temp, bytes);
			try {
				Files.move(temp, stateFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (Exception atomicError) {
				Files.move(temp, stateFile, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			logger.error("写入插件状态文件失败：{}", stateFile, e);
		}
	}

	private InstalledPlugin toInstalled(PluginState state) {
		InstalledPlugin item = new InstalledPlugin();
		item.setId(state.getId());
		item.setVersion(state.getVersion());
		item.setEnabled(state.isEnabled());
		item.setSource(state.getSource());
		item.setSha256(state.getSha256());
		item.setInstallTime(state.getInstallTime());
		item.setUpdateTime(state.getUpdateTime());
		item.setLifecycle(state.getLifecycle() == null ? "INSTALLED" : state.getLifecycle());
		Path dir = pluginDir(state.getId(), state.getVersion());
		item.setPath(dir.toAbsolutePath().toString());
		boolean missing = !Files.isDirectory(dir);
		PluginDescriptor descriptor = missing ? null : readDescriptor(dir);
		if (descriptor != null) {
			item.setName(descriptor.getName());
			item.setVersion(descriptor.getVersion());
			item.setApiVersion(descriptor.getApiVersion());
			item.setMinCoreVersion(descriptor.getMinCoreVersion());
			item.setAuthor(descriptor.getAuthor());
			item.setDescription(descriptor.getDescription());
			item.setDependencies(descriptor.getDependencies());
			item.setEntryClass(descriptor.getEntryClass());
			item.setEditorJs(descriptor.getEditorJs());
			item.setPermissions(descriptor.getPermissions());
		}
		String error = state.getError();
		if (missing) {
			item.setStatus("missing");
			item.setLifecycle("FAILED");
			item.setError(error == null ? "插件目录缺失" : error);
		} else if (descriptor == null) {
			item.setStatus("failed");
			item.setLifecycle("FAILED");
			item.setError(error == null ? "插件描述文件缺失或损坏" : error);
		} else if (error != null && !loadedStarted(state.getId())) {
			item.setStatus("failed");
			item.setError(error);
		} else if (state.isEnabled() && loadedStarted(state.getId())) {
			item.setStatus("enabled");
			item.setError(null);
		} else {
			item.setStatus("disabled");
			item.setError(error);
		}
		return item;
	}

	private void moveInto(Path source, Path target) throws IOException {
		Path parent = target.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		try {
			Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception atomicError) {
			PluginPackageReader.deleteRecursively(target);
			Files.move(source, target);
		}
	}

	private String rootMessage(Throwable throwable) {
		Throwable current = throwable;
		while (current.getCause() != null && current.getCause() != current) {
			current = current.getCause();
		}
		String message = current.getMessage();
		if (message == null || message.isBlank()) {
			message = throwable.getMessage();
		}
		return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message;
	}

	static boolean versionSatisfies(String requirement, String actual) {
		if (requirement == null || requirement.isBlank() || "*".equals(requirement.trim())) {
			return true;
		}
		if (actual == null || actual.isBlank()) {
			return false;
		}
		String req = requirement.trim();
		try {
			if (req.startsWith(">=")) {
				return compareVersion(actual, req.substring(2).trim()) >= 0;
			}
			if (req.startsWith(">")) {
				return compareVersion(actual, req.substring(1).trim()) > 0;
			}
			if (req.startsWith("<=")) {
				return compareVersion(actual, req.substring(2).trim()) <= 0;
			}
			if (req.startsWith("<")) {
				return compareVersion(actual, req.substring(1).trim()) < 0;
			}
			if (req.startsWith("^")) {
				String base = req.substring(1).trim();
				if (compareVersion(actual, base) < 0) {
					return false;
				}
				int[] baseParts = parseVersion(base);
				int[] actualParts = parseVersion(actual);
				return baseParts.length == 0 || actualParts.length == 0 || baseParts[0] == actualParts[0];
			}
			if (req.startsWith("~")) {
				String base = req.substring(1).trim();
				if (compareVersion(actual, base) < 0) {
					return false;
				}
				int[] baseParts = parseVersion(base);
				int[] actualParts = parseVersion(actual);
				return baseParts.length < 2 || actualParts.length < 2 || (baseParts[0] == actualParts[0] && baseParts[1] == actualParts[1]);
			}
			return compareVersion(actual, req) == 0;
		} catch (Exception e) {
			return false;
		}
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

	private static class LoadedPlugin {

		String id;

		String version;

		Path dir;

		PluginDescriptor descriptor;

		PluginClassLoader classLoader;

		PluginContextImpl context;

		MagicApiPlugin instance;

		Plugin runtimePlugin;
	}
}

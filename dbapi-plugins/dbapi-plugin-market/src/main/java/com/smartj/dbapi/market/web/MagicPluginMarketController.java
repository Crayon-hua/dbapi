package com.smartj.dbapi.market.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import com.smartj.dbapi.core.annotation.Valid;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.exception.InvalidArgumentException;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.core.web.MagicController;
import com.smartj.dbapi.core.web.MagicExceptionHandler;
import com.smartj.dbapi.market.core.PluginManager;
import com.smartj.dbapi.market.core.PluginRepositoryClient;
import com.smartj.dbapi.market.model.InstalledPlugin;
import com.smartj.dbapi.market.model.RepositoryPlugin;

import java.io.IOException;
import java.util.List;

/**
 * 插件市场工作台接口。
 */
public class MagicPluginMarketController extends MagicController implements MagicExceptionHandler {

	private final PluginManager pluginManager;

	private final PluginRepositoryClient repositoryClient;

	public MagicPluginMarketController(MagicConfiguration configuration, PluginManager pluginManager, PluginRepositoryClient repositoryClient) {
		super(configuration);
		this.pluginManager = pluginManager;
		this.repositoryClient = repositoryClient;
	}

	@GetMapping("/plugin/list")
	@ResponseBody
	@Valid
	public JsonBean<List<InstalledPlugin>> list() {
		return new JsonBean<>(pluginManager.list());
	}

	@PostMapping("/plugin/install")
	@ResponseBody
	@Valid
	public JsonBean<InstalledPlugin> install(@RequestParam(value = "file", required = false) MultipartFile file,
											 @RequestParam(value = "id", required = false) String id,
											 @RequestParam(value = "version", required = false) String version) throws IOException {
		byte[] bytes;
		String source;
		if (file != null && !file.isEmpty()) {
			bytes = file.getBytes();
			source = "upload:" + file.getOriginalFilename();
		} else if (id != null && !id.isBlank()) {
			RepositoryPlugin plugin = repositoryClient.find(id, version);
			bytes = repositoryClient.download(plugin);
			source = "repository:" + plugin.getId() + "@" + plugin.getVersion();
		} else {
			throw new com.smartj.dbapi.core.exception.InvalidArgumentException(
					new com.smartj.dbapi.core.model.JsonCode(-1, "请上传插件包或指定仓库插件ID"));
		}
		return new JsonBean<>(pluginManager.install(bytes, source));
	}

	@PostMapping("/plugin/{id}/enable")
	@ResponseBody
	@Valid
	public JsonBean<InstalledPlugin> enable(@PathVariable("id") String id) {
		return new JsonBean<>(pluginManager.enable(id));
	}

	@PostMapping("/plugin/{id}/disable")
	@ResponseBody
	@Valid
	public JsonBean<InstalledPlugin> disable(@PathVariable("id") String id) {
		return new JsonBean<>(pluginManager.disable(id));
	}

	@PostMapping("/plugin/{id}/upgrade")
	@ResponseBody
	@Valid
	public JsonBean<InstalledPlugin> upgrade(@PathVariable("id") String id,
											 @RequestParam(value = "file", required = false) MultipartFile file,
											 @RequestParam(value = "version", required = false) String version) throws IOException {
		byte[] bytes;
		String source;
		if (file != null && !file.isEmpty()) {
			bytes = file.getBytes();
			source = "upload:" + file.getOriginalFilename();
		} else {
			RepositoryPlugin plugin = repositoryClient.find(id, version);
			bytes = repositoryClient.download(plugin);
			source = "repository:" + plugin.getId() + "@" + plugin.getVersion();
		}
		return new JsonBean<>(pluginManager.upgrade(id, bytes, source));
	}

	@PostMapping("/plugin/{id}/uninstall")
	@ResponseBody
	@Valid
	public JsonBean<Boolean> uninstall(@PathVariable("id") String id) {
		pluginManager.uninstall(id);
		return new JsonBean<>(true);
	}

	@GetMapping("/plugin/repository/list")
	@ResponseBody
	@Valid
	public JsonBean<List<RepositoryPlugin>> repositoryList() {
		return new JsonBean<>(repositoryClient.list());
	}

	@GetMapping(value = "/plugin/{id}/editor.js", produces = "application/javascript;charset=UTF-8")
	@ResponseBody
	@Valid(requireLogin = false)
	public byte[] editorScript(@PathVariable("id") String id) {
		byte[] script = pluginManager.readEditorScript(id);
		return script == null ? new byte[0] : script;
	}
}

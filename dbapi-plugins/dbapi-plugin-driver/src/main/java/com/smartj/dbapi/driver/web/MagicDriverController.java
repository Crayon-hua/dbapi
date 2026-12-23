package com.smartj.dbapi.driver.web;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.model.JsonBean;
import com.smartj.dbapi.core.model.JsonCode;
import com.smartj.dbapi.core.web.MagicController;
import com.smartj.dbapi.core.web.MagicExceptionHandler;
import com.smartj.dbapi.driver.model.DriverInfo;
import com.smartj.dbapi.driver.service.DriverService;
import com.smartj.dbapi.utils.JsonUtils;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class MagicDriverController extends MagicController implements MagicExceptionHandler {

	private final DriverService driverService;

	public MagicDriverController(MagicConfiguration configuration, DriverService driverService) {
		super(configuration);
		this.driverService = driverService;
	}

	@GetMapping("/driver/page")
	@ResponseBody
	public JsonBean<Map<String, Object>> page(String keyword, String status, Integer source, Integer current, Integer size) {
		return new JsonBean<>(driverService.page(keyword, status, source,
				current == null ? 1 : current, size == null ? 20 : size));
	}

	@GetMapping("/driver/list")
	@ResponseBody
	public JsonBean<List<DriverInfo>> list() {
		return new JsonBean<>(driverService.all());
	}

	@GetMapping("/driver/detail")
	@ResponseBody
	public JsonBean<DriverInfo> detail(String id) {
		DriverInfo info = driverService.findById(id);
		notNull(info, new JsonCode(-1, "驱动不存在"));
		return new JsonBean<>(driverService.decorate(info));
	}

	@PostMapping("/driver/sync-catalog")
	@ResponseBody
	public JsonBean<List<DriverInfo>> syncCatalog() {
		return new JsonBean<>(driverService.syncCatalog());
	}

	@PostMapping("/driver/download")
	@ResponseBody
	public JsonBean<DriverInfo> download(@RequestBody DriverDownloadRequest request) {
		return new JsonBean<>(driverService.download(request));
	}

	@PostMapping("/driver/upload")
	@ResponseBody
	public JsonBean<DriverInfo> upload(@RequestParam(value = "info", required = false) String infoJson,
									   @RequestParam(value = "file", required = false) MultipartFile file) throws IOException {
		notNull(file, new JsonCode(-1, "请上传驱动文件"));
		isTrue(!file.isEmpty(), new JsonCode(-1, "驱动文件不能为空"));
		DriverInfo info = StringUtils.isBlank(infoJson) ? null : JsonUtils.readValue(infoJson, DriverInfo.class);
		notNull(info, new JsonCode(-1, "驱动描述不能为空"));
		return new JsonBean<>(driverService.upload(info, file.getBytes(), file.getOriginalFilename()));
	}

	@PutMapping("/driver/update")
	@ResponseBody
	public JsonBean<DriverInfo> update(@RequestBody DriverInfo request) {
		return new JsonBean<>(driverService.update(request));
	}

	@PostMapping("/driver/{id}/enable")
	@ResponseBody
	public JsonBean<DriverInfo> enable(@PathVariable("id") String id) {
		return new JsonBean<>(driverService.enable(id));
	}

	@PostMapping("/driver/{id}/disable")
	@ResponseBody
	public JsonBean<DriverInfo> disable(@PathVariable("id") String id) {
		return new JsonBean<>(driverService.disable(id));
	}

	@DeleteMapping("/driver")
	@ResponseBody
	public JsonBean<Integer> delete(@RequestBody List<String> ids, Boolean force) {
		return new JsonBean<>(driverService.delete(ids, Boolean.TRUE.equals(force)));
	}
}

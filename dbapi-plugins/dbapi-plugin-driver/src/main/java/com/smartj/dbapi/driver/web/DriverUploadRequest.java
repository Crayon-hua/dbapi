package com.smartj.dbapi.driver.web;

import org.springframework.web.multipart.MultipartFile;
import com.smartj.dbapi.driver.model.DriverInfo;

public class DriverUploadRequest {

	private DriverInfo info;

	private MultipartFile file;

	public DriverInfo getInfo() {
		return info;
	}

	public void setInfo(DriverInfo info) {
		this.info = info;
	}

	public MultipartFile getFile() {
		return file;
	}

	public void setFile(MultipartFile file) {
		this.file = file;
	}
}

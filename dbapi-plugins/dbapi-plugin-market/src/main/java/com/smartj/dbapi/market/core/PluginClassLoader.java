package com.smartj.dbapi.market.core;

import java.net.URL;
import java.net.URLClassLoader;

/**
 * 插件类加载器：插件自身及依赖 jar 子优先，核心/框架类委托父加载器。
 */
public class PluginClassLoader extends URLClassLoader {

	private static final String[] PARENT_FIRST_PREFIXES = {
			"java.",
			"javax.",
			"jakarta.",
			"jdk.",
			"sun.",
			"org.springframework.",
			"com.smartj.dbapi.",
			"org.ssssssss.script.",
			"org.slf4j.",
			"ch.qos.logback.",
			"com.fasterxml.jackson.",
			"org.apache.commons."
	};

	public PluginClassLoader(URL[] urls, ClassLoader parent) {
		super(urls, parent);
	}

	private boolean isParentFirst(String name) {
		for (String prefix : PARENT_FIRST_PREFIXES) {
			if (name.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
		synchronized (getClassLoadingLock(name)) {
			Class<?> clazz = findLoadedClass(name);
			if (clazz == null) {
				if (isParentFirst(name)) {
					clazz = getParent().loadClass(name);
				} else {
					try {
						clazz = findClass(name);
					} catch (ClassNotFoundException e) {
						clazz = getParent().loadClass(name);
					}
				}
			}
			if (resolve) {
				resolveClass(clazz);
			}
			return clazz;
		}
	}
}

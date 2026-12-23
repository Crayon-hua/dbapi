package com.smartj.dbapi.driver.store;

import java.io.Closeable;
import java.net.URL;
import java.net.URLClassLoader;

/**
 * child-first 类加载器：驱动 jar 优先于应用类路径加载，隔离驱动 shaded 依赖与应用的冲突。
 */
public class ChildFirstClassLoader extends URLClassLoader implements Closeable {

	static {
		ClassLoader.registerAsParallelCapable();
	}

	public ChildFirstClassLoader(URL[] urls, ClassLoader parent) {
		super(urls, parent);
	}

	@Override
	protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
		synchronized (getClassLoadingLock(name)) {
			Class<?> loaded = findLoadedClass(name);
			if (loaded == null) {
				if (shouldDelegate(name)) {
					loaded = getParent().loadClass(name);
				} else {
					try {
						loaded = findClass(name);
					} catch (ClassNotFoundException e) {
						loaded = getParent().loadClass(name);
					}
				}
			}
			if (resolve) {
				resolveClass(loaded);
			}
			return loaded;
		}
	}

	@Override
	public URL getResource(String name) {
		URL url = findResource(name);
		return url != null ? url : super.getResource(name);
	}

	private static boolean shouldDelegate(String name) {
		return name.startsWith("java.")
				|| name.startsWith("javax.sql.")
				|| name.equals("javax.naming.Context")
				|| name.startsWith("com.sun.");
	}

	@Override
	public void close() {
		try {
			super.close();
		} catch (Exception ignored) {
			// ignore
		}
	}
}

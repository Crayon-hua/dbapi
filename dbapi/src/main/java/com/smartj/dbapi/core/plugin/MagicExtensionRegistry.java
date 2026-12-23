package com.smartj.dbapi.core.plugin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.smartj.dbapi.core.config.MagicAPIProperties;
import com.smartj.dbapi.core.config.MagicConfiguration;
import com.smartj.dbapi.core.event.EventAction;
import com.smartj.dbapi.core.event.FileEvent;
import com.smartj.dbapi.core.event.GroupEvent;
import com.smartj.dbapi.core.event.MagicEvent;
import com.smartj.dbapi.core.interceptor.RequestInterceptor;
import com.smartj.dbapi.core.model.Group;
import com.smartj.dbapi.core.model.MagicEntity;
import com.smartj.dbapi.core.model.TreeNode;
import com.smartj.dbapi.core.service.MagicDynamicRegistry;
import com.smartj.dbapi.core.service.MagicResourceService;
import com.smartj.dbapi.core.service.MagicResourceStorage;
import com.smartj.dbapi.ext.audit.AuditSink;
import com.smartj.dbapi.modules.db.SQLModule;
import com.smartj.dbapi.modules.db.dialect.Dialect;
import com.smartj.dbapi.modules.db.inteceptor.SQLInterceptor;
import com.smartj.dbapi.utils.Mapping;
import org.ssssssss.script.MagicResourceLoader;
import org.ssssssss.script.MagicScriptEngine;
import org.ssssssss.script.functions.ExtensionMethod;
import org.ssssssss.script.reflection.JavaInvoker;
import org.ssssssss.script.reflection.JavaReflection;
import org.ssssssss.script.reflection.MethodInvoker;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行时扩展注册中心：为动态插件提供可撤销的模块/函数/扩展/资源类型等能力。
 */
public class MagicExtensionRegistry {

	private static final Logger logger = LoggerFactory.getLogger(MagicExtensionRegistry.class);

	private final ApplicationContext applicationContext;

	private final ObjectProvider<MagicConfiguration> configurationProvider;

	private final MagicResourceService magicResourceService;

	private final ObjectProvider<SQLModule> sqlModuleProvider;

	private final MagicAPIProperties properties;

	private final Map<String, List<MagicDynamicRegistry<? extends MagicEntity>>> resourceRegistries = new ConcurrentHashMap<>();

	public MagicExtensionRegistry(ApplicationContext applicationContext,
								  ObjectProvider<MagicConfiguration> configurationProvider,
								  MagicResourceService magicResourceService,
								  ObjectProvider<SQLModule> sqlModuleProvider,
								  MagicAPIProperties properties) {
		this.applicationContext = applicationContext;
		this.configurationProvider = configurationProvider;
		this.magicResourceService = magicResourceService;
		this.sqlModuleProvider = sqlModuleProvider;
		this.properties = properties;
	}

	public AutoCloseable registerScriptModule(String name, Object module, boolean autoImport) {
		Objects.requireNonNull(name, "模块名不能为空");
		Objects.requireNonNull(module, "模块不能为空");
		MagicResourceLoader.addModule(name, module);
		if (autoImport) {
			MagicScriptEngine.addDefaultImport(name, module);
		}
		return () -> {
			Map<String, Object> modules = staticMap(MagicResourceLoader.class, "MODULES");
			if (modules != null) {
				modules.remove(name, module);
			}
			if (autoImport) {
				MagicScriptEngine.getDefaultImports().remove(name, module);
			}
		};
	}

	public AutoCloseable registerFunction(Object function) {
		Objects.requireNonNull(function, "函数对象不能为空");
		JavaReflection.registerFunction(function);
		return () -> {
			List<JavaInvoker<Method>> functions = JavaReflection.getFunctions();
			synchronized (functions) {
				functions.removeIf(it -> it.getDefaultTarget() == function);
			}
		};
	}

	public AutoCloseable registerExtension(Object extension) {
		if (!(extension instanceof ExtensionMethod)) {
			throw new IllegalArgumentException("扩展方法需实现 " + ExtensionMethod.class.getName());
		}
		ExtensionMethod extensionMethod = (ExtensionMethod) extension;
		List<Class<?>> supports = extensionMethod.supports();
		if (supports == null || supports.isEmpty()) {
			throw new IllegalArgumentException("扩展方法未声明支持的类");
		}
		for (Class<?> support : supports) {
			JavaReflection.registerMethodExtension(support, extension);
		}
		return () -> {
			Map<Class<?>, List<Class<?>>> extensionMap = JavaReflection.getExtensionMap();
			Map<Class<?>, Map<String, List<JavaInvoker<Method>>>> extensionCache = staticMap(JavaReflection.class, "EXTENSION_METHOD_CACHE");
			Map<Class<?>, Map<?, JavaInvoker<Method>>> methodCache = staticMap(JavaReflection.class, "METHOD_CACHE");
			Class<?> extensionClass = extension.getClass();
			java.util.Set<JavaInvoker<Method>> removedInvokers = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
			synchronized (extensionMap) {
				for (Class<?> support : supports) {
					List<Class<?>> classList = extensionMap.get(support);
					if (classList != null) {
						classList.removeIf(it -> it == extensionClass);
						if (classList.isEmpty()) {
							extensionMap.remove(support);
						}
					}
					if (extensionCache != null) {
						Map<String, List<JavaInvoker<Method>>> methodMap = extensionCache.get(support);
						if (methodMap != null) {
							for (List<JavaInvoker<Method>> invokers : methodMap.values()) {
								invokers.removeIf(invoker -> {
									if (matchesExtension(invoker, extension, extensionClass)) {
										removedInvokers.add(invoker);
										return true;
									}
									return false;
								});
							}
						}
					}
				}
			}
			if (methodCache != null) {
				for (Map<?, JavaInvoker<Method>> cache : methodCache.values()) {
					if (cache == null) {
						continue;
					}
					synchronized (cache) {
						cache.entrySet().removeIf(entry -> removedInvokers.contains(entry.getValue())
								|| matchesExtension(entry.getValue(), extension, extensionClass));
					}
				}
			}
		};
	}

	private static boolean matchesExtension(JavaInvoker<Method> invoker, Object extension, Class<?> extensionClass) {
		return invoker != null && (invoker.getDefaultTarget() == extension
				|| (invoker.getExecutable() != null && invoker.getExecutable().getDeclaringClass() == extensionClass));
	}

	public AutoCloseable registerResourceType(Object storageObject, Object registryObject) {
		if (!(storageObject instanceof MagicResourceStorage)) {
			throw new IllegalArgumentException("资源存储器需实现 " + MagicResourceStorage.class.getName());
		}
		if (!(registryObject instanceof MagicDynamicRegistry)) {
			throw new IllegalArgumentException("资源注册器需实现 " + MagicDynamicRegistry.class.getName());
		}
		@SuppressWarnings("unchecked")
		MagicResourceStorage<MagicEntity> storage = (MagicResourceStorage<MagicEntity>) storageObject;
		@SuppressWarnings("unchecked")
		MagicDynamicRegistry<MagicEntity> registry = (MagicDynamicRegistry<MagicEntity>) registryObject;
		String type = storage.folder();
		magicResourceService.registerStorage(storage);
		MagicConfiguration configuration = configurationProvider.getIfAvailable();
		if (configuration != null) {
			configuration.addMagicDynamicRegistry(registry);
		}
		resourceRegistries.computeIfAbsent(type, k -> new ArrayList<>()).add(registry);
		for (MagicEntity entity : collectEntities(type)) {
			try {
				registry.register(entity);
			} catch (Exception e) {
				logger.warn("插件资源注册失败：type={}, id={}", type, entity.getId(), e);
			}
		}
		return () -> {
			List<MagicDynamicRegistry<? extends MagicEntity>> registries = resourceRegistries.get(type);
			if (registries != null) {
				registries.remove(registry);
				if (registries.isEmpty()) {
					resourceRegistries.remove(type);
				}
			}
			for (MagicEntity entity : collectEntities(type)) {
				try {
					registry.unregister(entity);
				} catch (Exception ignored) {
				}
			}
			if (configuration != null) {
				configuration.removeMagicDynamicRegistry(registry);
			}
			magicResourceService.unregisterStorage(type);
		};
	}

	@SuppressWarnings("unchecked")
	private List<MagicEntity> collectEntities(String type) {
		List<MagicEntity> result = new ArrayList<>();
		try {
			TreeNode<Group> tree = magicResourceService.tree(type);
			if (tree != null) {
				for (Group group : tree.flat()) {
					if (group != null && type.equals(group.getType())) {
						result.addAll(magicResourceService.listFiles(group.getId()));
					}
				}
			}
		} catch (Exception e) {
			logger.debug("收集资源失败：type={}", type, e);
		}
		return result;
	}

	public AutoCloseable registerController(Object controller) {
		Objects.requireNonNull(controller, "控制器不能为空");
		RequestMappingHandlerMapping handlerMapping = applicationContext.getBean(RequestMappingHandlerMapping.class);
		Mapping.Registration registration = Mapping.create(handlerMapping, properties.getWeb()).registerControllerHandle(controller);
		return () -> registration.unregister();
	}

	public AutoCloseable registerRequestInterceptor(Object interceptor) {
		if (!(interceptor instanceof RequestInterceptor)) {
			throw new IllegalArgumentException("请求拦截器需实现 " + RequestInterceptor.class.getName());
		}
		RequestInterceptor requestInterceptor = (RequestInterceptor) interceptor;
		MagicConfiguration configuration = configurationProvider.getIfAvailable();
		if (configuration == null) {
			throw new IllegalStateException("MagicConfiguration 尚未初始化");
		}
		configuration.addRequestInterceptor(requestInterceptor);
		return () -> configuration.removeRequestInterceptor(requestInterceptor);
	}

	public AutoCloseable registerSqlInterceptor(Object interceptor) {
		if (!(interceptor instanceof SQLInterceptor)) {
			throw new IllegalArgumentException("SQL拦截器需实现 " + SQLInterceptor.class.getName());
		}
		SQLInterceptor sqlInterceptor = (SQLInterceptor) interceptor;
		SQLModule sqlModule = sqlModuleProvider.getIfAvailable();
		if (sqlModule == null) {
			throw new IllegalStateException("SQLModule 未初始化");
		}
		sqlModule.addSqlInterceptor(sqlInterceptor);
		return () -> sqlModule.removeSqlInterceptor(sqlInterceptor);
	}

	public AutoCloseable registerDialect(Object dialectObject) {
		if (!(dialectObject instanceof Dialect)) {
			throw new IllegalArgumentException("方言需实现 " + Dialect.class.getName());
		}
		Dialect dialect = (Dialect) dialectObject;
		SQLModule sqlModule = sqlModuleProvider.getIfAvailable();
		if (sqlModule == null) {
			throw new IllegalStateException("SQLModule 未初始化");
		}
		sqlModule.addDialect(dialect);
		return () -> sqlModule.removeDialect(dialect);
	}

	public AutoCloseable registerDriverDescriptor(Object info) {
		if (!(info instanceof MagicEntity)) {
			throw new IllegalArgumentException("驱动描述需继承 " + MagicEntity.class.getName());
		}
		MagicEntity entity = (MagicEntity) info;
		if (entity.getGroupId() == null) {
			entity.setGroupId("driver:0");
		}
		magicResourceService.saveFile(entity);
		return () -> {
			if (entity.getId() != null) {
				magicResourceService.delete(entity.getId());
			}
		};
	}

	public AutoCloseable registerAuditSink(AuditSink sink) {
		Objects.requireNonNull(sink, "审计Sink不能为空");
		Object recorder = findAuditRecorder();
		if (recorder == null) {
			logger.warn("未找到审计记录器，跳过审计 Sink 注册：{}", sink.name());
			return () -> {
			};
		}
		invokeRecorder(recorder, "registerSink", sink);
		return () -> {
			try {
				invokeRecorder(recorder, "unregisterSink", sink);
			} catch (Exception e) {
				logger.warn("注销审计 Sink 失败：{}", sink.name(), e);
			}
		};
	}

	private Object findAuditRecorder() {
		try {
			if (applicationContext.containsBean("auditRecorder")) {
				return applicationContext.getBean("auditRecorder");
			}
		} catch (Exception e) {
			logger.debug("获取 auditRecorder 失败", e);
		}
		return null;
	}

	private void invokeRecorder(Object recorder, String methodName, AuditSink sink) {
		try {
			Method method = recorder.getClass().getMethod(methodName, AuditSink.class);
			method.invoke(recorder, sink);
		} catch (Exception e) {
			throw new IllegalStateException("调用审计记录器方法 " + methodName + " 失败", e);
		}
	}

	@EventListener
	public void onFileEvent(FileEvent event) {
		List<MagicDynamicRegistry<? extends MagicEntity>> registries = resourceRegistries.get(event.getType());
		if (registries == null || registries.isEmpty() || event.getEntity() == null) {
			return;
		}
		for (MagicDynamicRegistry<? extends MagicEntity> registry : registries) {
			try {
				processEntity(registry, event.getAction(), event.getEntity());
			} catch (Exception e) {
				logger.warn("分发文件事件到插件注册器失败：type={}", event.getType(), e);
			}
		}
	}

	@EventListener
	public void onGroupEvent(GroupEvent event) {
		List<MagicDynamicRegistry<? extends MagicEntity>> registries = resourceRegistries.get(event.getType());
		if (registries == null || registries.isEmpty()) {
			return;
		}
		List<MagicEntity> entities = event.getEntities();
		if (entities == null) {
			return;
		}
		for (MagicDynamicRegistry<? extends MagicEntity> registry : registries) {
			try {
				for (MagicEntity entity : entities) {
					processEntity(registry, event.getAction(), entity);
				}
			} catch (Exception e) {
				logger.warn("分发分组事件到插件注册器失败：type={}", event.getType(), e);
			}
		}
	}

	@EventListener
	public void onClearEvent(MagicEvent event) {
		if (event.getAction() != EventAction.CLEAR) {
			return;
		}
		for (List<MagicDynamicRegistry<? extends MagicEntity>> registries : resourceRegistries.values()) {
			for (MagicDynamicRegistry<? extends MagicEntity> registry : registries) {
				if (!(registry instanceof com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry)) {
					continue;
				}
				try {
					@SuppressWarnings("unchecked")
					com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry<MagicEntity> abstractRegistry =
							(com.smartj.dbapi.core.service.AbstractMagicDynamicRegistry<MagicEntity>) registry;
					for (MagicEntity entity : abstractRegistry.mappings()) {
						abstractRegistry.unregister(entity);
					}
				} catch (Exception ignored) {
				}
			}
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void processEntity(MagicDynamicRegistry registry, EventAction action, MagicEntity entity) {
		if (entity == null) {
			return;
		}
		if (action == EventAction.DELETE) {
			registry.unregister(entity);
		} else {
			registry.register(entity);
		}
	}

	@SuppressWarnings("unchecked")
	public void purgeClassLoader(ClassLoader classLoader) {
		if (classLoader == null) {
			return;
		}
		try {
			Map<Class<?>, Map<String, Field>> fieldCache = staticMap(JavaReflection.class, "FIELD_CACHE");
			if (fieldCache != null) {
				fieldCache.entrySet().removeIf(entry -> isFromLoader(entry.getKey(), classLoader));
				for (Map<String, Field> cache : fieldCache.values()) {
					if (cache == null) {
						continue;
					}
					synchronized (cache) {
						cache.entrySet().removeIf(entry -> entry.getValue() != null
								&& isFromLoader(entry.getValue().getDeclaringClass(), classLoader));
					}
				}
			}
			Map<Class<?>, Map<String, List<JavaInvoker<Method>>>> extensionCache = staticMap(JavaReflection.class, "EXTENSION_METHOD_CACHE");
			if (extensionCache != null) {
				extensionCache.entrySet().removeIf(entry -> isFromLoader(entry.getKey(), classLoader));
				for (Map<String, List<JavaInvoker<Method>>> cache : extensionCache.values()) {
					if (cache == null) {
						continue;
					}
					for (List<JavaInvoker<Method>> invokers : cache.values()) {
						invokers.removeIf(invoker -> invokerFromLoader(invoker, classLoader));
					}
				}
			}
			Map<Class<?>, Map<?, JavaInvoker<Method>>> methodCache = staticMap(JavaReflection.class, "METHOD_CACHE");
			if (methodCache != null) {
				methodCache.entrySet().removeIf(entry -> isFromLoader(entry.getKey(), classLoader));
				for (Map<?, JavaInvoker<Method>> cache : methodCache.values()) {
					if (cache == null) {
						continue;
					}
					synchronized (cache) {
						cache.entrySet().removeIf(entry -> invokerFromLoader(entry.getValue(), classLoader));
					}
				}
			}
			Map<Class<?>, List<Class<?>>> extensionMap = JavaReflection.getExtensionMap();
			extensionMap.entrySet().removeIf(entry -> isFromLoader(entry.getKey(), classLoader));
			for (List<Class<?>> classes : extensionMap.values()) {
				classes.removeIf(clazz -> isFromLoader(clazz, classLoader));
			}
			List<JavaInvoker<Method>> functions = JavaReflection.getFunctions();
			synchronized (functions) {
				functions.removeIf(invoker -> invokerFromLoader(invoker, classLoader));
			}
		} catch (Exception e) {
			logger.warn("清理插件类加载器缓存失败", e);
		}
	}

	private boolean isFromLoader(Class<?> clazz, ClassLoader classLoader) {
		return clazz != null && clazz.getClassLoader() == classLoader;
	}

	private boolean invokerFromLoader(JavaInvoker<Method> invoker, ClassLoader classLoader) {
		if (invoker == null) {
			return false;
		}
		if (invoker.getExecutable() != null && isFromLoader(invoker.getExecutable().getDeclaringClass(), classLoader)) {
			return true;
		}
		Object defaultTarget = invoker.getDefaultTarget();
		return defaultTarget != null && isFromLoader(defaultTarget.getClass(), classLoader);
	}

	@SuppressWarnings("unchecked")
	private <T> T staticMap(Class<?> owner, String fieldName) {
		try {
			Field field = owner.getDeclaredField(fieldName);
			field.setAccessible(true);
			return (T) field.get(null);
		} catch (Exception e) {
			logger.warn("无法访问 {}.{}", owner.getName(), fieldName, e);
			return null;
		}
	}
}

# dbapi

dbapi 是一个基于 Java 的接口快速开发与数据服务开放平台：通过内置 Web 工作台在线编写接口脚本，保存后自动映射为 HTTP 接口，无需定义 Controller、Service、Dao、Mapper 等 Java 对象即可完成常见 API 开发。项目在 [magic-api](https://github.com/ssssssss-team/magic-api) 基础上重构与扩展，使用 magic-script 作为脚本引擎。

## 特性

- 支持 MySQL、MariaDB、Oracle、DB2、PostgreSQL、SQLServer 等支持 JDBC 规范的数据库
- 支持非关系型数据库 Redis、MongoDB、Elasticsearch、Nebula Graph
- 支持分页查询、自定义分页查询、SQL 缓存与 SQL 方言适配
- 支持多数据源配置，支持在线配置数据源与运行时动态修改数据源
- 支持集群部署、接口自动同步、远程推送
- 支持自定义 JSON 结果与自定义分页结果
- 支持接口权限配置、拦截器、请求/响应扩展
- 支持 Swagger / OpenAPI 接口文档生成
- 基于 magic-script 动态编译，无需重启、实时发布
- 支持 Linq 式查询、数据库事务、脚本拼接与占位符语法
- 支持文件上传下载、输出图片
- 支持脚本历史版本对比与恢复
- 支持脚本代码自动提示、参数提示、悬浮提示、错误提示
- 支持导入 Spring 中的 Bean 与 Java 中的类
- 支持在线调试
- 支持自定义工具类、自定义模块包、自定义类型扩展、自定义列名转换

### 平台扩展能力（插件）

- **项目管理**：以项目为单位统一管理数据源与响应格式，支持 `/p/{projectCode}/...` 路径前缀路由
- **动态数据源驱动**：国产/信创数据库驱动在线下载或离线导入，运行时动态加载
- **数据权限与审计**：基于元数据的行级/列级数据权限，审计日志支持数据库表及 SPI 扩展
- **MCP 服务**：接口可通过 MCP 协议对外提供服务（默认关闭，按需开启）
- **插件市场**：插件动态安装、启停、卸载、升级
- **定时任务**：内置任务调度能力
- **Git 存储**：接口资源可保存到 Git 仓库

## 模块说明

| 模块 | 说明 |
|---|---|
| `dbapi` | 核心引擎：脚本执行、接口注册、资源存储、扩展点 |
| `dbapi-ext-api` | 稳定 SPI 接口、DTO、枚举、注解 |
| `dbapi-spring-boot-starter` | Spring Boot 自动装配 |
| `dbapi-editor` | Web 工作台静态资源打包 |
| `dbapi-servlet` | Servlet 适配（含 `dbapi-servlet-jakarta`） |
| `dbapi-plugins` | 功能插件集合（驱动、项目、数据权限、审计、MCP、插件市场、任务、Redis、MongoDB、Elasticsearch、Nebula、Git 等） |
| `dbapi-app` | 可运行的示例/启动应用 |

## 快速开始

### Maven 引入

```xml
<dependency>
    <groupId>com.smartj.dbapi</groupId>
    <artifactId>dbapi-spring-boot-starter</artifactId>
    <version>2.2.2</version>
</dependency>
```

### 修改 application.yml（或 application.properties）

```yaml
dbapi:
  web: /dbapi/web              # Web 工作台入口
  resource:
    location: /data/dbapi      # 文件存储位置；以 classpath 开头时为只读模式
```

或使用 properties：

```properties
dbapi.web=/dbapi/web
dbapi.resource.location=/data/dbapi
```

### 在线编辑

启动应用后访问 `http://localhost:PORT/dbapi/web` 进行接口编写与调试。

## 构建

```bash
mvn -DskipTests -Dexec.skip=true clean install
```

> `-Dexec.skip=true` 用于跳过部分插件前端控制台脚本的 npm 构建。

## 文档

- 架构与扩展说明见 `docs/架构与扩展指南.md`
- 平台扩展与信创改造方案见 `docs/信创改造与平台扩展方案.md`
- 数据库表结构见 `deploy/init/mysql/01-schema.sql`

## 许可证与致谢

本项目基于 [magic-api](https://github.com/ssssssss-team/magic-api)（Copyright (c) 2020 小东，MIT License）改造而来，采用 MIT License 开源。原始版权声明与许可证全文保留在 [LICENSE](LICENSE) 中，修改与来源说明见 [NOTICE](NOTICE)。

运行时脚本引擎使用 [magic-script](https://gitee.com/ssssssss-team/magic-script)。

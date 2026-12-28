# dbapi

dbapi 是一个基于 Java 的接口快速开发与数据服务开放平台：通过内置 Web 工作台在线编写接口脚本，保存后自动映射为 HTTP 接口，无需定义 Controller、Service、Dao、Mapper 等 Java 对象即可完成常见 API 开发。项目在 [magic-api](https://github.com/ssssssss-team/magic-api) 基础上重构与扩展，使用 magic-script 作为脚本引擎，面向信创环境与平台化扩展场景持续演进。

## 技术栈与运行要求

| 项目 | 版本 / 说明 |
|---|---|
| JDK | **21+**（编译与运行均要求 Java 21） |
| Spring Boot | **4.0.10** |
| Servlet 容器 | Jakarta Servlet 6.1（Tomcat 11 / `dbapi-servlet-jakarta`） |
| 脚本引擎 | magic-script 1.9.0 |
| 构建工具 | Maven 3.9+ |
| 元数据存储 | 默认 MySQL / MariaDB（可切换 file、redis、git 等资源存储） |
| 前端控制台 | Vue 3 + Vite + Element Plus（独立工程 `dbapi-console`） |

## 特性

- 支持 MySQL、MariaDB、Oracle、DB2、PostgreSQL、SQLServer 等支持 JDBC 规范的数据库
- 支持非关系型数据库 Redis、MongoDB、Elasticsearch、Nebula Graph
- 支持分页查询、自定义分页查询、SQL 缓存与 SQL 方言适配
- 支持多数据源配置，支持在线配置数据源与运行时动态修改数据源
- 支持集群部署、接口自动同步、远程推送
- 支持自定义 JSON 结果与自定义分页结果
- 支持接口权限配置、拦截器、请求/响应扩展
- 支持 Swagger / OpenAPI 接口文档生成（支持按项目拆分文档）
- 基于 magic-script 动态编译，无需重启、实时发布
- 支持 Linq 式查询、数据库事务、脚本拼接与占位符语法
- 支持文件上传下载、输出图片
- 支持脚本历史版本对比与恢复
- 支持脚本代码自动提示、参数提示、悬浮提示、错误提示
- 支持导入 Spring 中的 Bean 与 Java 中的类
- 支持在线调试
- 支持自定义工具类、自定义模块包、自定义类型扩展、自定义列名转换
- 支持 MCP（Model Context Protocol）服务，接口可作为 AI 工具对外提供

### 平台扩展能力（插件）

- **项目管理**：以项目为单位统一管理接口、数据源与响应格式，支持 `/p/{projectCode}/...` 路径前缀路由，项目级 OpenAPI 与 MCP 端点
- **动态数据源驱动**：国产/信创数据库驱动在线下载或离线导入，运行时动态加载，无需修改 pom、无需重启
- **数据权限与元数据**：基于元数据的行级/列级数据权限，支持 SQL 改写、列脱敏、失败拒绝策略
- **审计日志**：支持数据库表及 SPI 扩展 Sink，异步批量落库、SQL 记录与保留天数配置
- **MCP 服务**：接口可通过 MCP 协议对外提供服务（默认端点 `/mcp`，项目端点 `/{basePath}/mcp`，可配置开关）
- **插件市场**：插件动态安装、启停、卸载、升级
- **定时任务**：内置任务调度能力
- **Git 存储**：接口资源可保存到 Git 仓库

## 信创数据库支持

dbapi 针对国产/信创数据库提供「内置方言目录 + 运行时动态驱动」两层支持：

- **内置方言目录（`BuiltinDrivers`）**：内置 MySQL、PostgreSQL、Oracle、SQL Server、**达梦 DM**、**人大金仓 KingbaseES**、**神通数据库**、**南大通用 GBase**、**OceanBase**、**TiDB**、**openGauss**、**Hive** 等方言描述，包含驱动类、JDBC URL 模板、默认端口、标识符引号、连接校验语句、系统库清单与 SQL 方言类型。
- **动态驱动管理（`dbapi-plugin-driver`）**：支持从 Maven 仓库在线下载驱动，或在离线环境上传 jar/zip 包；驱动以独立 ClassLoader 运行时加载、启用、停用与切换，支持 SHA-256 校验与大小限制，安装重启后自动恢复。

相关配置：

```yaml
dbapi:
  driver:
    root: ${user.home}/.dbapi/drivers   # 驱动本地存放根目录
    repos:
      - https://repo1.maven.org/maven2
      - https://maven.aliyun.com/repository/public
    allow-upload: true                  # 允许离线上传驱动包
    allow-download: true                # 允许在线下载驱动
    verify-sha256: true                 # 校验驱动包 SHA-256
    max-size: 100MB
```

> 提示：国产数据库不同版本间 JDBC 行为存在差异，生产接入前建议在目标数据库实际版本上验证连接、分页与方言适配效果。内网/离线环境可关闭在线下载，使用工作台上传驱动包。

## 模块说明

| 模块 | 说明 |
|---|---|
| `dbapi` | 核心引擎：脚本执行、接口注册、资源存储、扩展点 |
| `dbapi-ext-api` | 稳定 SPI 接口、DTO、枚举、注解 |
| `dbapi-spring-boot-starter` | Spring Boot 自动装配 |
| `dbapi-editor` | Web 工作台静态资源打包 |
| `dbapi-servlet` | Servlet 适配（含 `dbapi-servlet-jakarta`） |
| `dbapi-plugins` | 功能插件集合（驱动、项目、数据权限、审计、MCP、插件市场、任务、Redis、MongoDB、Elasticsearch、Nebula、Git 等） |
| `dbapi-app` | 可运行的示例/启动应用（默认端口 8888） |
| `dbapi-console` | Web 工作台前端源码（独立 Git 仓库，构建产物同步至 `dbapi-editor`） |
| `deploy` | Docker 部署配置与初始化 SQL 脚本 |

## 本地运行

### 1. 环境准备

- JDK 21+（`java -version` 确认为 21 及以上）
- Maven 3.9+
- MySQL 8.x（作为默认元数据库；如仅体验也可将资源存储改为 `file`）
- Node.js 18+（仅重新构建工作台前端时需要）

### 2. 初始化数据库

```sql
CREATE DATABASE dbapi DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

```bash
mysql -u root -p dbapi < deploy/init/mysql/01-schema.sql
```

脚本会创建资源存储表 `dbapi_api_file`、项目表 `dbapi_project`、审计日志表 `dbapi_audit_log` 等基础表结构。

### 3. 配置环境变量

`dbapi-app/src/main/resources/application.yml` 已通过环境变量注入敏感配置，本地启动前设置（示例使用 Git Bash）：

```bash
export DBAPI_DATASOURCE_URL='jdbc:mysql://localhost:3306/dbapi?allowMultiQueries=true&useUnicode=true&characterEncoding=UTF-8'
export DBAPI_DATASOURCE_USERNAME=root
export DBAPI_DATASOURCE_PASSWORD=your_password
export DBAPI_ADMIN_USERNAME=admin
export DBAPI_ADMIN_PASSWORD=your_admin_password
export DBAPI_SECRET_KEY=                 # 可选，远程推送密钥
```

未设置 `DBAPI_ADMIN_PASSWORD` 时工作台登录密码默认为空，建议本地也显式设置。

### 4. 构建并启动后端

```bash
# 在 dbapi 仓库根目录执行
mvn -DskipTests -Dexec.skip=true clean install

# 启动应用（内置已构建好的 Web 工作台）
java -jar dbapi-app/target/dbapi-app-2.0.0.jar
```

> `-Dexec.skip=true` 用于跳过部分插件前端控制台脚本的 npm 构建。首次构建或修改插件前端后可按需去掉。

启动后访问：

- Web 工作台：`http://localhost:8888/dbapi/web`
- 接口前缀：`http://localhost:8888/api/v1`
- 默认 MCP 端点：`POST http://localhost:8888/mcp`（项目端点为 `POST http://localhost:8888/{basePath}/mcp`）

### 5. 前端工作台开发（可选）

`dbapi-editor` 中已包含构建产物，仅开发前端时使用：

```bash
cd ../dbapi-console
npm install
npm run dev        # 按 dbapi-console/README.md 调整 App.vue 中的后端地址
```

修改完成后构建并同步到后端资源目录，再重新构建后端：

```bash
npm run build
# 将 dist 目录内容复制到 dbapi/dbapi-editor/src/main/resources/dbapi-editor
```

### 6. 使用 Docker 快速启动（可选）

```bash
cd deploy
cp .env.example .env
# 修改 .env 中的数据库密码、工作台密码等
docker compose up -d --build
```

详细说明见 [deploy/README.md](deploy/README.md)。

## Maven 引入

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
    type: database             # 资源存储：file / database / redis / git / 自定义
    tableName: dbapi_api_file  # 数据库存储时的表名
    prefix: /dbapi             # key 前缀
    readonly: false            # 是否只读模式
```

或使用 properties：

```properties
dbapi.web=/dbapi/web
dbapi.resource.type=file
dbapi.resource.location=/data/dbapi
```

### 在线编辑

启动应用后访问 `http://localhost:PORT/dbapi/web` 进行接口编写与调试。

## 演进方向（路线图）

以下能力已具备基础实现或骨架，后续将持续完善并扩展生态：

- **审计能力**：完善审计查询、导出、归档与分区策略，支持文件 / SIEM 等更多 `AuditSink` 实现、敏感操作同步落库、权限拒绝事件追踪与合规报表
- **插件市场与插件生态**：在现有本地插件安装/启停/卸载/升级基础上，完善远程插件仓库、插件签名校验、权限声明与隔离、依赖管理、版本升级与节点间统一分发
- **信创生态**：持续扩充国产数据库方言与驱动目录，补充达梦/Kingbase 等特有色法的兼容性测试与适配，完善离线驱动包管理
- **AI 与开放协议生态**：完善 MCP 工具编排、鉴权与审计接入，支持 OpenAPI 按项目拆分文档、更多开放协议与模型平台集成
- **平台生态**：完善多租户/多项目隔离、集群部署、国产中间件与容器环境适配，以及更完整的前端插件化能力

## 文档

- 架构与扩展说明见 `docs/架构与扩展指南.md`
- 平台扩展与信创改造方案见 `docs/信创改造与平台扩展方案.md`
- 数据库表结构见 `deploy/init/mysql/01-schema.sql`
- Docker 部署说明见 `deploy/README.md`
- 前端工作台说明见 `../dbapi-console/README.md`

## 许可证与致谢

本项目基于 [magic-api](https://github.com/ssssssss-team/magic-api)（Copyright (c) 2020 小东，MIT License）改造而来，采用 MIT License 开源。原始版权声明与许可证全文保留在 [LICENSE](LICENSE) 中，修改与来源说明见 [NOTICE](NOTICE)。

运行时脚本引擎使用 [magic-script](https://gitee.com/ssssssss-team/magic-script)。

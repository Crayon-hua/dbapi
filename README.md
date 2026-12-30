<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./docs/dbapi-wordmark-dark.svg">
  <img src="./docs/dbapi-wordmark-light.svg" width="164" alt="dbapi">
</picture>

**在浏览器中编写 SQL 和脚本，直接发布为 HTTP API。**

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![Vue 3](https://img.shields.io/badge/Vue-3-42b883?logo=vuedotjs&logoColor=white)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

[快速启动](#快速启动) · [第一个接口](#第一个接口) · [Docker 部署](deploy/README.md) · [开发指南](docs/development.md) · [全部版本](../../releases)

</div>

---

dbapi 是基于 Spring Boot 和 magic-script 的开源数据服务平台。你可以在 Web 工作台里连接数据库、编写查询、调试返回结果，再把查询保存为业务系统或报表可调用的 HTTP 接口。

## 快速启动

**Docker Compose** · 在 [最新正式版](../../releases/latest) 的 Assets 中下载 `dbapi-compose.zip` 并解压。包内已配置同版本的 GHCR 镜像和初始化 SQL。无需克隆源码或安装 Java。

```bash
cp .env.example .env
# 编辑 .env，分别填写 MYSQL_PASSWORD、MYSQL_ROOT_PASSWORD、DBAPI_ADMIN_PASSWORD
docker compose pull
docker compose up -d
```

访问 [工作台](http://localhost:8888/dbapi/web)，使用 `admin` 和设置的工作台密码登录。详见 [Docker 部署与升级](deploy/README.md)。旧版本若没有 Compose 附件，可按下面的 JAR 方式启动。

### 手动运行 JAR

**一个 JAR 同时提供后端服务和 Web 工作台。** 准备 Java 21、MySQL 8 和 MySQL 命令行客户端即可。无需拉取源码、安装 Node.js 或单独部署前端。

### 1. 下载文件

前往 [最新正式版](../../releases/latest)，在 **Assets** 中下载同一版本的文件。首次安装时，将 JAR 和 SQL 脚本放在同一目录，然后在该目录打开终端。

| 文件 | 用途 |
| --- | --- |
| [dbapi-app.jar](../../releases/latest/download/dbapi-app.jar) | 启动 Web 工作台和后端服务 |
| `01-schema.sql` | 首次安装时创建 MySQL 元数据表 |
| [SHA256SUMS](../../releases/latest/download/SHA256SUMS) | 可选，用于核对下载文件的 SHA-256 校验值 |

如果所选版本没有附带 SQL 文件，请在发布页点击对应的标签，打开 [初始化脚本](deploy/init/mysql/01-schema.sql) 所在的 `deploy/init/mysql/` 目录，下载该版本的 `01-schema.sql`。

### 2. 初始化 MySQL

dbapi 用元数据库保存接口定义、项目配置、历史版本和审计记录。业务数据源可以在登录工作台后另行添加。

首次安装时，执行 `mysql -u root -p`，输入 MySQL 管理员密码。进入 `mysql>` 提示符后，逐行执行以下命令。

```sql
CREATE DATABASE dbapi DEFAULT CHARACTER SET utf8mb4;
USE dbapi;
SOURCE 01-schema.sql
SHOW TABLES;
EXIT
```

新库应包含 `dbapi_api_file`、`dbapi_project`、`dbapi_backup_record` 和 `dbapi_audit_log` 四张表。已有实例请参阅[版本升级](#版本升级)。

### 3. 启动应用

默认连接本机的 `localhost:3306/dbapi`。请将示例中的用户名和密码替换为实际值。应用使用有权访问 `dbapi` 库的 MySQL 账号，工作台管理员单独设置登录密码。

**Windows PowerShell**

```powershell
$env:DBAPI_DATASOURCE_USERNAME = '数据库用户名'
$env:DBAPI_DATASOURCE_PASSWORD = '数据库密码'
$env:DBAPI_ADMIN_PASSWORD = '工作台登录密码'
java -jar dbapi-app.jar
```

**Linux / macOS**

```bash
export DBAPI_DATASOURCE_USERNAME='数据库用户名'
export DBAPI_DATASOURCE_PASSWORD='数据库密码'
export DBAPI_ADMIN_PASSWORD='工作台登录密码'
java -jar dbapi-app.jar
```

使用远程 MySQL 或其他端口时，请在启动前设置 [`DBAPI_DATASOURCE_URL`](docs/development.md#3-配置环境变量)。

### 4. 登录工作台

打开 **[http://localhost:8888/dbapi/web](http://localhost:8888/dbapi/web)**，使用 `admin` 和上一步设置的 `DBAPI_ADMIN_PASSWORD` 登录。

> [!IMPORTANT]
> 工作台可以执行脚本和访问数据库。默认开启 MCP，默认关闭审计和数据权限。请限制管理入口的访问范围。若不使用 MCP，可在启动时运行 `java -jar dbapi-app.jar --dbapi.mcp.enable=false`。

## 第一个接口

下面的查询不依赖业务表，可以用来验证从数据库到 HTTP 接口的完整流程。

1. 在工作台中新建 `GET` 接口，路径填写 `/hello`，选择默认 MySQL 数据源。
2. 输入以下脚本并调试，确认结果列表中有一条记录，字段 `message` 的值为 `Hello, dbapi!`。

   ```javascript
   return db.select("SELECT 'Hello, dbapi!' AS message");
   ```

3. 保存接口，复制工作台显示的完整地址，在浏览器中打开。若使用默认前缀且没有项目或分组路径，也可在另一个终端执行以下命令。

   ```bash
   curl http://localhost:8888/api/v1/hello
   ```

<details>
<summary>启动或调用失败时如何排查？</summary>

| 现象 | 检查方法 |
| --- | --- |
| Java 版本不兼容 | 在启动 JAR 的终端执行 `java -version`，确认使用 Java 21 |
| 找不到初始化脚本 | 确认从脚本所在目录进入 MySQL 客户端，并检查文件名是否被保存为 `01-schema.sql.txt` |
| 数据库拒绝连接或登录 | 确认 MySQL 已启动，检查地址、端口、账号密码和该账号对 `dbapi` 库的权限 |
| 8888 端口被占用 | 使用 `java -jar dbapi-app.jar --server.port=8889`，访问地址也改用 8889 |
| 接口返回 404 | 核对请求方法与完整路径。项目路由可能包含 `/p/{projectCode}`，请以工作台显示的地址为准 |

</details>

## 版本升级

Docker 用户请查看 [Compose 升级说明](deploy/README.md#升级)。以下步骤适用于 JAR 部署。

1. 在 [版本列表](../../releases) 查看当前版本到目标版本之间的更新说明，确认 Java 版本、配置项和数据库结构是否有变化。
2. 备份元数据库、启动配置和原 JAR。下载目标版本的 `dbapi-app.jar`，按该版本的 `SHA256SUMS` 核对文件。
3. 停止旧服务。若发布说明提供数据库迁移步骤，请按顺序执行。`01-schema.sql` 用于首次建表，不能代替升级脚本。
4. 替换 JAR，沿用原有环境变量和启动参数重新启动。登录工作台，确认已有项目和接口可用。

## 功能与扩展

| 场景 | 支持的能力 |
| --- | --- |
| 开发数据接口 | 参数绑定、分页、事务、缓存、自定义响应、历史版本对比与恢复 |
| 管理多个项目 | 按项目组织接口与数据源，配置路由，分别生成 OpenAPI 文档 |
| 连接业务数据库 | 支持 MySQL、PostgreSQL、Oracle、SQL Server 等 JDBC 数据源，提供达梦、金仓、OceanBase、openGauss 等驱动配置模板 |
| 管理数据访问 | 通过插件配置行级和列级权限、字段脱敏及审计日志 |
| 对接现有系统 | 引用 Spring Bean、扩展 Java 模块，或通过 MCP 将接口提供给 AI 工具 |

部分功能需要启用相应插件。数据库驱动支持在线下载和离线导入，详见[数据库与驱动配置](docs/development.md#信创数据库支持)。

## 部署与开发

| 你的目标 | 参考文档 |
| --- | --- |
| 用 Docker Compose 一起启动 MySQL 和 dbapi | [Docker 部署指南](deploy/README.md) · 拉取预构建镜像，首次启动自动建表 |
| 修改源码或在 Spring Boot 中引入 Starter | [开发指南](docs/development.md) · 环境配置、模块说明与 Maven 依赖 |
| 开发插件或扩展脚本能力 | [架构与扩展指南](docs/架构与扩展指南.md) |
| 维护版本和自动生成更新说明 | [发布指南](docs/releasing.md) |

<details>
<summary>从源码构建并运行</summary>

准备 JDK 21、Maven 3.9+ 和 Node.js 22。按照上文初始化 MySQL 并设置环境变量，然后在仓库根目录使用 Bash 执行以下命令。启动应用使用独立的 POM，需要在核心库和插件安装完成后单独打包。

```bash
mvn clean install
mvn -f dbapi-app/pom.xml clean package
java -jar dbapi-app/target/dbapi-app-*.jar
```

</details>

## 参与贡献

欢迎通过 [Issues](https://github.com/zwkmdj/dbapi/issues) 向我们报告问题或提出建议。报告问题时，请附上应用版本、数据库类型、最小复现步骤和脱敏日志。我们也欢迎改进文档、修复问题和增加测试的 Pull Request，请说明改动范围和验证方法。

发布说明按提交标题自动分类。标题可包含模块名，例如 `fix(driver): 修复离线导入失败`。使用 Squash 合并时，请保留类型前缀。

| 类型 | 发布栏目 |
| --- | --- |
| `feat` | ✨ 新功能 |
| `fix` | 🐛 修复 |
| `perf`、`refactor` | 🚀 改进 |
| `feat!`、`fix!` 等带 `!` 的类型 | ⚠️ 不兼容变更 |
| `docs` | 📚 文档 |
| `chore`、`ci`、`build`、`test` | 🔧 工程维护 |

## 许可证与致谢

dbapi 基于 [magic-api](https://github.com/ssssssss-team/magic-api)（Copyright © 2020 小东）改造，使用 [magic-script](https://gitee.com/ssssssss-team/magic-script) 执行脚本。项目采用 [MIT 许可证](LICENSE)，版权及修改说明见 [NOTICE](NOTICE)。

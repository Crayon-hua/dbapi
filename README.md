<div align="center">

<img src="./docs/dbapi-logo.png" alt="dbapi" width="84" />

# dbapi

**在浏览器中编写 SQL 和脚本，直接发布为 HTTP API。**

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![Vue 3](https://img.shields.io/badge/Vue-3-42b883?logo=vuedotjs&logoColor=white)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

[🚀 快速启动](#快速启动) · [📖 开发指南](./docs/development.md) · [🧩 架构与扩展](./docs/架构与扩展指南.md) · [📦 版本下载](https://github.com/zwkmdj/dbapi/releases) · [💬 反馈问题](https://github.com/zwkmdj/dbapi/issues)

</div>

---

## 用 dbapi 可以做什么

dbapi 是基于 Spring Boot 和 magic-script 的开源数据服务平台。你可以在同一个工作台里配置数据源、调试接口、查看历史版本，并按项目生成 OpenAPI 文档。

| 场景 | 能力 |
| --- | --- |
| 为报表和业务系统提供数据 | 在线编辑接口，支持参数绑定、分页、事务、缓存和自定义响应 |
| 管理多个项目 | 按项目组织接口与数据源，使用独立路由和 OpenAPI 文档 |
| 接入不同数据库 | 支持 MySQL、PostgreSQL、Oracle、SQL Server 等 JDBC 数据源，提供达梦、金仓、OceanBase、openGauss 等驱动配置模板 |
| 控制数据访问 | 通过插件配置行列权限、字段脱敏和审计日志 |
| 集成现有服务 | 引用 Spring Bean，扩展 Java 模块，或通过 MCP 提供工具 |

部分能力需要安装并配置对应插件。数据库驱动可在线下载或离线导入，具体兼容性请在目标数据库版本上验证。

## 快速启动

**准备 Java 21 和 MySQL 8 即可。** `dbapi-app.jar` 已包含 Web 工作台和后端服务，无需克隆仓库、安装 Node.js 或单独部署前端。

### 1. 下载文件

前往 [Releases](https://github.com/zwkmdj/dbapi/releases) 选择已发布版本，下载附件 `dbapi-app.jar`。若尚未发布首个版本，可使用下方的[源码构建方式](#从源码构建)。

首次安装还需要 [MySQL 初始化脚本](deploy/init/mysql/01-schema.sql)。请在对应版本标签中打开该文件，下载原始文件 `01-schema.sql`，与 JAR 放在同一目录。

### 2. 初始化数据库

在下载目录打开终端，执行 `mysql -u root -p` 登录 MySQL，然后在 MySQL 提示符下执行以下命令。已有数据库升级时请先备份，跳过新建库步骤。

```sql
CREATE DATABASE dbapi DEFAULT CHARACTER SET utf8mb4;
USE dbapi;
SOURCE 01-schema.sql
EXIT
```

### 3. 启动服务

默认连接本机 `localhost:3306/dbapi`。将下面的账号替换为有权访问该库的 MySQL 用户，分别填写数据库密码和工作台登录密码。若使用远程数据库，请额外设置 `DBAPI_DATASOURCE_URL`，详见[连接配置](docs/development.md)。

**Windows PowerShell**

```powershell
$env:DBAPI_DATASOURCE_USERNAME = "数据库用户名"
$env:DBAPI_DATASOURCE_PASSWORD = "数据库密码"
$env:DBAPI_ADMIN_PASSWORD = "自定义工作台密码"
java -jar dbapi-app.jar
```

**Linux / macOS**

```bash
export DBAPI_DATASOURCE_USERNAME='数据库用户名'
export DBAPI_DATASOURCE_PASSWORD='数据库密码'
export DBAPI_ADMIN_PASSWORD='自定义工作台密码'
java -jar dbapi-app.jar
```

打开 **[http://localhost:8888/dbapi/web](http://localhost:8888/dbapi/web)**，使用 `admin` 和刚设置的工作台密码登录。

> 工作台可以执行脚本并访问数据库。请限制管理入口和数据库端口的访问范围，按需开放业务接口及 MCP 端点。


## 第一个接口

在工作台中新建一个 GET 接口，路径填写 `/hello`。使用默认 MySQL 数据源，输入以下脚本并执行调试。

```javascript
return db.select("SELECT 'Hello, dbapi!' AS message");
```

结果列表应包含一条记录，`message` 的值为 `Hello, dbapi!`。保存后，使用工作台显示的地址调用接口。在默认前缀下且没有额外项目或分组路径时，可执行以下命令。

```bash
curl http://localhost:8888/api/v1/hello
```

## 从源码构建

准备 JDK 21、Maven 3.9+、Node.js 22 和 MySQL 8。先按[本地开发指南](docs/development.md)初始化数据库并配置环境变量，再从仓库根目录执行以下命令。

```bash
mvn clean install
mvn -f dbapi-app/pom.xml clean package
java -jar dbapi-app/target/dbapi-app-2.0.0.jar
```

根项目构建核心库、工作台资源和插件。启动应用有独立的 POM，需要单独打包。

如果希望用 Docker Compose 同时启动 MySQL 和 dbapi，请参阅 [Docker 部署指南](deploy/README.md)。该方式会从源码构建镜像。

## 参与贡献

欢迎[提交问题](https://github.com/zwkmdj/dbapi/issues/new)或发起 Pull Request。报告问题时请附上版本、数据库类型、最小复现步骤和脱敏日志。修改功能时请补充测试，并在 PR 中说明验证方式。

提交标题采用 `类型(可选范围): 简短描述`。合并时如果使用 Squash，请保留类型前缀。发布说明会从 Git 提交标题自动生成。

| 提交示例 | 发布栏目 |
| --- | --- |
| `feat(project): 支持按项目导出接口` | ✨ 新功能 |
| `fix(driver): 修复离线导入失败` | 🐛 修复 |
| `perf: 减少分页查询次数`、`refactor: 简化路由解析` | 🚀 改进 |
| `feat(api)!: 调整分页响应结构` | ⚠️ 不兼容变更 |
| `docs: 更新部署指南` | 📚 文档 |
| `chore: 更新依赖`、`ci: 增加构建检查` | 🔧 工程维护 |

维护者可查看[版本发布指南](docs/releasing.md)，了解发布范围、预发布标签和赞助配置。

## 赞助与支持

欢迎点亮 Star、分享使用案例、完善文档或贡献代码。每一份可复现的问题报告都能帮助我们改进 dbapi。

## 许可证与致谢

dbapi 基于 [magic-api](https://github.com/ssssssss-team/magic-api)（Copyright © 2020 小东）改造，使用 [magic-script](https://gitee.com/ssssssss-team/magic-script) 执行脚本。项目采用 [MIT 许可证](LICENSE)，原作者版权和修改说明见 [NOTICE](NOTICE)。

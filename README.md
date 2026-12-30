<div align="center">

<img src="./docs/dbapi-logo.png" alt="dbapi" width="84" />

# dbapi

**在浏览器中编写 SQL 和脚本，直接发布为 HTTP API。**

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![Vue 3](https://img.shields.io/badge/Vue-3-42b883?logo=vuedotjs&logoColor=white)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

[🚀 快速启动](#快速启动) · [📖 开发指南](./docs/development.md) · [🧩 架构与扩展](./docs/架构与扩展指南.md) · [📦 构建产物](https://github.com/Crayon-hua/dbapi/actions/workflows/build.yml) · [💬 反馈问题](https://github.com/Crayon-hua/dbapi/issues)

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

安装 Git、Docker 和 Docker Compose 后，在 Bash 中执行以下命令。Compose 会启动 MySQL 和 dbapi，首次构建需要下载 Maven 和 npm 依赖。

```bash
git clone https://github.com/Crayon-hua/dbapi.git
cd dbapi/deploy
cp .env.example .env
```

编辑 `.env`，分别设置 `MYSQL_ROOT_PASSWORD`、`MYSQL_PASSWORD` 和 `DBAPI_ADMIN_PASSWORD`，然后启动服务。

```bash
docker compose up -d --build
docker compose ps
docker compose logs -f dbapi
```

打开 [Web 工作台](http://localhost:8888/dbapi/web)，使用默认用户名 `admin` 和刚设置的工作台密码登录。端口、数据卷和初始化脚本见 [Docker 部署指南](deploy/README.md)。

> 工作台可以执行脚本并访问数据库。请限制管理入口和数据库端口的访问范围，按需开放业务接口及 MCP 端点。不要提交 `.env` 或真实凭据。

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

根项目构建核心库、工作台资源和插件。启动应用有独立的 POM，需要第二条命令单独打包。使用 [Releases](https://github.com/Crayon-hua/dbapi/releases) 中的预构建包时，完成数据库和环境变量配置后直接运行 `java -jar dbapi-app.jar`。

## 参与贡献

欢迎[提交问题](https://github.com/Crayon-hua/dbapi/issues/new)或发起 Pull Request。报告问题时请附上版本、数据库类型、最小复现步骤和脱敏日志。修改功能时请补充测试，并在 PR 中说明验证方式。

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

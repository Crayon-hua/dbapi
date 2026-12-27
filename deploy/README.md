# dbapi Docker 部署

本目录提供 dbapi 的 Docker 部署配置，包含应用镜像与 MySQL 8.4 实例。

## 目录说明

| 文件 | 说明 |
|------|------|
| `Dockerfile` | 多阶段构建：Maven 编译后端与插件前端资源，JRE 21 运行 |
| `docker-compose.yml` | dbapi + MySQL 编排，自动初始化数据库表 |
| `init/mysql/01-schema.sql` | 完整建表脚本（MySQL / MariaDB）：资源存储表、项目信息表、历史版本备份表与审计日志表（含索引） |
| `.env.example` | 环境变量模板 |

## 快速启动

```bash
cd deploy
cp .env.example .env
# 修改 .env 中的数据库密码、工作台密码等
docker compose up -d --build
```

启动完成后访问：

- 工作台：http://localhost:8888/dbapi/web
- 接口前缀：http://localhost:8888/api/v1

默认对外端口为 `8888`，可通过 `.env` 中 `DBAPI_PORT` 调整。

## 查看状态与日志

```bash
docker compose ps
docker compose logs -f dbapi
docker compose logs -f mysql
```

## 数据持久化

- `mysql-data`：MySQL 数据目录
- `dbapi-data`：容器内 `/home/dbapi/.dbapi`，用于存放动态数据源驱动与插件

MySQL 首次初始化时会执行 `init/mysql/01-schema.sql`，其中已包含资源存储表、项目信息表、历史版本备份表、审计日志表及索引。如需重置数据库，执行：

```bash
docker compose down -v
```

> 注意：`-v` 会删除数据卷，请确认数据已备份。

## 环境变量

参考 `.env.example`：

| 变量 | 说明 | 默认值 |
|------|------|--------|
| `DBAPI_PORT` | 应用对外端口 | `8888` |
| `MYSQL_PORT` | MySQL 对外端口 | `3306` |
| `MYSQL_DATABASE` | 数据库名 | `dbapi` |
| `MYSQL_USER` / `MYSQL_PASSWORD` | 应用数据库账号 | `dbapi` / `dbapi123456` |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码 | `root123456` |
| `DBAPI_ADMIN_USERNAME` / `DBAPI_ADMIN_PASSWORD` | 工作台登录账号 | `admin` / `admin123456` |
| `DBAPI_SECRET_KEY` | 远程推送密钥，留空不启用 | 空 |
| `JAVA_OPTS` | JVM 参数 | `-Xms512m -Xmx1g` |

## 升级

```bash
git pull
cd deploy
docker compose up -d --build dbapi
```

数据库结构与数据卷保持不变；构建镜像时会重新编译全部 Maven 模块及插件控制台。

## 说明

- 镜像内以非 root 用户 `dbapi`（uid 1000）运行。
- 应用默认使用数据库存储资源（`dbapi.resource.type=database`），表名为 `dbapi_api_file`；项目信息单独存储在 `dbapi_project` 表。
- 如需使用文件存储或外部数据库，可自行覆盖 `application.yml` 或通过环境变量调整 `dbapi.*` 配置。

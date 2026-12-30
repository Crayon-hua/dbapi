# Docker 部署

发布包同时启动 dbapi 和 MySQL 8.4。应用镜像支持 Linux amd64、arm64，内含 Java 21 和 Web 工作台。无需在宿主机安装 Java、Maven 或 Node.js。

## 使用发布包

在 GitHub Releases 中选择目标版本，下载并解压 `dbapi-compose.zip`。在包含 `docker-compose.yml` 的目录中运行下列命令。首次部署时请保留隐藏文件 `.env.example` 和 `init/mysql/01-schema.sql` 的相对路径。

```bash
cp .env.example .env
# 编辑 .env，分别设置 MYSQL_PASSWORD、MYSQL_ROOT_PASSWORD 和 DBAPI_ADMIN_PASSWORD
docker compose config --quiet
docker compose pull
docker compose up -d
docker compose ps
```

打开 [工作台](http://localhost:8888/dbapi/web)，使用 `admin` 和工作台密码登录。可用 `docker compose logs -f dbapi` 查看启动日志。若旧版本没有部署包，可使用 JAR 或在对应版本源码目录中本地构建。

## 镜像与配置

发布包的 `.env.example` 已填入发布仓库的完整镜像名和精确版本。使用仓库中的原始模板时，需要手动填写 `DBAPI_IMAGE`，例如在仓库的 deploy 目录下用 Bash 从 GitHub origin 获取地址：

```bash
repo=$(git remote get-url origin | sed -E 's#^.*github.com[:/]##;s#\.git$##' | tr '[:upper:]' '[:lower:]')
echo "DBAPI_IMAGE=ghcr.io/$repo"
```

将输出写入 `.env` 的对应行。若当前仓库没有发布镜像，请使用实际发布方的地址。镜像名不含标签。

| 变量 | 用途 |
| --- | --- |
| `DBAPI_IMAGE` / `DBAPI_IMAGE_TAG` | 镜像名和标签。推荐固定完整版本号，不含前缀 v。留空标签使用 latest |
| `DBAPI_PORT` / `MYSQL_PORT` | 默认应用端口 8888，MySQL 仅绑定本机 3306 |
| `MYSQL_DATABASE` / `MYSQL_USER` | 库名与应用账号，均默认为 dbapi |
| `MYSQL_PASSWORD` / `MYSQL_ROOT_PASSWORD` | 首次初始化必填，分别用于应用账号和数据库管理员 |
| `DBAPI_ADMIN_USERNAME` / `DBAPI_ADMIN_PASSWORD` | 工作台账号默认 admin，密码必填 |
| `DBAPI_SECRET_KEY` | 远程推送密钥，默认不启用 |
| `JAVA_OPTS` / `TZ` | 默认 -Xms512m -Xmx1g 和 Asia/Shanghai |

请妥善保管 `.env`，不要提交真实凭据。MySQL 仅在空数据卷上执行初始化脚本，修改环境变量不会重置现有数据库密码。

## 升级

1. 备份数据库、`.env` 和动态驱动。保留现有 Compose 项目名和卷名，避免连接到空库。
2. 下载目标版本部署包，核对发布说明中的迁移要求。更新编排文件，在原 `.env` 中同步新模板的镜像名、版本和必要的新变量，保留已有密码。旧版配置缺少 `DBAPI_IMAGE` 时请补齐。
3. 按发布说明执行必要的数据库迁移，然后运行以下命令。

```bash
docker compose pull dbapi
docker compose up -d --no-deps dbapi
docker compose ps
```

确认 MySQL 已在运行。卷 `mysql-data` 保存数据库，`dbapi-data` 保存驱动和插件。升级时不要执行 `docker compose down -v`。

## 从源码构建

仅在开发或自行打包时需要完整源码。在仓库根目录执行：

```bash
docker build -f deploy/Dockerfile -t dbapi:local .
cd deploy
# 首次部署时复制 .env.example 为 .env 并填写密码
DBAPI_IMAGE=dbapi DBAPI_IMAGE_TAG=local docker compose up -d
```

长期使用本地构建时，将 `.env` 中的镜像名和标签分别设为 `dbapi` 和 `local`，无需执行 pull。

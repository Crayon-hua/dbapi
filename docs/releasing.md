# 发布 dbapi

推送到 main、向 main 提交 PR 或在 Actions 中手动运行 **Build and release** 时，工作流执行测试、构建应用并在运行摘要中预览发布说明。构建产物保留 14 天。手动运行不会发布版本。

## 版本号约定

小版本保持主版本号不变。以 `v2.0.0` 为例，修复或文档更新可发布 `v2.0.1`，向后兼容的新功能可发布 `v2.1.0`。仅在明确发布不兼容变更时升级主版本号。

## 发布步骤

1. 确认 main 的构建通过，在 Actions 摘要中检查变更分类。发布前检查根 POM 的库版本、应用 POM 的依赖与应用版本。标签仅用于 GitHub Release，不会重写 Maven 版本。
2. 在目标提交上创建标签并推送。以下以候选版本为例，请替换成实际版本。

   ```bash
   git switch main
   git pull --ff-only
   git tag -a v2.0.1-rc.1 -m "dbapi v2.0.1-rc.1"
   git push origin v2.0.1-rc.1
   ```

3. 检查 GitHub Releases。带后缀的标签会标为预发布，正式版使用 `vX.Y.Z`。推送以 v 开头但不符合格式的标签会导致检查失败。只有发布任务获得仓库内容写权限，使用内置 GITHUB_TOKEN，无需个人令牌。
4. 下载同一版本的 `dbapi-app.jar`、`01-schema.sql`、`dbapi-compose.zip` 和 `SHA256SUMS`，在下载目录运行 `sha256sum -c SHA256SUMS`。发布附件还包括 LICENSE 和 NOTICE。请保持附件名称稳定，README 通过 GitHub 最新正式版入口提供下载。涉及数据库结构变更时，请在发布说明中单独列出升级步骤。

## 更新说明

[生成脚本](../.github/scripts/notes.py)沿当前分支的第一父提交查找最近的版本标签。正式版忽略预发布标签，避免漏掉候选版本中的变更。预发布版使用最近的正式或预发布标签。首次发布包含全部历史。若候选版和正式版指向同一提交，正式版仍包含上个正式版以来的更新。

范围内的非合并提交按 [README 中的约定](../README.md#参与贡献)分组，并附提交链接。正文中以 `BREAKING CHANGE:` 开头的变更也会优先归入不兼容变更。无法识别的标题保留在其他变更中，空栏目自动隐藏。提交内容按原文展示，请直接用面向用户的语言描述效果。

本地可在仓库根目录运行 `python3 .github/scripts/notes.py`，查看生成的 `release-notes.md`。预览候选版本时先设置环境变量 `RELEASE_TAG=v2.0.1-rc.1`。

## 赞助

在仓库 Settings → Secrets and variables → Actions → Variables 中添加仓库变量 `SPONSOR_URL`，填写项目公开的 HTTPS 赞助页面。配置后，后续发布说明顶部会显示赞助链接。未配置或留空时，整个赞助栏目隐藏，发布说明直接从更新内容开始。

## GHCR 镜像

仅推送版本标签时发布。工作流使用内置 GITHUB_TOKEN，只有镜像任务拥有 packages: write。仓库或组织须允许 Actions 创建包。首次推送后，在 GitHub Packages 的 Package settings 中确认仓库关联并将计划公开的镜像设为 Public，再验证未登录时可以拉取。详见 [GitHub 容器注册表说明](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry)。

镜像名由 GITHUB_REPOSITORY 转为小写并加上 ghcr.io/ 前缀。发布包中的环境变量指向精确版本。稳定版 v2.0.1 发布 2.0.1、2.0、2 和 latest，若已有更高的稳定版 Git 标签，则跳过对应的旧分支浮动标签。候选版只发布完整标签，如 2.0.1-rc.1。请避免并行推送多个版本标签。

构建任务生成 dbapi-compose.zip，内含 docker-compose.yml、.env.example、初始化 SQL 和部署指南。镜像任务复用同一份经校验的 JAR，镜像推送成功后才创建 Release。若 Release 任务失败，请重跑失败的任务。

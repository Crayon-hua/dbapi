# syntax=docker/dockerfile:1

# ---------- 构建阶段：编译后端、前端工作台资源及插件控制台 ----------
FROM maven:3.9-eclipse-temurin-21 AS build

# 插件控制台通过 exec-maven-plugin 调用 npm 构建
RUN apt-get update \
    && apt-get install -y --no-install-recommends nodejs npm \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /workspace
COPY . .

RUN mvn -B -DskipTests install \
    && mvn -B -DskipTests -f dbapi-app/pom.xml package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:21-jre-jammy AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 1000 --home-dir /home/dbapi --create-home dbapi \
    && mkdir -p /app /data/dbapi \
    && chown -R dbapi:dbapi /app /data/dbapi

WORKDIR /app


USER dbapi
ENV HOME=/home/dbapi \
    TZ=Asia/Shanghai \
    JAVA_OPTS=""

EXPOSE 8888

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8888/dbapi/web/index.html >/dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/dbapi-app.jar"]

# GitHub Actions uses the tested JAR from the release artifact.
FROM runtime AS release
COPY dbapi-app.jar /app/dbapi-app.jar
COPY LICENSE NOTICE /app/

# Default target for a local build from source.
FROM runtime AS local
COPY --from=build /workspace/dbapi-app/target/dbapi-app-*.jar /app/dbapi-app.jar

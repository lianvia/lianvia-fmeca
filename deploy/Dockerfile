# =====================================================================
# 应用镜像（分层构建，M0-10）
# 构建前提：构建机上先执行 `mvn -DskipTests package`，产出
#           fmeca-server/fmeca-admin/target/fmeca-admin.jar
# 构建：docker build -f deploy/Dockerfile -t fmeca/app:1.0.0 .
# 运行：见 deploy/docker-compose.yml（不直接 docker run）
# =====================================================================

# 1) 解包成 Spring Boot 分层（依赖层不随业务代码变化，重建只上传 application 层）
FROM eclipse-temurin:17-jre-jammy AS extractor
WORKDIR /app
COPY fmeca-server/fmeca-admin/target/fmeca-admin.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination /app/layers

# 2) 运行镜像
FROM eclipse-temurin:17-jre-jammy

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m"

WORKDIR /app

# curl 用于 compose 健康检查
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd -r fmeca \
 && useradd -r -g fmeca -d /app fmeca

COPY --from=extractor /app/layers/dependencies/ ./
COPY --from=extractor /app/layers/spring-boot-loader/ ./
COPY --from=extractor /app/layers/snapshot-dependencies/ ./
COPY --from=extractor /app/layers/application/ ./

USER fmeca
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]

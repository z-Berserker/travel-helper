FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/pom.xml .
COPY backend/maven-settings.xml .
RUN mvn -B -q -s maven-settings.xml dependency:go-offline
COPY backend/src ./src
# 本地配置不入库（含密钥）。镜像里从模板生成一份：值全部是 ${环境变量} 占位，
# 由 docker-compose 的 environment 注入 DB_HOST / DB_PASSWORD
RUN cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
RUN mvn -B -q -s maven-settings.xml -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
# 注意：pom 的 artifactId 是 mxyxy-demo，产物为 mxyxy-demo-0.1.0.jar
COPY --from=build /app/target/mxyxy-demo-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

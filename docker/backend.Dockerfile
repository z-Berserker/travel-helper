FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/pom.xml .
COPY backend/maven-settings.xml .
RUN mvn -B -q -s maven-settings.xml dependency:go-offline
COPY backend/src ./src
RUN mvn -B -q -s maven-settings.xml -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/wenlv-demo-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
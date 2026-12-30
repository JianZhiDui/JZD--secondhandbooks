FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/pom.xml backend/pom.xml
COPY backend/src backend/src
# 前端并入 Spring Boot 静态资源，同源托管 / 与 /api/**
COPY frontend/index.html backend/src/main/resources/static/index.html
RUN mvn -f backend/pom.xml -q -DskipTests package
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd -r -u 10001 appuser
COPY --from=build /app/backend/target/secondhand-books-1.0.0.jar app.jar
USER appuser
ENV SERVER_PORT=8080 JAVA_TOOL_OPTIONS="-Xmx512m"
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]

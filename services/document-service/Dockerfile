# Build context is the memex-api repo root (the :common module is shared):
#   docker build -f document-service/Dockerfile -t memex-document-service .
FROM gradle:9-jdk25 AS build
WORKDIR /app
COPY . .
RUN gradle :document-service:bootJar --no-daemon -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/document-service/build/libs/document-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8081
# All configuration is environment-driven; see application.properties.
ENTRYPOINT ["java", "-jar", "app.jar"]

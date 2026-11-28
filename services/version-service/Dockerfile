# Build context is the memex-api repo root (the :common module is shared):
#   docker build -f version-service/Dockerfile -t memex-version-service .
FROM gradle:9-jdk25 AS build
WORKDIR /app
COPY . .
RUN gradle :version-service:bootJar --no-daemon -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/version-service/build/libs/version-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]

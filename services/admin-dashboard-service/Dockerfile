# Build context is the monorepo root (the :common module is shared):
#   docker build -f services/admin-dashboard-service/Dockerfile -t memex-admin-dashboard-service .
FROM gradle:9-jdk25 AS build
WORKDIR /app
COPY build.gradle settings.gradle gradle.properties ./
COPY gradle ./gradle
COPY services ./services
RUN gradle :admin-dashboard-service:bootJar --no-daemon -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/services/admin-dashboard-service/build/libs/admin-dashboard-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]

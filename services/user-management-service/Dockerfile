# Build context is the monorepo root (the :common module is shared):
#   docker build -f services/user-management-service/Dockerfile -t memex-user-management-service .
FROM gradle:9-jdk25 AS build
WORKDIR /app
COPY build.gradle settings.gradle gradle.properties ./
COPY gradle ./gradle
COPY services ./services
RUN gradle :user-management-service:bootJar --no-daemon -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/services/user-management-service/build/libs/user-management-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]

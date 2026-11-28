# Build context is the monorepo root (the :common module is shared):
#   docker build -f services/search-service/Dockerfile -t memex-search-service .
FROM gradle:9-jdk25 AS build
WORKDIR /app
COPY build.gradle settings.gradle gradle.properties ./
COPY gradle ./gradle
COPY services ./services
RUN gradle :search-service:bootJar --no-daemon -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/services/search-service/build/libs/search-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8082
# The embedded Lucene index lives under MEMEX_INDEX_DIR (default ./data/lucene);
# mount a volume at /app/data to keep it across container restarts.
ENTRYPOINT ["java", "-jar", "app.jar"]

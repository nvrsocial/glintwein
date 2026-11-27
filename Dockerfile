# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY src src

RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && ./mvnw -B package -DskipTests && cp target/glintwein-*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd --system glintwein && useradd --system --gid glintwein --no-create-home glintwein

COPY --from=build /workspace/app.jar app.jar

USER glintwein

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]

# Multi-stage Java 21 build for GroundTruth AI Spring Boot API
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
RUN mkdir -p /app/data /app/private-uploads/originals /app/private-uploads/sanitized && chown -R appuser:appgroup /app
COPY --from=build /app/target/*.jar app.jar
USER appuser
EXPOSE 10000
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65.0", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

# TravelMate backend image (used by Render's Docker runtime; also works locally with `docker build`).
# ---- Build stage ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- Runtime stage ----
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 travelmate
COPY --from=build /app/target/travelmate-backend.jar app.jar
USER travelmate
# Small-memory friendly defaults for free/starter instances (512 MB). Override JAVA_OPTS if you have more RAM.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"
# Render injects PORT; Spring Boot reads it (server.port=${PORT:8080}).
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]

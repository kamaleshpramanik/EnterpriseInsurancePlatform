# ---------- Build stage ----------
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app
# Download dependencies first so they are cached between builds
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Tests run in CI; skip them here to keep image builds fast
RUN mvn -B clean package -DskipTests

# ---------- Runtime stage ----------
FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache curl netcat-openbsd
WORKDIR /app
COPY --from=build /app/target/core-policy-service-0.1.0.jar app.jar
COPY wait-for-db.sh /app/wait-for-db.sh
# Strip Windows line endings in case the script was checked out with CRLF
RUN sed -i 's/\r$//' /app/wait-for-db.sh && chmod +x /app/wait-for-db.sh
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["/app/wait-for-db.sh"]

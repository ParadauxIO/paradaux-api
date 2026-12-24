# ---- Build Stage ----
FROM eclipse-temurin:25-jdk-alpine AS builder

# Install minimal required tools
RUN apk add --no-cache bash unzip

# Set workdir
WORKDIR /app

# Copy everything
COPY . .

# Make gradlew executable
RUN chmod +x ./gradlew

# Build the application. Tests are skipped here because CI runs them (./gradlew
# build) before this image is built; see .github/workflows/docker-publish.yml.
RUN ./gradlew clean bootJar -x test

# ---- Runtime Stage ----
# Java 25 LTS on debian13. This image ships 25.0.5.1, the first 25.x build with the
# Java4Shell (CVE-2026-114938) fix; do not pin to anything older.
FROM gcr.io/distroless/java25-debian13:nonroot

WORKDIR /app

# Copy the built jar
COPY --from=builder /app/build/libs/*.jar app.jar

EXPOSE 8080

# Start the application
ENTRYPOINT ["java", "-jar", "app.jar"]

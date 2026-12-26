# One Dockerfile for both Spring Boot apps. Pick the app with --build-arg MODULE=ef-api|ef-worker.

# ---- build stage: compile with Maven inside Docker (no local Java/Maven needed) ----
FROM maven:3.9-eclipse-temurin-17 AS build
ARG MODULE=ef-api
WORKDIR /src
# Copy only the POMs first so dependency downloads are cached between builds.
COPY pom.xml .
COPY ef-core/pom.xml ef-core/
COPY ef-api/pom.xml ef-api/
COPY ef-worker/pom.xml ef-worker/
RUN mvn -B -ntp -q -pl ${MODULE} -am dependency:go-offline || true
COPY . .
# Tests run in CI / IntelliJ; the image build only packages.
RUN mvn -B -ntp -pl ${MODULE} -am package -DskipTests

# ---- runtime stage: small JRE image, non-root user ----
FROM eclipse-temurin:17-jre
ARG MODULE=ef-api
RUN useradd --system --no-create-home app && mkdir -p /data/uploads && chown app /data/uploads
WORKDIR /app
COPY --from=build /src/${MODULE}/target/${MODULE}-*.jar app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]

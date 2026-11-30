# --- build ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -q -DskipTests package

# --- run ---
FROM eclipse-temurin:17-jre
WORKDIR /app
# Run as a normal user, not root. /data holds the SQLite file.
RUN useradd --system --uid 10001 pms && mkdir -p /data && chown pms /data
COPY --from=build /app/target/*.jar app.jar

# Production defaults. APP_PRODUCTION=true makes the app refuse to start with the classroom JWT key
# or with demo accounts on, so JWT_SECRET must be passed in (docker run -e JWT_SECRET=...).
# For the very first start also pass ADMIN_EMAIL and ADMIN_PASSWORD to create the owner account.
ENV PMS_DB_PATH=/data/pms.db \
    APP_DEMO_ENABLED=false \
    APP_PRODUCTION=true

# Mount a persistent volume at /data or the database is lost when the container is replaced.
VOLUME /data
EXPOSE 8080
USER pms
ENTRYPOINT ["java", "-jar", "app.jar"]

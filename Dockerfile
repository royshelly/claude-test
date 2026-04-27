# ---- Build stage ----
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# Cache Maven dependencies before copying source
COPY pom.xml .
RUN mvn dependency:go-offline -q

# Build the application
COPY src ./src
RUN mvn package -DskipTests -q

# Extract Spring Boot layers for optimized image caching
RUN java -Djarmode=layertools -jar target/employee-service-*.jar extract --destination layers

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN addgroup -g 1001 -S appgroup \
 && adduser  -S appuser -u 1001 -G appgroup

WORKDIR /app

# Copy layered content (dependency layers change rarely, application layer changes often)
COPY --from=builder --chown=appuser:appgroup /build/layers/dependencies/           ./
COPY --from=builder --chown=appuser:appgroup /build/layers/spring-boot-loader/     ./
COPY --from=builder --chown=appuser:appgroup /build/layers/snapshot-dependencies/  ./
COPY --from=builder --chown=appuser:appgroup /build/layers/application/            ./

USER appuser

# Application port and management/actuator port
EXPOSE 8080 8081

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError -Dspring.profiles.active=production"

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8081/actuator/health/liveness || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]

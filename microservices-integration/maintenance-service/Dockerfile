# syntax=docker/dockerfile:1
# ImmoGest - maintenance-service (E3)
# Contexte de build : racine du repo (les POM parents sont necessaires).
#   docker build -f microservices-integration/maintenance-service/Dockerfile -t immogest/maintenance-service .

# ---------- Build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# POM d'abord : couche de dependances mise en cache tant qu'ils ne changent pas
COPY pom.xml ./pom.xml
COPY microservices-integration/pom.xml ./microservices-integration/pom.xml
# Le reacteur Maven lit les POM de tous les modules declares dans le parent
COPY microservices-integration/discovery-service/pom.xml ./microservices-integration/discovery-service/pom.xml
COPY microservices-integration/api-gateway/pom.xml ./microservices-integration/api-gateway/pom.xml
COPY microservices-integration/maintenance-service/pom.xml ./microservices-integration/maintenance-service/pom.xml
COPY microservices-integration/incident-service/pom.xml ./microservices-integration/incident-service/pom.xml
COPY microservices-integration/rent-service/pom.xml ./microservices-integration/rent-service/pom.xml
COPY microservices-integration/notification-service/pom.xml ./microservices-integration/notification-service/pom.xml
COPY microservices-integration/garantie-soap-service/pom.xml ./microservices-integration/garantie-soap-service/pom.xml
COPY microservices-integration/tests/pom.xml ./microservices-integration/tests/pom.xml
RUN mvn -B -f microservices-integration/pom.xml -pl maintenance-service -am dependency:go-offline -DskipTests

COPY microservices-integration/maintenance-service/src ./microservices-integration/maintenance-service/src
RUN mvn -B -f microservices-integration/pom.xml -pl maintenance-service -am package -DskipTests

# ---------- Runtime ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S immogest && adduser -S immogest -G immogest
COPY --from=build /build/microservices-integration/maintenance-service/target/maintenance-service-*-exec.jar ./app.jar
USER immogest

ENV MAINTENANCE_PORT=8081
EXPOSE 8081

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8081/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]

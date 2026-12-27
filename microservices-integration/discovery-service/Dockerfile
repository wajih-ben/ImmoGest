# syntax=docker/dockerfile:1
# ImmoGest - discovery-service (Eureka, E3)
# Contexte de build : racine du repo (les POM parents sont necessaires).
#   docker build -f microservices-integration/discovery-service/Dockerfile -t immogest/discovery-service .

# ---------- Build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# POM d'abord : couche de dependances mise en cache tant qu'ils ne changent pas
COPY pom.xml ./pom.xml
COPY microservices-integration/pom.xml ./microservices-integration/pom.xml
COPY microservices-integration/discovery-service/pom.xml ./microservices-integration/discovery-service/pom.xml
# Le reacteur Maven lit les POM de tous les modules declares dans le parent
COPY microservices-integration/api-gateway/pom.xml ./microservices-integration/api-gateway/pom.xml
COPY microservices-integration/maintenance-service/pom.xml ./microservices-integration/maintenance-service/pom.xml
COPY microservices-integration/incident-service/pom.xml ./microservices-integration/incident-service/pom.xml
COPY microservices-integration/rent-service/pom.xml ./microservices-integration/rent-service/pom.xml
COPY microservices-integration/notification-service/pom.xml ./microservices-integration/notification-service/pom.xml
COPY microservices-integration/garantie-soap-service/pom.xml ./microservices-integration/garantie-soap-service/pom.xml
COPY microservices-integration/tests/pom.xml ./microservices-integration/tests/pom.xml
RUN mvn -B -f microservices-integration/pom.xml -pl discovery-service -am dependency:go-offline -DskipTests

COPY microservices-integration/discovery-service/src ./microservices-integration/discovery-service/src
RUN mvn -B -f microservices-integration/pom.xml -pl discovery-service -am package -DskipTests

# ---------- Runtime ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S immogest && adduser -S immogest -G immogest
COPY --from=build /build/microservices-integration/discovery-service/target/discovery-service-*-exec.jar ./app.jar
USER immogest

ENV DISCOVERY_PORT=8761
EXPOSE 8761

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8761/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]

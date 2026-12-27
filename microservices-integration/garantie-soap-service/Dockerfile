# syntax=docker/dockerfile:1
# ImmoGest - garantie-soap-service (SOAP, RM-03, E3)
# Contexte de build : racine du repo (les POM parents sont necessaires).
#   docker build -f microservices-integration/garantie-soap-service/Dockerfile -t immogest/garantie-soap-service .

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
RUN mvn -B -f microservices-integration/pom.xml -pl garantie-soap-service -am dependency:go-offline -DskipTests

COPY microservices-integration/garantie-soap-service/src ./microservices-integration/garantie-soap-service/src
RUN mvn -B -f microservices-integration/pom.xml -pl garantie-soap-service -am package -DskipTests

# ---------- Runtime ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S immogest && adduser -S immogest -G immogest
COPY --from=build /build/microservices-integration/garantie-soap-service/target/garantie-soap-service-*-exec.jar ./app.jar
USER immogest

ENV GARANTIE_SOAP_PORT=8085
EXPOSE 8085

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8085/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]

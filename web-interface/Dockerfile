# syntax=docker/dockerfile:1
# ImmoGest - web-interface (E1 core + E2 web, WildFly 31)
# Contexte de build : racine du repo.
#   docker build -f web-interface/Dockerfile -t immogest/web .

# ---------- Build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
RUN apt-get update && apt-get install -y --no-install-recommends nodejs npm && rm -rf /var/lib/apt/lists/*

# POM d'abord (cache des dependances) ; le reacteur lit tous les modules declares
COPY pom.xml ./pom.xml
COPY core-business/pom.xml ./core-business/pom.xml
COPY web-interface/pom.xml ./web-interface/pom.xml
COPY microservices-integration/pom.xml ./microservices-integration/pom.xml
COPY microservices-integration/discovery-service/pom.xml ./microservices-integration/discovery-service/pom.xml
COPY microservices-integration/api-gateway/pom.xml ./microservices-integration/api-gateway/pom.xml
COPY microservices-integration/maintenance-service/pom.xml ./microservices-integration/maintenance-service/pom.xml
COPY microservices-integration/incident-service/pom.xml ./microservices-integration/incident-service/pom.xml
COPY microservices-integration/rent-service/pom.xml ./microservices-integration/rent-service/pom.xml
COPY microservices-integration/notification-service/pom.xml ./microservices-integration/notification-service/pom.xml
COPY microservices-integration/garantie-soap-service/pom.xml ./microservices-integration/garantie-soap-service/pom.xml
COPY microservices-integration/tests/pom.xml ./microservices-integration/tests/pom.xml
RUN mvn -B -pl web-interface -am dependency:go-offline -DskipTests

# Dependances front (Tailwind) avant les sources
COPY web-interface/package.json web-interface/package-lock.json ./web-interface/
RUN cd web-interface && npm ci --no-audit --no-fund

COPY core-business/src ./core-business/src
COPY web-interface/src ./web-interface/src
RUN mvn -B -pl web-interface -am package -DskipTests

# ---------- Runtime ----------
# Pas d'image officielle WildFly 31 en JDK 21 (jdk20 max) : WildFly 31.0.1
# officiel installe sur Temurin 21, le bytecode du projet etant en Java 21.
FROM eclipse-temurin:21-jre
ENV JBOSS_HOME=/opt/jboss/wildfly
RUN apt-get update && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /opt/jboss \
    && curl -fsSL -o /tmp/wildfly.zip https://github.com/wildfly/wildfly/releases/download/31.0.1.Final/wildfly-31.0.1.Final.zip \
    && unzip -q /tmp/wildfly.zip -d /opt/jboss \
    && mv /opt/jboss/wildfly-31.0.1.Final $JBOSS_HOME \
    && rm /tmp/wildfly.zip \
    && groupadd -r jboss && useradd -r -g jboss -d $JBOSS_HOME -s /usr/sbin/nologin jboss

# URLs internes par defaut (surchagees par Compose / .env.local)
ENV MAINTENANCE_SERVICE_BASE_URL=http://maintenance-service:8081 \
    INCIDENT_SERVICE_BASE_URL=http://incident-service:8082 \
    RENT_SERVICE_BASE_URL=http://rent-service:8083

USER root
RUN mkdir -p /opt/immogest
COPY web-interface/src/main/wildfly/setup.cli /opt/immogest/setup.cli
COPY web-interface/src/main/wildfly/setup-https.cli /opt/immogest/setup-https.cli
COPY web-interface/docker-entrypoint.sh /opt/immogest/docker-entrypoint.sh
COPY --from=build /build/web-interface/target/immogest/WEB-INF/lib/postgresql-42.7.4.jar $JBOSS_HOME/standalone/deployments/postgresql-42.7.4.jar
COPY --from=build /build/web-interface/target/immogest.war $JBOSS_HOME/standalone/deployments/immogest.war
RUN chmod +x /opt/immogest/docker-entrypoint.sh \
    && chown -R jboss:jboss /opt/immogest $JBOSS_HOME
USER jboss

EXPOSE 8080 8443 9990
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -s -o /dev/null http://localhost:8080/immogest/ || exit 1
ENTRYPOINT ["/opt/immogest/docker-entrypoint.sh"]

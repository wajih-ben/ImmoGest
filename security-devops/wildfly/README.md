# WildFly / E1 — configuration locale

## Script exécuté au démarrage Maven

Le déploiement E1+E2 via `mvn -pl web-interface wildfly:run` applique automatiquement :

[`web-interface/src/main/wildfly/setup.cli`](../../web-interface/src/main/wildfly/setup.cli)

Ce script crée aussi la configuration Elytron requise pour **Jakarta Security** (auth Clerk JWT) : `integrated-jaspi=false` sur le domaine `other` (sinon erreur `ELY01177: Authorization failed` après connexion).

| Ressource | JNDI / nom |
| :--- | :--- |
| Topic JMS événements | `java:/jms/topic/ImmoGestEvents` |
| File JMS incidents | `java:/jms/queue/immogest.incidents.queue` |
| Datasource Neon cœur | `java:jboss/datasources/ImmoGestDS` |
| URL maintenance-service | `java:global/immogest/MaintenanceServiceUrl` |
| URL incident-service | `java:global/immogest/IncidentServiceUrl` |
| URL rent-service | `java:global/immogest/RentServiceUrl` |

Les URL E3 sont lues depuis les variables d'environnement du processus (voir [`.env.example`](../../.env.example)) : `MAINTENANCE_SERVICE_BASE_URL`, `INCIDENT_SERVICE_BASE_URL`, `RENT_SERVICE_BASE_URL`.

## Datasource seule (manuel)

[`configure-neon-datasource.cli`](configure-neon-datasource.cli) peut être rejoué sur une instance WildFly déjà installée ; le flux standard de l'équipe passe par `setup.cli` ci-dessus.

## Prérequis

- Profil **`standalone-full.xml`** (messaging active)
- Variables **`NEON_CORE_DB_URL`**, **`NEON_CORE_DB_USER`**, **`NEON_CORE_DB_PASSWORD`** avant `wildfly:run`
- Pont **WildFly JMS ↔ RabbitMQ** `immogest.events.topic` : non automatisé dans le dépôt ; voir `scripts/bootstrap-rabbitmq.ps1` pour le broker local
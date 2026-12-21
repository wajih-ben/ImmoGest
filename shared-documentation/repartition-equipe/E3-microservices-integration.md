# E3 — Microservices et intégration (`microservices-integration/`)

## 1. Rôle et objectif
Tu es responsable de **tout l'écosystème microservices** (en **Spring Boot 3** ou **Quarkus**) et de l'**intégration synchrone et asynchrone** entre les services.  
Chaque microservice a son propre projet Maven, sa propre base de données (Neon PostgreSQL ou MongoDB Atlas) et son propre conteneur Docker.

---

## 2. Ton périmètre fonctionnel (`F-15` à `F-27`)

### Module 5.4 — `maintenance-service` (PostgreSQL Neon)
* **`F-15`** : Prestataires et contrats d'entretien.
* **`F-16`** : Ordres d'intervention, devis et validation par le propriétaire.
* **`F-17`** : Alertes de devis élevés et d'échéance des diagnostics (`RM-04`).
* **`F-18`** : Historique des interventions et de leurs coûts.

### Module 5.5 — `incident-service` (PostgreSQL Neon)
* **`F-19`** : Réception asynchrone des déclarations d'incidents des locataires (via queue JMS/RabbitMQ).
* **`F-20`** : Cycle de vie : `DECLARE` → `QUALIFIE` → `AFFECTE` → `RESOLU` → `CLOTURE`.
* **`F-21`** : Priorisation et signalement des incidents graves (`RM-05`).

### Module 5.6 — `rent-service` (PostgreSQL Neon)
* **`F-22`** : Appel de loyer mensuel automatique (ordonnanceur).
* **`F-23`** : Prise en charge des impayés via le service SOAP « Garantie loyers » (`RM-03`).
* **`F-24`** : Quittance en PDF, paiement (espèces, carte simulée, virement), relances et reversement au propriétaire.

### Module 5.7 — `notification-service` (MongoDB Atlas)
* **`F-25`** : Consommation des événements métier (visites, baux, loyers, incidents).
* **`F-26`** : Envoi par e-mail (**Resend** / profil MailHog en secours), SMS simulé et notification temps réel dans l'interface.
* **`F-27`** : Historique des notifications par utilisateur, avec statut lu ou non lu.

---

## 3. Tes règles métier obligatoires (`RM-03`, `RM-04`, `RM-05`)

* **`RM-03`** *(Client JAX-WS/SOAP, Circuit Breaker, ordonnanceur)* : La prise en charge d'un impayé dépend du contrat retourné par le service SOAP **Garantie loyers** (plafond annuel par bail). Si le service SOAP est indisponible, le dossier passe en statut **`EN_ATTENTE_GARANTIE`** et est recalculé automatiquement plus tard.
* **`RM-04`** *(Microservice interventions, JMS/RabbitMQ)* : Un devis d'intervention **> 5 000 MAD** exige l'accord du propriétaire et déclenche une demande de devis concurrent. Un bien dont un diagnostic obligatoire est expiré ne peut jamais être mis en location.
* **`RM-05`** *(JMS topic, WebSocket)* : Un incident classé **grave** (dégât des eaux, fuite de gaz, panne d'électricité…) est notifié au gestionnaire et au technicien d'astreinte en **moins d'1 minute**, en temps réel et par e-mail.

---

## 4. Briques d'architecture à mettre en place
* **API Gateway (`api-gateway`, Spring Cloud Gateway)** :
  * Point d'entrée unique : validation JWT Keycloak, routage, **Rate Limiting** (100 req/min/utilisateur), propagation d'un **identifiant de corrélation**.
* **Découverte de services (`discovery-service`)** : **Eureka** ou **Consul** + **configuration centralisée**.
* **Simulateur SOAP (`garantie-soap-service`)** : Service JAX-WS dans son conteneur séparé + livraison du fichier **WSDL**.
* **Messaging (ActiveMQ Artemis ou RabbitMQ)** : ≥ 1 queue (incidents), ≥ 1 topic (événements métier), messages persistants, **DLQ** (Dead Letter Queue).
* **Résilience & API** : **Resilience4j** (Circuit Breaker + Retry), health checks (`/actuator/health`), documentation **OpenAPI/Swagger** par service, versionnement `/api/v1`, **DTO obligatoires**.

---

## 5. Collaboration avec les autres membres & Tests
* **Avec E1 & E2** : Tu exposes des API REST propres derrière le Gateway et tu consommes/émets des événements JMS avec le cœur.
* **Avec E4** : Tu sécurises chaque microservice en **OAuth2 Resource Server** (JWT Keycloak), tu configures les appels `client_credentials` inter-services et tu fournis les endpoints Actuator/métriques pour Prometheus.
* **Tests obligatoires** : Tests unitaires (JUnit 5 + Mockito), tests d'intégration (Testcontainers), tests **`RM03Test`**, **`RM04Test`**, **`RM05Test`**, et relecture d'au moins **30 % des PR** de l'équipe.

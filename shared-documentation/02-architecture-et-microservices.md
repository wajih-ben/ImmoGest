# Architecture technique et Microservices

## 1. Vue d'ensemble : une architecture hybride en 4 couches

ImmoGest combine un **cœur Jakarta EE** (pour la logique centrale et les transactions) et **4 microservices** (pour les domaines périphériques), le tout protégé par une **API Gateway** :

1. **Portails frontaux**
   * Portail interne (JSP / JSTL : agence et propriétaires)
   * Espace locataire (candidature, bail, loyers)
2. **Passerelle & Identité**
   * **API Gateway (Spring Cloud Gateway)** : point d'entrée unique (validation JWT, routage, rate limiting, ID de corrélation)
   * **Keycloak 24+** : OIDC, rôles, génération des jetons JWT
3. **Couche applicative**
   * **Cœur Jakarta EE** (WildFly 31+ / Payara 6+) : biens, visites, candidatures, baux, messagerie, administration
   * **4 Microservices** (Spring Boot 3 / Quarkus) : `maintenance-service`, `incident-service`, `rent-service`, `notification-service`
4. **Infrastructure partagée (Docker Compose)**
   * **PostgreSQL 16** (1 base par service), **MongoDB 7** (`notification-service`), **Redis** (cache, sessions)
   * **ActiveMQ Artemis / RabbitMQ** (broker JMS / AMQP + DLQ)
   * **Simulateur SOAP « Garantie loyers »** (conteneur séparé)
   * **MailHog** (emails dev), **Prometheus + Grafana** (métriques et tableaux de bord)

---

## 2. Contraintes d'architecture obligatoires

* **Isolation des données** : 1 base de données par microservice, aucune table partagée entre services.
* **DTO obligatoires** : aucune entité JPA n'est exposée hors de sa couche.
* **Communication** :
  * **Synchrone** en REST/JSON (ou SOAP/XML pour la Garantie loyers).
  * **Asynchrone** via JMS ou RabbitMQ.
* **Conteneurisation** : chaque composant s'exécute dans son propre conteneur Docker.

---

## 3. Rôle détaillé de chaque service

| Composant | Technologie | Base de données | Responsabilités |
| :--- | :--- | :--- | :--- |
| **Cœur ImmoGest** | Jakarta EE 10 (WildFly / Payara) | PostgreSQL | Biens, propriétaires, visites, candidatures, baux, états des lieux, messagerie WebSocket, tableau de bord, admin/audit |
| **`maintenance-service`** | Spring Boot 3 / Quarkus | PostgreSQL | Prestataires, contrats d'entretien, ordres d'intervention, devis (> 5 000 MAD), alertes diagnostics expirés |
| **`incident-service`** | Spring Boot 3 / Quarkus | PostgreSQL | Réception asynchrone des déclarations d'incidents, cycle de vie, priorisation et alertes incidents graves |
| **`rent-service`** | Spring Boot 3 / Quarkus | PostgreSQL | Appels de loyers mensuels, paiements, quittances PDF, reversements, client SOAP Garantie loyers |
| **`notification-service`** | Spring Boot 3 / Quarkus | MongoDB 7 | Consommation des événements métier, envoi email (MailHog), SMS simulé, notifications temps réel, historique lu/non lu |
| **Garantie loyers** | JAX-WS (SOAP) | — | Simulateur externe retournant les conditions de prise en charge d'un impayé (WSDL livré) |

---

## 4. Infrastructure des microservices (briques essentielles)

* **API Gateway (Spring Cloud Gateway)** :
  * Aucun client n'appelle directement un microservice.
  * Valide le jeton Keycloak, limite à **100 req/min/utilisateur** sur les API publiques, propage un **identifiant de corrélation** pour tracer les logs entre services.
* **Découverte de services (Eureka ou Consul)** :
  * Annuaire dynamique : chaque microservice s'y enregistre au démarrage pour être trouvé sans IP codée en dur.
* **Configuration centralisée** :
  * Centralise les configurations des microservices.
* **Circuit Breaker & Retry (Resilience4j ou MicroProfile Fault Tolerance)** :
  * Protège contre la panne d'un service distant (ex. si le simulateur SOAP est indisponible, le dossier passe en `EN_ATTENTE_GARANTIE` sans faire planter `rent-service`).
* **Messagerie asynchrone (JMS / RabbitMQ)** :
  * **Queue** (ex. déclarations d'incidents) : 1 message consommé par 1 destinataire.
  * **Topic** (ex. événements métier) : diffusé à plusieurs abonnés (`notification-service`, etc.).
  * **DLQ (Dead Letter Queue)** : file d'erreur pour récupérer les messages qui ont échoué.

---

## 5. Choix techniques retenus pour notre équipe (dès le début)

En accord avec le fonctionnement de l'équipe, nous utilisons dès le démarrage les services managés suivants (configurés via `.env` et `.env.example`, sans aucun secret dans Git) :

| Besoin | Choix retenu dès le début | Précision par rapport au cahier des charges |
| :--- | :--- | :--- |
| **PostgreSQL 16** | **Neon** (Postgres managé) | 1 base de données dédiée par service (Cœur, `maintenance-service`, `incident-service`, `rent-service`). |
| **MongoDB 7** | **MongoDB Atlas** (hébergé) | Utilisé par `notification-service`. |
| **Envoi d'e-mails** | **Resend** | Configuré via API/SMTP pour les notifications e-mail (`F-26`) ; profil **MailHog** conservable en secours hors-ligne. |
| **Authentification** | **Clerk** (OIDC / JWT + Google Login) | Remplace Keycloak (`S-01`) pour simplifier la gestion des comptes/OAuth ; à faire valider par l'enseignant (et conserver les 7 rôles RBAC dans le JWT). |
| **IA (Bonus)** | **OpenAI** | Ajouté après la mise en place du socle principal, sans bloquer les règles `RM-01` à `RM-08`. |

> **Note importante (semaine 1)** : Le cahier des charges précisant que toute déviation par rapport à la stack 100 % conteneurisée locale doit être validée par l'enseignant en semaine 1, il faudra lui confirmer l'usage de **Neon**, **MongoDB Atlas** et **Resend**, et vérifier que `docker compose up -d` démarre toute la plateforme immédiatement avec le `.env` configuré.


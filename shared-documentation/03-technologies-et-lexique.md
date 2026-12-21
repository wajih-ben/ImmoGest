# Technologies utilisées et lexique simple

Ce document explique simplement **ce qu'est chaque technologie** et **son rôle exact dans ImmoGest**.

---

## 1. Couche Web & Temps réel

* **Servlet** : Classe Java côté serveur qui reçoit les requêtes HTTP (formulaires, clics, upload de fichiers) et renvoie les réponses. Dans ImmoGest : contrôleur frontal/par module (MVC) + upload multipart (`F-04`).
* **Filter (Filtre HTTP)** : Intercepteur placé devant les Servlets. Minimum **3 filtres** requis : sécurité & en-têtes HTTP, journalisation, encodage.
* **Listener** : Écouteur d'événements du serveur (démarrage de l'application, création/destruction de session).
* **JSP / JSTL / EL** : Pages HTML dynamiques générées côté serveur.
  * **0 scriptlet Java** (`<% ... %>` interdit).
  * Utilisation de **JSTL** (`c:`, `fmt:`) et **EL** (`${...}`).
  * Au moins **1 tag personnalisé** (`.tag`), mise en page commune (en-tête, menu par rôle) et **i18n** français / anglais.
* **WebSocket** : Tunnel bidirectionnel permanent entre le navigateur et le serveur pour le temps réel sans rechargement de page (fil d'info résidence `F-28`, chat locataire-gestionnaire `F-29`, notifications temps réel `F-26`).

---

## 2. Cœur Métier Jakarta EE

* **JPA / Hibernate** : Fait le lien entre les objets Java et PostgreSQL.
  * Minimum **15 entités**, relations `1-1`, `1-N` et `N-N`.
  * Au moins 1 héritage (`@Inheritance`, ex. `Bien` → `Appartement`, `Maison`, `Local`).
  * `@Embeddable`, requêtes nommées, **Criteria API** pour la recherche multicritère (`F-05`), pagination, `@Version` (verrouillage optimiste), callbacks `@PrePersist`.
* **Bean Validation** : Annotations de validation automatique des données (ex. règle personnalisée sur les 33 % de revenus dans `RM-02`).
* **EJB (Enterprise JavaBeans)** :
  * `@Stateless` : services métier sans état (baux, biens, visites).
  * `@Stateful` : conserve l'état d'un parcours multi-étapes (candidature `F-07`).
  * `@Singleton @Startup` : instance unique lancée au démarrage (cache des référentiels et tableau de bord).
  * `@Schedule` : tâches planifiées (expiration 72 h / 48 h `RM-01`, rappels J-1 `F-10`).
  * `@Asynchronous` : traitements en arrière-plan non bloquants.
  * `@AroundInvoke` : intercepteur d'audit sur lecture/écriture (`RM-08`).
* **JTA (Java Transaction API)** : Gestion explicite des transactions (`REQUIRED`, `REQUIRES_NEW`) pour garantir l'intégrité des données.

---

## 3. APIs & Messagerie entre services

* **JAX-RS (API REST)** : Exposition d'API JSON versionnées (`/api/v1/...`), documentées avec **OpenAPI / Swagger**, utilisant exclusivement des **DTO** et une gestion centralisée des erreurs (`ExceptionMapper`).
* **JAX-WS (SOAP)** : Service web XML avec contrat **WSDL** utilisé pour le simulateur « Garantie loyers » (conteneur séparé) et appelé depuis `rent-service` (`RM-03`).
* **JMS (Java Message Service)** : Échanges asynchrones via ActiveMQ Artemis ou RabbitMQ, avec messages persistants, **MDB (Message-Driven Beans)** côté Jakarta EE, au moins **1 queue**, **1 topic** et une **DLQ** (Dead Letter Queue).

---

## 4. Bases de données & Stockage

* **PostgreSQL 16** : Base relationnelle principale (1 base dédiée par service).
* **MongoDB 7** : Base NoSQL orientée documents, utilisée par `notification-service`.
* **Redis** : Base en mémoire vive utilisée pour le cache et la gestion des sessions.
* **Stockage fichiers hors base** : Les pièces uploadées (PDF, JPG, PNG ≤ 10 Mo) sont vérifiées (type MIME réel, taille), renommées aléatoirement et stockées hors de la racine web.

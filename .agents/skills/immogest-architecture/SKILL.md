---
name: immogest-architecture
description: >-
  Référentiel unique et contrats techniques d'ImmoGest pour tous les agents et étudiants (E1, E2, E3, E4).
  Contient les noms exacts des bases de données, tables, collections, variables d'environnement, modules Maven,
  rôles Keycloak, contrats JMS/REST/SOAP et règles anti-conflit. À lire OBLIGATOIREMENT avant toute écriture de code.
---

# ImmoGest — Référentiel & Contrats Anti-Conflit (E1, E2, E3, E4)

> **Règle d'or** : Ne jamais inventer de nom de base, de table, de colonne, de variable d'environnement ou de rôle différent de ce référentiel. Tout ajout ou modification de schéma doit être mis à jour dans `security-devops/db/`.

---

## 1. Répartition des dossiers, modules Maven & Git

|  Membre  | Dossier                      | Artifact Maven                                      | Package Java racine | Responsabilité                                                                                                                                                                   |
| :------: | :--------------------------- | :-------------------------------------------------- | :------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Tous** | `/`                          | `com.immogest:immogest-parent` (`0.1.0-SNAPSHOT`)   | `com.immogest`      | POM parent, Java 21, Jakarta EE 10                                                                                                                                               |
|  **E1**  | `core-business/`             | `com.immogest:immogest-core` (`jar`)                | `com.immogest.core` | JPA, EJB, `F-01`..`F-14`, `RM-01`, `RM-02`, `RM-06`, `RM-07`                                                                                                                     |
|  **E2**  | `web-interface/`             | `com.immogest:immogest-web` (`war`, `immogest.war`) | `com.immogest.web`  | Servlets, Filters, Listener, JSP/JSTL, WebSocket, `F-28`..`F-32`                                                                                                                 |
|  **E3**  | `microservices-integration/` | Sous-modules Spring Boot 3 / Quarkus                | `com.immogest.ms.*` | `api-gateway`, `discovery-service`, `maintenance-service`, `incident-service`, `rent-service`, `notification-service`, `garantie-soap-service`, `F-15`..`F-27`, `RM-03`..`RM-05` |
|  **E4**  | `security-devops/`           | Configs infra, DB, Keycloak, CI/CD                  | —                   | `S-01`..`S-18`, `RM-08`, `F-33`..`F-35`, `D-01`..`D-14`                                                                                                                          |

### Règles Git & Qualité

- Branches : `main` (protégée), `develop`, `feature/F-xx-description`, `fix/...`.
- Commits conventionnels référençant l'issue (`feat: ... (#12)`).
- Tests obligatoires : `RM01Test` .. `RM08Test` (JUnit 5 + Mockito + Testcontainers/Arquillian), couverture **JaCoCo >= 60 %**.
- **Interdiction absolue** de commiter `.env`, `.env.local`, `data/`, `target/`, `node_modules/`.

---

## 2. Variables d'environnement exactes (`.env.local` / `.env.example`)

> **Ne jamais écrire de valeurs secrètes dans le code Java ou les fichiers commités.** Toujours lire les variables ci-dessous :

### PostgreSQL (Neon)

- `DATABASE_URL` — Connexion poolée par défaut (Neon CLI)
- `DATABASE_URL_UNPOOLED` — Connexion directe (migrations)
- `NEON_CORE_DB_URL` — `jdbc:postgresql://<host>/immogest_core?sslmode=require`
- `NEON_CORE_DB_USER` / `NEON_CORE_DB_PASSWORD`
- `NEON_MAINTENANCE_DB_URL` — `jdbc:postgresql://<host>/immogest_maintenance?sslmode=require`
- `NEON_INCIDENT_DB_URL` — `jdbc:postgresql://<host>/immogest_incident?sslmode=require`
- `NEON_RENT_DB_URL` — `jdbc:postgresql://<host>/immogest_rent?sslmode=require`

### WildFly / JPA (Cœur Jakarta EE)

- Persistence Unit (`persistence.xml`) : `immogestPU` (`transaction-type="JTA"`)
- JNDI Datasource : `java:jboss/datasources/ImmoGestDS` (configuré via `security-devops/wildfly/configure-neon-datasource.cli`)

### MongoDB Atlas

- `MONGODB_ATLAS_URI` — Base cible : `immogest_notifications`

### Resend (E-mails)

- `RESEND_API_KEY`
- `RESEND_FROM_EMAIL`

### Clerk (Authentification & Rôles JWT — remplace Keycloak)

- `CLERK_PUBLISHABLE_KEY`
- `CLERK_SECRET_KEY`
- `CLERK_ISSUER_URL` (`https://<instance>.clerk.accounts.dev`)
- `CLERK_JWKS_URL` (`https://<instance>.clerk.accounts.dev/.well-known/jwks.json`)

### Broker JMS / RabbitMQ & Stockage fichiers

- `BROKER_USER` / `BROKER_PASSWORD`
- `UPLOAD_STORAGE_DIR` (`./data/uploads` — hors racine web)

### OpenAI (Bonus IA optionnel)

- `OPENAI_API_KEY` (uniquement pour les fonctions bonus non bloquantes)

---

## 3. Bases de données, Tables & Relations (0 conflit)

**Contrainte stricte** : 1 base par service, **aucune table partagée**, **aucune clé étrangère SQL inter-bases**. Les liens inter-services utilisent uniquement des **IDs logiques** (`bien_id`, `bail_id`, `locataire_id`, `proprietaire_id`, `incident_id`, `technicien_id`).

### Base 1 : `immogest_core` (Neon PostgreSQL — `security-devops/db/01-immogest-core.sql`)

**22 tables exactes** :

1. `agence` (`id`, `nom`, `ville`, `adresse`, `telephone`, `email`, `created_at`)
2. `utilisateur` (`id`, `keycloak_id`, `login`, `email`, `nom`, `prenom`, `telephone`, `role`, `actif`, `agence_id`, `created_at`)
3. `delegation_portefeuille` (`id`, `gestionnaire_source_id`, `gestionnaire_cible_id`, `date_debut`, `date_fin`, `motif`, `active`, `created_at`) — max 30 jours
4. `proprietaire` (`id`, `utilisateur_id`, `nom`, `prenom`, `email`, `telephone`, `iban`, `adresse`, `created_at`)
5. `mandat_gestion` (`id`, `proprietaire_id`, `reference`, `taux_honoraires`, `date_debut`, `date_fin`, `statut`, `created_at`)
6. `type_bien` (`id`, `code`, `libelle`)
7. `residence` (`id`, `nom`, `adresse`, `ville`, `quartier`)
8. `bien` (`id`, `reference`, `type_discriminant`, `type_bien_id`, `proprietaire_id`, `mandat_id`, `gestionnaire_id`, `residence_id`, `rue`, `ville`, `quartier`, `code_postal`, `surface`, `nb_pieces`, `loyer_base`, `charges`, `statut`, `version`, `created_at`) — **héritage JPA `JOINED` + `@Version` (`RM-07`)**
9. `appartement` (`id` FK->`bien`, `etage`, `ascenseur`, `balcon`)
10. `maison` (`id` FK->`bien`, `surface_jardin`, `garage`)
11. `local_commercial` (`id` FK->`bien`, `activite_autorisee`, `vitrine`)
12. `document_bien` (`id`, `bien_id`, `categorie`, `nom_original`, `chemin_stockage`, `type_mime`, `taille_octets`, `date_expiration`, `created_at`)
13. `candidat` (`id`, `utilisateur_id`, `nom`, `prenom`, `email`, `telephone`, `situation_pro`, `bloque_impayes`, `created_at`)
14. `visite` (`id`, `bien_id`, `agent_id`, `candidat_id`, `date_debut`, `date_fin`, `statut`, `compte_rendu`, `rappel_envoye`, `created_at`)
15. `candidature` (`id`, `bien_id`, `candidat_id`, `revenus_foyer`, `a_garant`, `nom_garant`, `revenus_garant`, `statut`, `rang_attente`, `justification_forcage`, `date_proposition`, `date_limite_signature`, `version`, `created_at`)
16. `bail` (`id`, `reference`, `bien_id`, `locataire_id`, `candidature_id`, `date_debut`, `date_fin`, `loyer_mensuel`, `charges_mensuelles`, `depot_garantie`, `derniere_revision`, `indice_revision`, `statut`, `chemin_pdf`, `version`, `created_at`)
17. `etat_des_lieux` (`id`, `bail_id`, `type_edl`, `date_edl`, `observations`, `chemin_pdf`, `created_at`)
18. `ligne_etat_lieux` (`id`, `etat_des_lieux_id`, `piece`, `element`, `etat`, `commentaire`)
19. `message_residence` (`id`, `residence_id`, `auteur_id`, `titre`, `contenu`, `date_envoi`)
20. `accuse_lecture` (`id`, `message_residence_id`, `utilisateur_id`, `date_lecture`)
21. `message_chat` (`id`, `bail_id`, `expediteur_id`, `contenu`, `lu`, `date_envoi`)
22. `journal_audit` (`id`, `utilisateur_login`, `action`, `entite`, `entite_id`, `details`, `adresse_ip`, `date_action`) — **Trigger `trg_journal_audit_no_update` bloque UPDATE/DELETE (`RM-08`)**

### Base 2 : `immogest_maintenance` (Neon PostgreSQL — `security-devops/db/02-immogest-maintenance.sql`)

**5 tables exactes** :

- `prestataire`, `contrat_entretien` (réf. logique `bien_id`), `ordre_intervention` (réf. logiques `bien_id`, `incident_id`), `devis` (`est_concurrent`, `valide_proprietaire` pour `RM-04`), `alerte_diagnostic` (réf. logique `bien_id`, `bloquant_location` pour `RM-04`).

### Base 3 : `immogest_incident` (Neon PostgreSQL — `security-devops/db/03-immogest-incident.sql`)

**2 tables exactes** :

- `incident` (réf. logiques `bien_id`, `bail_id`, `locataire_id`, `technicien_id` ; `gravite`: `NORMALE`/`GRAVE` ; `statut`: `DECLARE` -> `QUALIFIE` -> `AFFECTE` -> `RESOLU` -> `CLOTURE`), `historique_incident`.

### Base 4 : `immogest_rent` (Neon PostgreSQL — `security-devops/db/04-immogest-rent.sql`)

**4 tables exactes** :

- `appel_loyer` (réf. logiques `bail_id`, `locataire_id`), `paiement`, `dossier_impaye` (`statut_garantie`: `EN_ATTENTE_GARANTIE`, `COUVERT`, `REFUSE`, `RECOUVREMENT`), `reversement_proprietaire` (réf. logiques `proprietaire_id`, `bien_id`).

### Base 5 : `immogest_notifications` (MongoDB Atlas — `security-devops/db/05-mongodb-notifications-init.mjs`)

**2 collections exactes** :

- `notifications` (`_id`, `destinataire_id`, `role`, `canal` `EMAIL|SMS|WEBSOCKET`, `type_evenement`, `titre`, `contenu`, `lu`, `statut_envoi`, `date_creation`)
- `event_logs` (`_id`, `correlation_id`, `source_service`, `event_type`, `payload`, `received_at`)

---

## 4. Contrats d'intégration (Sécurité, REST, JMS, SOAP)

### Rôles Clerk exacts (claim `role` dans le JWT)

`ADMIN`, `GESTIONNAIRE`, `AGENT_VISITE`, `TECHNICIEN`, `PROPRIETAIRE`, `COMPTABLE`, `LOCATAIRE`.

- Le template `__session` Clerk injecte `"role": "{{user.public_metadata.role}}"` dans le JWT.
- `utilisateur.keycloak_id` stocke l'ID utilisateur Clerk (`sub` du JWT, ex. `user_3...`).
- **Compte Admin initial** : `nahliamine95@gmail.com` (rôle `ADMIN` configuré dans Clerk `public_metadata`).

### Workflow Inscription & Gestion des Rôles (`F-33`)

1. **Auto-inscription (utilisateurs simples)** : tout nouvel inscrit (Google ou Email/Mot de passe) sans `public_metadata.role` reçoit automatiquement le rôle **`LOCATAIRE`** par défaut (en base `utilisateur` à la première connexion + côté sécurité).
2. **Attribution / changement de rôle par l'`ADMIN` (`F-33`)** : depuis l'interface Administration d'ImmoGest, l'`ADMIN` gère les utilisateurs (création, activation/désactivation, affectation à une agence) et attribue/modifie leurs rôles (`GESTIONNAIRE`, `AGENT_VISITE`, `TECHNICIEN`, `PROPRIETAIRE`, `COMPTABLE`, `ADMIN`, `LOCATAIRE`).
3. **Synchronisation double** : toute modification de rôle par l'`ADMIN` met à jour simultanément :
   - la table `utilisateur` dans Neon (`immogest_core`), et
   - Clerk via `PATCH https://api.clerk.com/v1/users/{id}/metadata` (avec `CLERK_SECRET_KEY`).

### Répartition par étudiant pour l'Auth & Gestion Admin (`F-33`)

- **E4 (Step 1 — Sécurité & Service Admin)** : Validation du JWT Clerk (JWKS/`CLERK_ISSUER_URL`), extraction `sub` + `role` (`LOCATAIRE` par défaut), client API Clerk (`PATCH /v1/users/{id}/metadata`), logique métier `F-33` / `F-34` (`RM-08`) / `F-35`.
- **E2 (Step 2 — Interface Web)** : Intégration **ClerkJS** (`CLERK_PUBLISHABLE_KEY`) dans le layout JSP (connexion/déconnexion/token) + Servlets/JSP de la console Administration (`F-33`) réservés au rôle `ADMIN`.
- **E1 (Step 3 — Cœur métier)** : Application des annotations `@RolesAllowed` et contrôle de propriété sur les EJB (en s'appuyant sur `Utilisateur` déjà en place).
- **E3 (Step 4 — Microservices)** : Validation du même JWT Clerk sur `api-gateway` et les 4 microservices (déjà préconfiguré via `${CLERK_ISSUER_URL}` dans `application.yml`) et contrôle RBAC sur les endpoints REST.
- **Interdit** d'exposer des entités JPA en REST/WebSocket : **DTO obligatoires**.
- Préfixe API REST : `/api/v1/...` + `ExceptionMapper` centralisé + OpenAPI/Swagger.
- En-tête de corrélation propagé par l'API Gateway : `X-Correlation-Id`.

### Destinations JMS / RabbitMQ canoniques

- **Queue incidents** : `immogest.incidents.queue` (`F-19` déclarations d'incidents)
- **Topic événements métier** : `immogest.events.topic` (`RM-01`, `RM-02`, `RM-04`, `RM-05`, baux, loyers)
- **Dead Letter Queue (DLQ)** : `immogest.dlq`

### Service SOAP (`RM-03`)

- Simulateur externe `garantie-soap-service` (JAX-WS, WSDL livré), appelé par `rent-service` avec **Resilience4j** (Circuit Breaker + Retry). En cas d'indisponibilité -> `EN_ATTENTE_GARANTIE`.

### Contrat officiel E1 ↔ E3

- Voir [shared-documentation/contrats/CONTRAT-E1-E3.md](../../shared-documentation/contrats/CONTRAT-E1-E3.md) pour le format exact de l'enveloppe JMS, le catalogue des `eventType`, les endpoints synchrones (`POST /api/v1/rents/schedules`, `GET /api/v1/maintenance/diagnostics/biens/{bienId}/eligibility`, historique paginé par `bienId`) et les règles d'idempotence / fail-closed.

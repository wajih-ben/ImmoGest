# ImmoGest — Plateforme distribuée de gestion immobilière locative

[![CI](https://img.shields.io/badge/CI-GitHub%20Actions-informational)](#)
[![Java](https://img.shields.io/badge/Java-21-orange)](#)
[![Jakarta EE](https://img.shields.io/badge/Jakarta%20EE-10%20(WildFly%2031%2B)-blue)](#)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3-brightgreen)](#)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)](#)

**ImmoGest** est une plateforme distribuée de gestion immobilière locative couvrant l'ensemble du cycle de vie d'une location : *biens, mandats, visites, candidatures, baux, états des lieux, loyers, incidents, interventions techniques, notifications et messagerie temps réel*.

> **Contexte académique** : Projet 8 — Programmation Distribuée J2EE / Jakarta EE (ENSAM Meknès — Université Privée de Fès, 2026).

---

## Documentation du projet

Toute l'analyse fonctionnelle, technique et organisationnelle est disponible dans [`shared-documentation/`](shared-documentation/) :

| Document | Description |
| :--- | :--- |
| [Idée du projet](shared-documentation/idee-du-projet.md) | Présentation métier simple : problème, solution et parcours d'une location |
| [Fonctionnalités & Acteurs](shared-documentation/01-fonctionnalites-et-acteurs.md) | Les 7 rôles RBAC, les 35 fonctionnalités (`F-01` à `F-35`) et les 8 règles métier (`RM-01` à `RM-08`) |
| [Architecture & Microservices](shared-documentation/02-architecture-et-microservices.md) | Architecture hybride 4 couches, Cœur Jakarta EE, 4 microservices, SOAP, Gateway et choix techniques (`Neon`, `MongoDB Atlas`, `Resend`, `Keycloak`) |
| [Technologies & Lexique](shared-documentation/03-technologies-et-lexique.md) | Explication détaillée de chaque technologie utilisée (Servlet, JSP/JSTL, JPA, EJB, WebSocket, JMS, JAX-RS, JAX-WS…) |
| [Sécurité & Tests](shared-documentation/04-securite-et-tests.md) | Exigences de sécurité (`S-01` à `S-18`), Keycloak, protections web, audit et tests (JUnit 5, Testcontainers, JaCoCo >= 60 %) |
| [DevOps & Livrables](shared-documentation/05-devops-et-livrables.md) | Git/GitHub (`D-01` à `D-14`), CI/CD, Docker Compose, Prometheus/Grafana, livrables et soutenance |
| [Contrat officiel E1 ↔ E3](shared-documentation/contrats/CONTRAT-E1-E3.md) | Enveloppe JMS, catalogue des événements, endpoints synchrones et règles d'idempotence |
| [Cahier des charges officiel (PDF)](shared-documentation/Projet_08_ImmoGest.pdf) | Sujet complet du projet |
| [Planification, UML & Schémas des bases (PDF)](shared-documentation/ImmoGest%20%E2%80%94%20Plan%20complet%20par%20membre%2C%20UML%20et%20sch%C3%A9mas%20des%20bases.pdf) | Plan de travail détaillé par membre, diagrammes UML et schémas des bases |

---

## Architecture globale (4 couches)

```text
[ Portail interne (JSP/JSTL) ]   [ Espace locataire ]
               \                        /
                v                      v
      [ API Gateway (Spring Cloud Gateway) ] <---> [ Keycloak 24+ (OIDC / JWT) ]
               |                        |
               v                        v
  [ Cœur Jakarta EE (WildFly) ]   [ Microservices (Spring Boot 3) ]
  - Biens & propriétaires         - maintenance-service
  - Visites & candidatures        - incident-service
  - Baux & états des lieux        - rent-service  ---> [ Garantie loyers (SOAP) ]
  - Messagerie WebSocket          - notification-service
  - Tableau de bord & Admin
               \                        /
                v                      v
  [ Infra : ActiveMQ/RabbitMQ • Neon (PostgreSQL) • MongoDB Atlas • Redis • Prometheus/Grafana ]
```

---

## Répartition de l'équipe et structure du dépôt

| Dossier | Membre | Bloc de responsabilité | Fiche détaillée | Périmètre |
| :--- | :---: | :--- | :--- | :--- |
| [`core-business/`](core-business/) | **E1** | Cœur métier Jakarta EE | [Guide E1](shared-documentation/repartition-equipe/E1-coeur-metier.md) | JPA, EJB (`Stateless`, `Stateful`, `Singleton`, `Timer`), `F-01` à `F-14`, `RM-01`, `RM-02`, `RM-06`, `RM-07` |
| [`web-interface/`](web-interface/) | **E2** | Couche web & temps réel | [Guide E2](shared-documentation/repartition-equipe/E2-couche-web-temps-reel.md) | Servlets, Filters, JSP/JSTL, i18n, WebSocket, `F-28` à `F-32`, tableau de bord |
| [`microservices-integration/`](microservices-integration/) | **E3** | Microservices & intégration | [Guide E3](shared-documentation/repartition-equipe/E3-microservices-integration.md) | `maintenance-service`, `incident-service`, `rent-service`, `notification-service`, Gateway, découverte, JMS, SOAP, `F-15` à `F-27`, `RM-03` à `RM-05` |
| [`security-devops/`](security-devops/) | **E4** | Sécurité & DevOps | [Guide E4](shared-documentation/repartition-equipe/E4-securite-devops.md) | Keycloak, Jakarta Security, `S-01` à `S-18`, audit `RM-08`, `F-33` à `F-35`, `D-01` à `D-14` |
| [`shared-documentation/`](shared-documentation/) | **Tous** | Documentation partagée | [Dossier docs](shared-documentation/) | Cahier des charges, architecture, UML, guides techniques |

---

## Démarrage rapide *(après `git clone`)*

1. **Setup initial** (JDK, dossiers `data/`, copie `.env.local`, build Maven, RabbitMQ optionnel) :
   ```powershell
   .\scripts\setup.ps1
   ```
2. Compléter **`.env.local`** à partir de [`.env.example`](.env.example) : Neon (`immogest_core` + bases E3), Clerk, MongoDB, `BROKER_*`, chemins d'upload.
3. **Plateforme locale complète** (E1 WildFly :8080 + E3 + console test :5500) :
   ```powershell
   .\scripts\start-all.ps1 -All
   ```
4. **E1 seul** (cœur + WAR `immogest`) :
   ```powershell
   .\scripts\start-wildfly.ps1
   ```
5. Guide détaillé : [`scripts/SETUP.md`](scripts/SETUP.md) — WildFly/JMS/JNDI : [`security-devops/wildfly/README.md`](security-devops/wildfly/README.md).

*(Docker Compose)* reste optionnel si l'équipe le fournit ; le parcours officiel de l'équipe utilise Neon + RabbitMQ local + scripts PowerShell.

---

## Rôles et comptes de démonstration *(jeu de données `D-11`)*

7 rôles configurés dans le realm Keycloak `immogest` :
- `ADMIN` — Administration, utilisateurs, rôles, agences et consultation du journal d'audit
- `GESTIONNAIRE` — Gestion de son portefeuille (biens, candidatures, baux)
- `AGENT_VISITE` — Planification et comptes rendus de visites
- `TECHNICIEN` — Traitement des interventions et incidents affectés
- `PROPRIETAIRE` — Suivi de ses biens, loyers encaissés, relevés et validation des devis
- `COMPTABLE` — Appels de loyers, quittances, relances et reversements
- `LOCATAIRE` — Candidature, signature de bail, paiement, incidents et messagerie

Premier compte **`ADMIN`** (Clerk + ligne `utilisateur` Neon) : `.\scripts\bootstrap-admin.ps1 -Email <votre-email> -ApplySql` — détail dans [`scripts/SETUP.md`](scripts/SETUP.md).

---

## Vidéo de démonstration

*Lien à ajouter lors du rendu final (`v1.0.0`, durée max 5 min).*

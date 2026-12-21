# E1 — Cœur métier Jakarta EE (`core-business/`)

## 1. Rôle et objectif
Tu es responsable du **cœur applicatif métier** d'ImmoGest (en **Jakarta EE 10**, déployé sur **WildFly 31+** ou **Payara 6+**).  
C'est toi qui modélises les données principales en base PostgreSQL (Neon) et qui implémentes la logique métier critique des biens, des visites, des candidatures et des baux.

---

## 2. Ton périmètre fonctionnel (`F-01` à `F-14`)

### Module 5.1 — Biens et propriétaires
* **`F-01`** : Créer, modifier, archiver un bien (adresse, type, surface, pièces, loyer, charges, propriétaire).
* **`F-02`** : Gérer les propriétaires et les mandats de gestion (honoraires, durée, biens confiés).
* **`F-03`** : Fournir l'historique chronologique par bien (baux, loyers, incidents, travaux).
* **`F-04`** : Gérer le stockage des documents (diagnostics, photos, bail signé) en PDF/JPG/PNG (10 Mo max, hors base, contrôle du type MIME réel).
* **`F-05`** : Implémenter la recherche multicritère paginée (ville, quartier, type, surface, loyer, disponibilité) avec **Criteria API**.

### Module 5.2 — Visites et candidatures
* **`F-06`** : Planning des visites par agent et par bien.
* **`F-07`** : Candidature en plusieurs étapes (bien, situation, revenus, garant, pièces, validation) avec un EJB **`@Stateful`**.
* **`F-08`** : Détection des conflits (un agent ou un bien ne peut pas avoir deux visites qui se chevauchent).
* **`F-09`** : Liste d'attente des candidats sur un bien et réaffectation automatique (`RM-01`).
* **`F-10`** : Rappels automatiques de visite à J-1 (`@Schedule`).

### Module 5.3 — Baux et états des lieux
* **`F-11`** : Rédaction du bail (durée, loyer, dépôt de garantie, révision annuelle).
* **`F-12`** : Contrôle de solvabilité du candidat (`RM-02`).
* **`F-13`** : État des lieux d'entrée et de sortie, pièce par pièce.
* **`F-14`** : Génération du bail et de l'état des lieux en **PDF**.

---

## 3. Tes règles métier obligatoires (`RM-01`, `RM-02`, `RM-06`, `RM-07`)

* **`RM-01`** *(Timer EJB, JMS, transaction JTA)* : Un candidat retenu qui ne signe pas le bail sous **72 h** perd le logement. Le logement passe automatiquement au suivant sur la liste d'attente (qui a **48 h** pour signer), et un événement JMS est publié.
* **`RM-02`** *(EJB, Bean Validation personnalisée, JMS)* : Une candidature dont le loyer dépasse **33 % des revenus** du foyer sans garant est bloquée. Le gestionnaire peut forcer avec une justification obligatoire → envoi d'une alerte JMS au propriétaire.
* **`RM-06`** *(EJB, JPQL, `@Version`)* :
  * Révision de loyer max 1 fois/an dans la limite de l'indice.
  * Un agent ne peut pas dépasser **10 visites/jour** ni avoir de chevauchement.
  * Au-delà de **2 mois d'impayés**, procédure de recouvrement + blocage de toute nouvelle candidature du locataire.
* **`RM-07`** *(Verrouillage optimiste `@Version` ou pessimiste JPA)* : Si deux gestionnaires attribuent simultanément le même bien à deux candidats (test avec 2 navigateurs en soutenance), **une seule attribution réussit** et l'autre affiche un message clair.

---

## 4. Technologies à utiliser impérativement
* **JPA / Hibernate** : ≥ 15 entités, relations `1-1`, `1-N`, `N-N`, ≥ 1 héritage (`@Inheritance` ex. `Bien` → `Appartement`, `Maison`, `Local`), `@Embeddable`, requêtes nommées, Criteria API, pagination, `@Version`, `@PrePersist`.
* **EJB** : `@Stateless` (services métier), `@Stateful` (`F-07`), `@Singleton @Startup` (cache référentiels), `@Schedule` (`RM-01`, `F-10`), `@Asynchronous`, gestion explicite des transactions JTA (`REQUIRED`, `REQUIRES_NEW`).
* **JAX-RS** : Exposer les endpoints REST `/api/v1/...` documentés en OpenAPI/Swagger, avec **DTO obligatoires** (jamais d'entité JPA exposée) et `ExceptionMapper`.
* **JMS** : Émettre les événements métier (candidature forcée, attribution, expiration, bail signé) vers le broker pour `notification-service`.

---

## 5. Collaboration avec les autres membres & Tests
* **Avec E2** : Tu lui fournis les services EJB/DTO qu'il appelle depuis ses Servlets/JSP.
* **Avec E3** : Tu publies les événements métier sur JMS et consommes les infos d'impayés/diagnostics si besoin (`RM-04`, `RM-06`).
* **Avec E4** : Tu appliques ses annotations de sécurité (`@RolesAllowed`, propriété de ressource) et son intercepteur d'audit (`RM-08`).
* **Tests obligatoires** : Tests unitaires (JUnit 5 + Mockito), tests d'intégration (Testcontainers/Arquillian), tests **`RM01Test`**, **`RM02Test`**, **`RM06Test`**, **`RM07Test`**, couverture **JaCoCo >= 60 %**, et relecture d'au moins **30 % des PR** de l'équipe.

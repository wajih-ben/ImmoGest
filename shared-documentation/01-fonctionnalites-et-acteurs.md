# Fonctionnalités, acteurs et règles métier

## 1. Les 7 acteurs (rôles RBAC)

Chaque rôle a une vue dédiée et des droits limités au strict nécessaire côté serveur :

| Rôle | Peut faire | Ne peut pas faire |
| :--- | :--- | :--- |
| `ADMIN` | Gérer utilisateurs, rôles, agences, types de biens ; consulter le journal d'audit | Lire les dossiers de candidature |
| `GESTIONNAIRE` | Gérer les biens de **son** portefeuille, les baux et les candidatures | Gérer le portefeuille d'un autre gestionnaire sans délégation explicite |
| `AGENT_VISITE` | Planifier les visites et saisir leurs comptes rendus | Voir les loyers et les dossiers financiers |
| `TECHNICIEN` | Traiter les interventions et les incidents qui lui sont affectés | Voir les dossiers financiers des locataires |
| `PROPRIETAIRE` | Voir ses biens, ses loyers encaissés, ses relevés de gestion, valider les devis | Voir les biens d'un autre propriétaire ou les pièces des candidats |
| `COMPTABLE` | Appels de loyers, quittances, reversements aux propriétaires, relances | Voir les pièces justificatives des candidats |
| `LOCATAIRE` | Candidater, signer son bail, payer, déclarer un incident, échanger avec son gestionnaire | Voir les données d'un autre locataire |

> **Délégation** : Un gestionnaire peut déléguer temporairement son portefeuille à un collègue pour une durée de **1 à 30 jours**. Toute délégation est tracée dans le journal d'audit.

---

## 2. Les 10 modules fonctionnels (`F-01` à `F-35`)

### Cœur Jakarta EE
* **5.1 Biens et propriétaires (`F-01` à `F-05`)**
  * `F-01` Créer, modifier, archiver un bien (adresse, type, surface, pièces, loyer, charges, propriétaire).
  * `F-02` Propriétaires et mandats de gestion (honoraires, durée, biens confiés).
  * `F-03` Historique chronologique par bien (baux, loyers, incidents, travaux).
  * `F-04` Documents (diagnostics, photos, bail signé) en PDF, JPG, PNG (10 Mo max, hors base, contrôle MIME).
  * `F-05` Recherche multicritère paginée (ville, quartier, type, surface, loyer, disponibilité).
* **5.2 Visites et candidatures (`F-06` à `F-10`)**
  * `F-06` Planning des visites par agent et par bien.
  * `F-07` Candidature en plusieurs étapes (bien, situation, revenus, garant, pièces, validation).
  * `F-08` Détection des conflits (pas de chevauchement pour un agent ou un bien).
  * `F-09` Liste d'attente des candidats et réaffectation automatique (`RM-01`).
  * `F-10` Rappels automatiques de visite à J-1.
* **5.3 Baux et états des lieux (`F-11` à `F-14`)**
  * `F-11` Rédaction du bail (durée, loyer, dépôt de garantie, révision annuelle).
  * `F-12` Contrôle de solvabilité du candidat (`RM-02`).
  * `F-13` État des lieux d'entrée et de sortie, pièce par pièce.
  * `F-14` Génération du bail et de l'état des lieux en PDF.
* **5.8 Messagerie (`F-28` à `F-29`)**
  * `F-28` Fil d'information en temps réel par résidence (coupures, travaux), avec accusé de lecture.
  * `F-29` Chat texte locataire-gestionnaire en temps réel, avec historique rattaché au bail.
* **5.9 Tableau de bord et reporting (`F-30` à `F-32`)**
  * `F-30` Indicateurs (taux d'occupation, durée moyenne de vacance, taux d'impayés, délai de résolution des incidents, honoraires).
  * `F-31` Filtres par ville, gestionnaire, propriétaire et période, avec graphiques.
  * `F-32` Export Excel et PDF.
* **5.10 Administration et audit (`F-33` à `F-35`)**
  * `F-33` Gestion des utilisateurs, rôles, agences et types de biens.
  * `F-34` Journal d'audit consultable et exportable (qui, quoi, quand, IP).
  * `F-35` Délégation temporaire de portefeuille entre gestionnaires.

### Microservices
* **5.4 Interventions — `maintenance-service` (`F-15` à `F-18`)**
  * `F-15` Prestataires et contrats d'entretien.
  * `F-16` Ordres d'intervention, devis et validation par le propriétaire.
  * `F-17` Alertes de devis élevés et d'échéance des diagnostics (`RM-04`).
  * `F-18` Historique des interventions et de leurs coûts.
* **5.5 Incidents — `incident-service` (`F-19` à `F-21`)**
  * `F-19` Réception asynchrone des déclarations d'incidents des locataires.
  * `F-20` Cycle de vie : `DECLARE` → `QUALIFIE` → `AFFECTE` → `RESOLU` → `CLOTURE`.
  * `F-21` Priorisation et signalement des incidents graves (`RM-05`).
* **5.6 Loyers — `rent-service` (`F-22` à `F-24`)**
  * `F-22` Appel de loyer mensuel automatique.
  * `F-23` Prise en charge des impayés via le service SOAP « Garantie loyers » (`RM-03`).
  * `F-24` Quittance en PDF, paiement (espèces, carte simulée, virement), relances et reversement au propriétaire.
* **5.7 Notifications — `notification-service` (`F-25` à `F-27`)**
  * `F-25` Consommation des événements métier (visites, baux, loyers, incidents).
  * `F-26` Envoi par email (MailHog dans Docker), SMS simulé et notification temps réel dans l'interface.
  * `F-27` Historique des notifications par utilisateur, avec statut lu ou non lu.

---

## 3. Les 8 règles métier obligatoires (`RM-01` à `RM-08`)

Chacune doit être démontrable en soutenance et couverte par au moins un test nommé `RMxxTest` :

| Code | Règle | Technologies attendues |
| :--- | :--- | :--- |
| `RM-01` | Candidat retenu a 72 h pour signer le bail, sinon perte du logement et proposition au suivant sur liste d'attente (48 h) | Timer EJB, JMS, transaction JTA |
| `RM-02` | Loyer > 33 % des revenus du foyer sans garant = candidature bloquée ; forçage possible par gestionnaire avec justification obligatoire + alerte propriétaire | EJB, Bean Validation personnalisée, JMS |
| `RM-03` | Prise en charge d'un impayé selon contrat SOAP « Garantie loyers » (plafond annuel par bail) ; si service indisponible → statut `EN_ATTENTE_GARANTIE` et recalcul ultérieur | JAX-WS client, circuit breaker, ordonnanceur |
| `RM-04` | Devis > 5 000 MAD exige l'accord du propriétaire + demande de devis concurrent ; bien avec diagnostic obligatoire expiré ne peut jamais être loué | Microservice interventions, JMS ou RabbitMQ |
| `RM-05` | Incident grave (dégât des eaux, fuite de gaz, panne d'électricité…) notifié au gestionnaire et au technicien d'astreinte en < 1 minute (temps réel + email) | JMS topic, WebSocket |
| `RM-06` | Révision de loyer max 1 fois/an dans la limite de l'indice ; agent max 10 visites/jour sans chevauchement ; > 2 mois d'impayés = procédure de recouvrement + blocage nouvelle candidature | EJB, JPQL, verrouillage optimiste (`@Version`) |
| `RM-07` | Attribution simultanée du même bien par deux gestionnaires (testée avec 2 navigateurs) : une seule réussit, l'autre reçoit un message clair | Verrouillage optimiste ou pessimiste JPA |
| `RM-08` | Toute lecture ou modification d'une candidature ou d'un bail est tracée (utilisateur, action, entité, date, IP) dans une table en insertion seule non modifiable même par `ADMIN` | Intercepteur EJB ou CDI, table en insertion seule |

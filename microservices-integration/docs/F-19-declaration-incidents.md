# F-19 — Réception asynchrone des déclarations d'incidents (`incident-service`)

## 1. Objectif métier
Permettre aux locataires (et gestionnaires) de déclarer un incident dans un logement, avec **réception asynchrone** via la file `immogest.incidents.queue` et enregistrement initial en statut `DECLARE`.

---

## 2. Règles et conditions métier
* **Référence unique** : générée automatiquement (`INC-<UUID_COURT>`).
* **Statut initial** : toujours `DECLARE` + création d'une première entrée dans `historique_incident` (`null -> DECLARE`).
* **Classification de gravité** : les catégories critiques (`DEGAT_EAUX`, `FUITE_GAZ`, `PANNE_ELEC`) passent automatiquement en `GRAVE` (sauf précision contraire explicite, préparant `F-21` / `RM-05`).
* **Réception asynchrone** : `IncidentDeclarationListener` consomme les messages `IncidentDeclare` sur `immogest.incidents.queue` (`CONTRAT-E1-E3.md`).

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)
* **Déclarer (`POST /api/v1/incidents`)** : `LOCATAIRE`, `GESTIONNAIRE`, `ADMIN` (`AGENT_VISITE` / `COMPTABLE` refusés `403`).
* **Consulter (`GET /api/v1/incidents`)** : `ADMIN`, `GESTIONNAIRE`, `TECHNICIEN`, `PROPRIETAIRE`, `LOCATAIRE`.
* **Non authentifié** : `401 Unauthorized`.

---

## 4. Endpoints REST (`/api/v1/incidents`)
* `POST /api/v1/incidents` — Déclarer un incident (`201 Created`)
* `GET /api/v1/incidents?bienId={id}&page=0&size=20` — Lister les incidents (paginés, triés par `dateDeclaration DESC`)
* `GET /api/v1/incidents/{id}` — Consulter un incident

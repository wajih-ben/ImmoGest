# F-21 & RM-05 — Priorisation et signalement des incidents graves (`incident-service`)

## 1. Objectif métier
Garantir que les **incidents graves** (`DEGAT_EAUX`, `FUITE_GAZ`, `PANNE_ELEC`, ou qualifiés `GRAVE`) soient **signalés en moins d'1 minute** au gestionnaire et au technicien d'astreinte (`RM-05`), et placés **en tête de file** dans le suivi opérationnel (`F-21`).

---

## 2. Règles et conditions métier (`RM-05`)
* **Détection immédiate** : dès qu'un incident est `GRAVE` (à la déclaration ou lors de la qualification) et que `alerteGraveEnvoyee == false` :
  * Publication immédiate de l'événement **`IncidentGraveDeclare`** sur `immogest.events.topic` (`CONTRAT-E1-E3.md`).
  * Passage de `alerteGraveEnvoyee = true` (aucun doublon d'alerte).
* **Incidents normaux (`NORMALE`)** : aucune alerte urgente émise.
* **Priorisation (`F-21`)** : `GET /api/v1/incidents/prioritaires` retourne les incidents non clôturés triés par gravité (`GRAVE` en premier) puis ancienneté (`dateDeclaration ASC`).

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)
* **`GET /api/v1/incidents/prioritaires`** : `ADMIN`, `GESTIONNAIRE`, `TECHNICIEN`.
* **`LOCATAIRE`** : refusé (`403 Forbidden`).

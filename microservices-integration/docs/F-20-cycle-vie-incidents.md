# F-20 — Cycle de vie des incidents (`incident-service`)

## 1. Objectif métier
Piloter le traitement complet d'un incident selon un **workflow strict à 5 états** avec traçabilité de chaque transition dans `historique_incident`.

---

## 2. Règles et conditions métier
* **Workflow strict** : `DECLARE` → `QUALIFIE` → `AFFECTE` → `RESOLU` → `CLOTURE`.
* **Transitions invalides bloquées** : tout saut d'étape (ex. `DECLARE` → `CLOTURE`) ou modification d'un incident déjà `CLOTURE` lève `BusinessException` (`422`).
* **Affectation (`AFFECTE`)** : exige obligatoirement un `technicienId` non nul.
* **Clôture (`CLOTURE`)** : renseigne automatiquement `dateCloture`.
* **Traçabilité** : chaque transition crée une entrée dans `historique_incident` (`ancienStatut`, `nouveauStatut`, `auteurId`, `commentaire`, `dateChangement`).

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)
* **Qualifier (`PATCH /api/v1/incidents/{id}/qualifier`)** : `GESTIONNAIRE`, `ADMIN`
* **Affecter (`PATCH /api/v1/incidents/{id}/affecter`)** : `GESTIONNAIRE`, `ADMIN`
* **Résoudre (`PATCH /api/v1/incidents/{id}/resoudre`)** : `TECHNICIEN`, `GESTIONNAIRE`, `ADMIN`
* **Clôturer (`PATCH /api/v1/incidents/{id}/cloturer`)** : `GESTIONNAIRE`, `ADMIN`, `LOCATAIRE`
* **Historique (`GET /api/v1/incidents/{id}/historique`)** : `ADMIN`, `GESTIONNAIRE`, `TECHNICIEN`, `PROPRIETAIRE`, `LOCATAIRE`

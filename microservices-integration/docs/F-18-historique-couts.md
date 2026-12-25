# F-18 — Historique des interventions et de leurs coûts (`maintenance-service`)

## 1. Objectif métier
Fournir une vue consolidée de **toutes les interventions techniques** réalisées sur un bien (`bienId`) et du **coût total engagé** (`coutTotalInterventions`), avec filtrage optionnel par période (`dateDebut` → `dateFin`).

---

## 2. Règles et conditions métier
* **Tri chronologique** : interventions triées par `dateCreation` décroissante (`DESC`).
* **Calcul des coûts** : somme des `coutFinal` des interventions en statut `TERMINE` (les interventions en cours sans coût final comptent pour `0`).
* **Filtrage par période** : si `dateDebut` et `dateFin` sont fournies, `dateFin` doit être `>= dateDebut` (sinon erreur `422 BusinessException`).

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)
* **Autorisés** : `ADMIN`, `GESTIONNAIRE`, `PROPRIETAIRE`, `COMPTABLE`, `TECHNICIEN`.
* **Refusés** : `LOCATAIRE` (`403 Forbidden`), utilisateur non authentifié (`401 Unauthorized`).

---

## 4. Endpoint REST
* `GET /api/v1/maintenance/interventions/biens/{bienId}/historique-couts?dateDebut=2026-01-01&dateFin=2026-12-31`

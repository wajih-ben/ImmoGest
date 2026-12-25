# F-22 — Appel de loyer mensuel automatique & création d'échéancier (`rent-service`)

## 1. Objectif métier
Générer automatiquement les **appels de loyers mensuels** pour chaque bail actif (via l'échéancier créé à la signature du bail par E1 ou via le batch mensuel `@Scheduled`), sans aucun doublon.

---

## 2. Règles et conditions métier
* **Calcul** : `montantTotal = montantLoyer + montantCharges` (`montantLoyer > 0`, `montantCharges >= 0`).
* **Idempotence (0 doublon)** : contrainte `UNIQUE (bail_id, mois, annee)` ; si l'échéancier d'un bail est déjà créé, `POST /api/v1/rents/schedules` renvoie `200 OK` sans recréer de lignes (contre `201 Created` lors de la première création).
* **Dates** : `dateFin >= dateDebut` obligatoire.
* **Notification** : chaque nouvel appel émis publie **`AppelLoyerEmis`** sur `immogest.events.topic`.

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)
* **`POST /api/v1/rents/schedules`** & **`POST /api/v1/rents/appels`** : `ADMIN`, `COMPTABLE`, `GESTIONNAIRE` (`LOCATAIRE`, `PROPRIETAIRE` refusés `403`).
* **`GET /api/v1/rents/loyers`** : `ADMIN`, `COMPTABLE`, `GESTIONNAIRE`, `PROPRIETAIRE`, `LOCATAIRE`.

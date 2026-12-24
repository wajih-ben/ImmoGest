# F-16 — Ordres d'intervention, Devis et Validation propriétaire (`maintenance-service`)

## 1. Objectif métier
Permettre à l'agence de créer et suivre les **ordres d'intervention** sur un bien, de recevoir les **devis** des prestataires et de faire **valider ou refuser** ces devis par le propriétaire avant la réalisation et la clôture des travaux.

---

## 2. Règles et conditions métier

### A. Ordre d'intervention (`ordre_intervention`)
* **Création** : rattaché obligatoirement à un `bienId` (et optionnellement à un `incidentId`). Si un `prestataireId` est fourni, il doit être **actif**.
* **Cycle de vie (`statut`)** : `CREE` → `ATTENTE_DEVIS` → `ATTENTE_ACCORD_PROPRIO` → `EN_COURS` → `TERMINE`.
* **Clôture** : impossible de clôturer un ordre déjà `TERMINE` ; le `coutFinal` doit être `>= 0` et `dateCloture` est renseignée automatiquement.

### B. Devis (`devis`)
* **Prestataire actif obligatoire** et **montant > 0**.
* Impossible de soumettre un devis sur un ordre déjà `TERMINE`.
* À la soumission, l'ordre passe en `ATTENTE_DEVIS` (ou `ATTENTE_ACCORD_PROPRIO` si le montant dépasse 5 000 MAD, complété par `F-17`/`RM-04`).
* **Validation** (`statut = ACCEPTE`) : affecte le prestataire à l'ordre, passe l'ordre en `EN_COURS`, marque `valideProprietaire = true` si validé par `PROPRIETAIRE`, et refuse les autres devis encore `SOUMIS` sur le même ordre.
* **Refus** (`statut = REFUSE`) : l'ordre reste en `ATTENTE_DEVIS`.

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)

| Rôle | Ordres d'intervention | Devis |
| :--- | :--- | :--- |
| `ADMIN`, `GESTIONNAIRE` | Créer + Consulter + Clôturer | Soumettre + Consulter |
| `PROPRIETAIRE` | Consulter (`GET`) | Consulter + **Valider / Refuser** |
| `TECHNICIEN` | Consulter + Clôturer | Consulter (`GET`) |
| `LOCATAIRE` | Accès refusé (`403 Forbidden`) | Accès refusé (`403 Forbidden`) |

---

## 4. Endpoints REST (`/api/v1/maintenance/...`)
* `POST /api/v1/maintenance/interventions` — Créer un ordre d'intervention (`201 Created`)
* `GET /api/v1/maintenance/interventions?bienId={id}` — Lister les ordres
* `GET /api/v1/maintenance/interventions/{id}` — Consulter un ordre
* `POST /api/v1/maintenance/interventions/{id}/devis` — Soumettre un devis (`201 Created`)
* `GET /api/v1/maintenance/interventions/{id}/devis` — Lister les devis d'un ordre
* `PATCH /api/v1/maintenance/devis/{devisId}/valider` — Valider un devis (`PROPRIETAIRE`, `ADMIN`)
* `PATCH /api/v1/maintenance/devis/{devisId}/refuser` — Refuser un devis (`PROPRIETAIRE`, `ADMIN`, `GESTIONNAIRE`)
* `PATCH /api/v1/maintenance/interventions/{id}/cloturer` — Clôturer avec coût final (`ADMIN`, `GESTIONNAIRE`, `TECHNICIEN`)

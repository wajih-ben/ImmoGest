# F-15 — Prestataires et Contrats d'entretien (`maintenance-service`)

## 1. Objectif métier
Gérer le **carnet d'artisans et prestataires externes** (plombier, électricien, serrurier, ascensoriste…) ainsi que les **contrats d'entretien réguliers** rattachés aux logements (`bien_id` du cœur `immogest_core`).

---

## 2. Règles et conditions métier

### A. Prestataire (`prestataire`)
* **Champs obligatoires** : `nom`, `specialite`, `email` (format e-mail valide).
* **Archivage logique (pas de suppression physique)** : un prestataire n'est jamais supprimé de la base pour préserver l'historique des travaux et coûts (`F-18`) ; sa désactivation passe `actif = false`.

### B. Contrat d'entretien (`contrat_entretien`)
* **Prestataire actif obligatoire** : impossible de créer un contrat pour un prestataire désactivé (`actif = false`).
* **Référence unique** : `reference` (ex. `CTR-2026-001`) doit être unique.
* **Cohérence des dates** : `dateFin` doit être postérieure ou égale à `dateDebut` (`dateFin >= dateDebut`).
* **Montant positif** : `montantAnnuel > 0`.
* **Statuts** : `ACTIF`, `EXPIRE` (si `dateFin` dépassée), `RESILIE` (résiliation manuelle sans suppression).

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)

| Rôle | Prestataires | Contrats d'entretien |
| :--- | :--- | :--- |
| `ADMIN`, `GESTIONNAIRE` | Lecture + Création + Modification + Désactivation | Lecture + Création + Résiliation |
| `TECHNICIEN`, `PROPRIETAIRE` | Lecture seule (`GET`) | Lecture seule (`GET`) |
| `LOCATAIRE`, autres | Accès refusé (`403 Forbidden`) | Accès refusé (`403 Forbidden`) |

---

## 4. Endpoints REST (`/api/v1/maintenance/...`)

### Prestataires
* `POST /api/v1/maintenance/prestataires` — Créer un prestataire (`201 Created`)
* `GET /api/v1/maintenance/prestataires?actifOnly=true` — Lister les prestataires
* `GET /api/v1/maintenance/prestataires/{id}` — Consulter un prestataire
* `PUT /api/v1/maintenance/prestataires/{id}` — Mettre à jour un prestataire
* `PATCH /api/v1/maintenance/prestataires/{id}/desactiver` — Désactiver logiquement un prestataire

### Contrats d'entretien
* `POST /api/v1/maintenance/contrats` — Créer un contrat (`201 Created`)
* `GET /api/v1/maintenance/contrats?bienId={id}` — Lister les contrats (filtrage optionnel par `bienId`)
* `PATCH /api/v1/maintenance/contrats/{id}/resilier` — Résilier un contrat (`statut = RESILIE`)

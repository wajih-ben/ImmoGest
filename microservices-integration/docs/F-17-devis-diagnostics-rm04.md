# F-17 & RM-04 — Alertes de devis élevés et échéance des diagnostics (`maintenance-service`)

## 1. Objectif métier
Protéger le propriétaire et le locataire via deux garde-fous obligatoires (**`RM-04`**) :
1. Contrôler les **devis élevés (> 5 000 MAD)** : accord du propriétaire + comparaison avec un devis concurrent + alerte.
2. Bloquer la mise en location de tout bien ayant un **diagnostic obligatoire expiré** et alerter sur les échéances.

---

## 2. Règles et conditions métier (`RM-04`)

### A. Devis élevé (> 5 000 MAD)
* Tout devis avec `montant > 5 000 MAD` :
  * Place automatiquement l'ordre d'intervention en statut **`ATTENTE_ACCORD_PROPRIO`**.
  * Publie l'événement **`DevisEleveSoumis`** sur `immogest.events.topic` (enveloppe `CONTRAT-E1-E3.md`).
  * Exige qu'au moins **un devis concurrent (`estConcurrent = true`)** ait été soumis sur le même ordre avant que le propriétaire puisse valider le devis.
  * Exige l'accord du **propriétaire** (`parProprietaire = true`) pour la validation.

### B. Diagnostics obligatoires & Éligibilité à la location
* Chaque bien possède des diagnostics (`DPE`, `GAZ`, `ELECTRICITE`, `AMIANTE`…) avec une `dateExpiration` et `bloquantLocation`.
* **Règle absolue** : si un diagnostic obligatoire (`bloquantLocation = true`) a `dateExpiration < aujourd'hui`, **`eligibleLocation = false`** — le bien ne peut jamais être loué (contrôlé par E1 via `GET /api/v1/maintenance/diagnostics/biens/{bienId}/eligibility`).
* **Scan d'alertes** : détecte les diagnostics expirés non encore notifiés, publie **`DiagnosticExpire`** sur `immogest.events.topic` et passe `alerteEnvoyee = true`.

---

## 3. Sécurité & Droits (RBAC via JWT Clerk)

| Endpoint | Rôles autorisés |
| :--- | :--- |
| `POST /api/v1/maintenance/diagnostics` | `ADMIN`, `GESTIONNAIRE`, `TECHNICIEN` |
| `GET /api/v1/maintenance/diagnostics/biens/{bienId}/eligibility` | Tout utilisateur/service authentifié (dont E1) |
| `GET /api/v1/maintenance/diagnostics/biens/{bienId}` | `ADMIN`, `GESTIONNAIRE`, `TECHNICIEN`, `PROPRIETAIRE` |
| `POST /api/v1/maintenance/diagnostics/scan-alertes` | `ADMIN`, `GESTIONNAIRE` |

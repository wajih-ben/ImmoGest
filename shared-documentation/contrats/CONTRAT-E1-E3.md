# Contrat d'interface officiel E1 ↔ E3 — ImmoGest

Ce document tranche et fixe les **contrats techniques officiels** entre le cœur Jakarta EE (**E1**) et les microservices Spring Boot (**E3**), en réponse aux points ouverts de [E1-E3-CONTRACTS-TO-AGREE.md](../../../core-business/E1-E3-CONTRACTS-TO-AGREE.md).

---

## 1. Contrats asynchrones (JMS / RabbitMQ)

### Destinations canoniques
* **Queue déclarations d'incidents (`F-19`)** : `immogest.incidents.queue`
* **Topic événements métier (`RM-01`, `RM-02`, `RM-04`, `RM-05`, `RM-06`)** : `immogest.events.topic`
* **Dead Letter Queue (DLQ)** : `immogest.dlq`

### Enveloppe JSON standard (tous les événements)
```json
{
  "eventId": "550e8400-e29b-41d4-a716-446655440000",
  "eventType": "BailSigne",
  "schemaVersion": 1,
  "occurredAt": "2026-12-24T10:45:00Z",
  "correlationId": "corr-12345",
  "aggregateId": "42",
  "payload": {}
}
```

### Catalogue des événements officiels

| `eventType` | Producteur | Destination | Consommateur(s) | Champs principaux du `payload` |
| :--- | :---: | :--- | :--- | :--- |
| `VisiteRappelJ1` | E1 | `immogest.events.topic` | `notification-service` | `visiteId`, `bienId`, `candidatId`, `agentId`, `dateDebut`, `emailCandidat` |
| `OffreAttribuee` | E1 | `immogest.events.topic` | `notification-service` | `candidatureId`, `bienId`, `candidatId`, `dateLimiteSignature` |
| `OffreExpiree` | E1 | `immogest.events.topic` | `notification-service` | `candidatureId`, `bienId`, `candidatIdExpirant`, `prochainCandidatId` |
| `CandidatureForcee` | E1 | `immogest.events.topic` | `notification-service` | `candidatureId`, `bienId`, `proprietaireId`, `gestionnaireId`, `justification` |
| `BailSigne` | E1 | `immogest.events.topic` | `notification-service`, `rent-service` (secours) | `bailId`, `bienId`, `locataireId`, `proprietaireId`, `dateDebut`, `dateFin`, `loyerMensuel`, `chargesMensuelles` |
| `LoyerRevise` | E1 | `immogest.events.topic` | `rent-service`, `notification-service` | `bailId`, `nouveauLoyer`, `dateEffet` |
| `BailTermine` | E1 | `immogest.events.topic` | `rent-service`, `notification-service` | `bailId`, `bienId`, `locataireId`, `dateFin` |
| `IncidentDeclare` | E2 / E1 | `immogest.incidents.queue` | `incident-service` | `bienId`, `bailId`, `locataireId`, `categorie`, `gravite`, `description` |
| `IncidentGraveDeclare` | E3 (`incident`) | `immogest.events.topic` | `notification-service`, E2 WebSocket | `incidentId`, `bienId`, `gestionnaireId`, `technicienId`, `categorie`, `dateDeclaration` |
| `DevisEleveSoumis` | E3 (`maintenance`) | `immogest.events.topic` | `notification-service` | `devisId`, `ordreInterventionId`, `bienId`, `proprietaireId`, `montant` |
| `DiagnosticExpire` | E3 (`maintenance`) | `immogest.events.topic` | `notification-service` | `bienId`, `typeDiagnostic`, `dateExpiration` |
| `RecouvrementOuvert` | E3 (`rent`) | `immogest.events.topic` | E1 (MDB), `notification-service` | `bailId`, `locataireId`, `bloqueImpayes` (`true`) |
| `EligibiliteModifiee` | E3 (`rent`) | `immogest.events.topic` | E1 (MDB) | `locataireId`, `bloqueImpayes` (`false`) |
| `AppelLoyerEmis` | E3 (`rent`) | `immogest.events.topic` | `notification-service` | `appelLoyerId`, `bailId`, `locataireId`, `mois`, `annee`, `montantTotal` |
| `QuittanceGeneree` | E3 (`rent`) | `immogest.events.topic` | `notification-service` | `paiementId`, `appelLoyerId`, `bailId`, `locataireId`, `refQuittancePdf` |

### Idempotence et reprise (sans modifier les tables SQL)
* **`notification-service` (MongoDB)** : déduplication par `eventId` dans la collection `event_logs`.
* **`rent-service`** : contrainte `UNIQUE (bail_id, mois, annee)` sur `appel_loyer` garantissant l'absence de doublon d'échéancier.
* **E1** : la mise à jour de `candidat.bloque_impayes` sur réception de `RecouvrementOuvert` / `EligibiliteModifiee` est naturellement idempotente.
* En cas d'échec de traitement après tentatives, le message est routé vers `immogest.dlq`.

---

## 2. Contrats synchrones REST (`E1 → E3`)

Tous les appels propagent `Authorization: Bearer <JWT_Clerk>` et `X-Correlation-Id`.

### A. Signature de bail → Création d'échéancier (`rent-service`)
* **Endpoint** : `POST /api/v1/rents/schedules`
* **Corps JSON** :
  ```json
  {
    "bailId": 42,
    "bienId": 10,
    "locataireId": 88,
    "proprietaireId": 15,
    "dateDebut": "2026-01-01",
    "dateFin": "2027-01-01",
    "loyerMensuel": 4500.00,
    "chargesMensuelles": 300.00,
    "idempotencyKey": "bail-42"
  }
  ```
* **Réponses** :
  * `201 Created` : échéancier initial créé → E1 passe `bail.statut = ACTIF` et publie `BailSigne`.
  * `200 OK` : échéancier déjà existant (idempotent) → E1 peut activer sans doublon.
  * `400 Bad Request` / `422` : rejet métier (ne pas activer le bail).
  * `503 Service Unavailable` : service indisponible (ne pas activer le bail ; réessayer).

### B. Contrôle des diagnostics obligatoires (`RM-04` — `maintenance-service`)
* **Endpoint** : `GET /api/v1/maintenance/diagnostics/biens/{bienId}/eligibility`
* **Réponse (`200 OK`)** :
  ```json
  {
    "bienId": 10,
    "eligibleLocation": false,
    "diagnosticsExpires": ["GAZ"]
  }
  ```
* **Règle en cas d'indisponibilité de `maintenance-service`** : **Fail-closed** (refus temporaire `503` côté E1) — conformément à `RM-04`, un bien ne doit jamais être loué sans vérification positive des diagnostics.

### C. Historique agrégé par bien (`F-03` / `F-18` / `F-21` / `F-24`)
Endpoints paginés (`?bienId={id}&page=0&size=20`), triés par date décroissante (`DESC`) :
* `GET /api/v1/maintenance/interventions?bienId={id}&page=0&size=20` *(tri : `dateCreation DESC`)*
* `GET /api/v1/incidents?bienId={id}&page=0&size=20` *(tri : `dateDeclaration DESC`)*
* `GET /api/v1/rents/loyers?bienId={id}&page=0&size=20` *(tri : `annee DESC, mois DESC`)*

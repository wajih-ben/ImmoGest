# Traçabilité des bases de données ImmoGest

Ce dossier contient **tous les scripts de création et d'initialisation** des 5 bases de données d'ImmoGest (versionnés dans Git pour garantir la reproductibilité et la traçabilité).

## Inventaire des bases

| # | Base de données | Moteur | Service(s) | Script |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `immogest_core` | PostgreSQL (Neon) | Cœur Jakarta EE (E1, E2, E4) | [01-immogest-core.sql](01-immogest-core.sql) |
| 2 | `immogest_maintenance` | PostgreSQL (Neon) | `maintenance-service` (E3) | [02-immogest-maintenance.sql](02-immogest-maintenance.sql) |
| 3 | `immogest_incident` | PostgreSQL (Neon) | `incident-service` (E3) | [03-immogest-incident.sql](03-immogest-incident.sql) |
| 4 | `immogest_rent` | PostgreSQL (Neon) | `rent-service` (E3) | [04-immogest-rent.sql](04-immogest-rent.sql) |
| 5 | `immogest_notifications` | MongoDB Atlas | `notification-service` (E3) | [05-mongodb-notifications-init.mjs](05-mongodb-notifications-init.mjs) |

## Principes appliqués
* **Isolation stricte** : aucune table partagée ni clé étrangère SQL entre bases.
* **Verrouillage optimiste (`RM-06`, `RM-07`)** : colonne `version` sur `bien`, `candidature`, `bail`.
* **Audit immuable (`RM-08`)** : trigger PostgreSQL `trg_journal_audit_no_update` bloquant tout `UPDATE` ou `DELETE` sur `journal_audit`.
* **Recherche multicritère (`F-05`)** : index composite `idx_bien_recherche` sur `bien`.

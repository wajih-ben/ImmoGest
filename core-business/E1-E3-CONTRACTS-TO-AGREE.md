# Contrats E1 ↔ E3 à convenir

Ce document est une proposition de discussion, **pas un contrat en vigueur**. E3 n'a pas encore convenu du format JMS ni de l'endpoint `rent-service` pour la signature du bail. Ne pas connecter un producteur ou modifier un état métier en supposant que ces échanges fonctionnent.

## Événements métier

- Destination connue : topic `immogest.events.topic`; la déclaration d'incident utilise `immogest.incidents.queue` et la DLQ est `immogest.dlq`.
- Enveloppe à confirmer : `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `correlationId`, `aggregateId`, `payload`.
- Types à définir avec E3 : attribution, expiration d'offre, candidature forcée, `BailSigne`, `BailTermine`, `LoyerRevise`, rappel de visite J-1.
- Pour chaque type : préciser les champs du payload, la version, les IDs logiques, la clé d'idempotence, l'accusé de traitement, le traitement des doublons et la reprise après échec. Le SQL actuel n'a ni table outbox dans `immogest_core` ni table inbox. La simple transaction JTA du cœur ne garantit pas à elle seule la livraison à E3.

## Signature et loyers

- Confirmer si la création de l'échéancier est déclenchée par `BailSigne` ou par un appel à `rent-service`, et dans quel ordre l'état local `bail.statut` devient `ACTIF`.
- Champs métier proposés pour la création : `bailId`, `bienId`, `locataireId`, `proprietaireId`, `dateDebut`, `dateFin`, `loyerMensuel`, `chargesMensuelles`, `idempotencyKey`.
- Définir les réponses en cas de bail déjà traité, de rejet métier et d'indisponibilité. Définir le comportement de reprise sans double échéancier.
- Définir les événements entrants `RecouvrementOuvert` / `EligibiliteModifiee`, dont dépend `candidat.bloque_impayes`.

## Diagnostics et historique

- Définir le contrôle synchrone ou asynchrone des diagnostics bloquants avant attribution et signature (`RM-04`), avec une règle en cas d'indisponibilité du service maintenance.
- Définir des endpoints de lecture filtrés par `bienId` pour les loyers, incidents et travaux, leur pagination, les dates utilisées pour le tri et la propagation de l'autorisation. `PropertyHistoryService.coreHistory` fournit déjà les baux et états des lieux du cœur.

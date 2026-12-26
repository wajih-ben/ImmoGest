# F-26 : Ecoute asynchrone RabbitMQ & journalisation event_logs (MongoDB)

## Objectif metier
Consommer les evenements metier publies par E1 et E3 sur `immogest.events.topic`, tracer chaque evenement dans la collection MongoDB `event_logs` (`immogest_notifications`) et declencher automatiquement les notifications correspondantes (`F-25`).

## Evenements pris en charge
- `AppelLoyerEmis` -> Notification `LOCATAIRE` (`WEBSOCKET`)
- `PaiementRecu` -> Notification `LOCATAIRE` (`WEBSOCKET`)
- `LoyerImpayeDetecte` -> Notification `GESTIONNAIRE` (`WEBSOCKET`)
- `ReversementEffectue` -> Notification `PROPRIETAIRE` (`WEBSOCKET`)
- `IncidentGraveDeclare` (`RM-05`) -> Alerte urgente `GESTIONNAIRE` (`WEBSOCKET`)
- `DiagnosticExpire` (`RM-04`) -> Alerte `GESTIONNAIRE` (`WEBSOCKET`)
- `DevisEleveSoumis` (`RM-04`) -> Demande d'accord `PROPRIETAIRE` (`WEBSOCKET`)

## Endpoints REST (Consultation audit technique)
- `GET /api/v1/notifications/events?correlationId={id}` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`)
- `GET /api/v1/notifications/events?eventType={type}` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`)

# F-25 : Notifications multi-canaux (Email Resend, SMS, WebSocket) & MongoDB Atlas

## Objectif metier
Envoyer et historiser les notifications destinees aux acteurs d'ImmoGest (locataires, proprietaires, gestionnaires, techniciens, comptables) dans MongoDB Atlas (`immogest_notifications.notifications`).

## Regles metier
- Canaux supportes : `EMAIL`, `SMS`, `WEBSOCKET`. Tout autre canal -> `422 BusinessException`.
- Canal `EMAIL` : appel a l'API REST Resend (`POST https://api.resend.com/emails`) avec `RESEND_API_KEY` et `RESEND_FROM_EMAIL`. Si l'envoi reussit -> `statut_envoi = ENVOYE`, sinon `statut_envoi = ECHEC` (non bloquant).
- Canal `SMS` et `WEBSOCKET` : journalisation / diffusion temps reel -> `statut_envoi = ENVOYE`.
- Toute notification creee commence avec `lu = false` et `date_creation = Instant.now()`.
- `PATCH /api/v1/notifications/{id}/lire` passe `lu = true` (404 si introuvable).

## Endpoints REST
- `POST /api/v1/notifications` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`, `TECHNICIEN`)
- `GET /api/v1/notifications?destinataireId={id}&nonLuesSeulement={bool}` (tous roles authentifies)
- `PATCH /api/v1/notifications/{id}/lire` (tous roles authentifies)

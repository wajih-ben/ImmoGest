# Console de test E1 ↔ E3 (test only)

Page HTML/Tailwind/JS autonome pour vérifier la connexion entre E1 (WildFly) et E3 (microservices) **sans écrire en base** (uniquement des `GET` et les endpoints de santé). Elle contient aussi une simulation locale de la réservation d'une maison.

## Démarrer

Lanceur CLI interactif (menu pour choisir E1 / microservice(s) E3 / console HTML test, avec statut en direct) :

```powershell
.\scripts\start-all.ps1          # menu interactif + tableau de statut
.\scripts\start-all.ps1 -All     # mode one-shot : tout démarrer
.\scripts\start-all.ps1 -Status  # afficher le statut des composants
.\scripts\start-all.ps1 -Stop    # arrêter tous les processus lancés
```

Le menu permet de démarrer tout, E1 seul, un ou plusieurs microservices E3 (ex. `1,3,4`), la console HTML, de suivre le statut en direct (`UP` / `WARN` / `EN COURS` / `ARRETE`), voir les logs et arrêter un ou plusieurs services. État et logs dans `data/run-all/` (ignoré par git).

Le lanceur charge `.env`, puis `.env.local` avec priorité aux valeurs locales. Ainsi les paramètres Clerk présents dans `.env` et les identifiants Neon présents dans `.env.local` sont tous disponibles aux processus lancés. Les scripts ne publient pas ces valeurs.

Ou lancer uniquement la console (si E1/E3 tournent déjà) :

```powershell
node test-e1-e3/server.mjs
# ouvrir http://localhost:5500
```

Le petit serveur Node (sans dépendance) sert `index.html` et relaie `/proxy/<service>/*` vers les services réels : cela évite les blocages CORS, car ni E1 ni E3 n'exposent d'en-têtes CORS aujourd'hui.

Ouvrir directement `index.html` en `file://` fonctionne techniquement (`?direct=1`), mais les appels échoueront tant que CORS n'est pas activé côté E1/E3. Utiliser `server.mjs`.

## Ports par défaut

| Cible | URL par défaut | Remarque |
| :--- | :--- | :--- |
| E1 (WildFly) | `http://localhost:8080/immogest` | contexte WAR `immogest` |
| API Gateway | `http://localhost:8091` | le Gateway est configuré sur `8080`, comme WildFly : le démarrer avec `SERVER_PORT=8091` (ou utiliser le mode Direct) |
| maintenance-service | `http://localhost:8081` | |
| incident-service | `http://localhost:8082` | |
| rent-service | `http://localhost:8083` | |
| notification-service | `http://localhost:8084` | |
| garantie-soap-service | `http://localhost:8085` | health uniquement |

Surcharge possible via variables d'environnement du serveur : `PORT`, `E1_URL`, `GATEWAY_URL`, `MAINTENANCE_URL`, `INCIDENT_URL`, `RENT_URL`, `NOTIFICATION_URL`, `SOAP_URL`.

## Ce que la page teste

La section **Démo · louer une maison** fournit trois identités fictives : propriétaire (Salma), locataire (Yassine) et gestionnaire (Amina). Le propriétaire publie une maison, le locataire dépose une candidature avec revenus et garant éventuel, puis le gestionnaire attribue la maison pour 72 heures. Un revenu insuffisant sans garant bloque la candidature à 33 % ; le gestionnaire peut la forcer avec un motif. Le statut et le journal restent dans le `sessionStorage` de l'onglet et le bouton **Recommencer la démo** les efface. Ce ne sont pas des comptes Clerk, ni des écritures E1 : la démo vérifie le parcours d'interface et les règles principales de façon illustrative, pas les transactions, la sécurité ou les événements réels.

1. **Santé des services** — `GET` publics sans JWT : `/actuator/health` des services E3, `/api/v1/referentiels/types-bien` pour E1.
2. **E1 → E3 (le vrai lien HTTP)** — `GET {E1}/api/v1/biens/{bienId}/historique?limit=…` avec `Authorization: Bearer <JWT>` et un `X-Correlation-Id` généré. E1 relaie ces en-têtes vers maintenance, incident et rent. Le résultat classe les entrées E1 (`BAIL`, `ETAT_DES_LIEUX`) et E3 (`INTERVENTION`, `INCIDENT`, `LOYER`).
   - `503` : E1 n'a pas pu joindre E3 → vérifier les bindings JNDI WildFly `java:global/immogest/MaintenanceServiceUrl`, `IncidentServiceUrl`, `RentServiceUrl` et le démarrage des services.
   - `401/403` : pont Clerk JWT → principal WildFly `GESTIONNAIRE` non configuré / jeton invalide / bien hors portefeuille.
3. **E1 · lectures protégées** — `/biens/{id}`, `/baux/{id}`, `/indicateurs`.
4. **E3 · appels API** — éligibilité diagnostics, interventions, diagnostics, incidents, loyers, notifications ; au choix en **Direct** (8081–8084) ou **via Gateway** (Eureka + `lb://`).
5. **Événements (asynchrone)** — lecture de `GET /api/v1/notifications/events` (MongoDB `event_logs`) filtrable par `eventType` et `correlationId`, pour observer le flux RabbitMQ E1 ↔ E3.
6. **Requête GET libre** — pour tester un autre endpoint sans modifier la page.

## Jeton

Coller un **JWT Clerk** contenant le claim `role` (gabarit Clerk `__session`). Le jeton reste dans `sessionStorage` de l'onglet et n'est jamais affiché dans les URL ni journalisé. La page décode `sub`, `role`, `exp` (sans vérifier la signature) pour aider à diagnostiquer un `401`/`403`. Le rôle `GESTIONNAIRE` est requis pour les lectures E1 ; les rôles attendus par chaque endpoint E3 sont indiqués sous l'URL.

Les appels HTTP de la page restent **en lecture seule** : aucun `POST`/`PATCH`, donc aucune écriture sur Neon ou MongoDB (y compris la production) et aucun événement déclenché. La réservation de démonstration ne quitte pas l'onglet.

## Rappels connus (audit E3)

- Aucune configuration RabbitMQ (`spring.rabbitmq.*`, files/exchanges/DLQ) côté E3 pour l'instant : la partie « Événements » restera vide tant que le broker n'est pas branché.
- Noms d'événements `rent-service` différents du contrat (`PaiementRecu`/`LoyerImpayeDetecte`/`ReversementEffectue` au lieu de `RecouvrementOuvert`/`EligibiliteModifiee`/`QuittanceGeneree`).
- Le parcours complet de signature de bail E1 (`LeaseSigningService.sign`, qui appelle l'éligibilité puis `POST /api/v1/rents/schedules`) n'a pas de route REST E1 : il n'est donc pas déclenchable depuis cette page.

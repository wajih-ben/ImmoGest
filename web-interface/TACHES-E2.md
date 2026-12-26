# Tâches E2 — interface web ImmoGest

État vérifié sur `feature/E2-web-interface` (après fusion de `origin/main` et ajout F-33) : le socle web, les filtres, Clerk, les écrans E1, la messagerie WebSocket, le tableau de bord, les exports et la console Admin F-33 sont implémentés (61 tests web verts). Les cases non cochées ci-dessous listent ce qu'il reste à raccorder ou valider en live. Ce plan suit le [guide E2](../shared-documentation/repartition-equipe/E2-couche-web-temps-reel.md). Les appels utilisables **aujourd'hui** sont détaillés dans [CONTRAT-E1-E2.md](CONTRAT-E1-E2.md). Revalider ce plan après toute évolution E1/E4.

## 1. Socle web, Tailwind et sécurité — priorité immédiate

- [x] Installer **Tailwind CSS v4** dans `web-interface/` avec `tailwindcss` et `@tailwindcss/cli`. Ajouter `package.json` et `package-lock.json` ; prévoir `npm run build:css` pour la production et `npm run watch:css` pour le développement. Compiler un fichier local `src/main/webapp/assets/css/app.css` depuis `src/main/tailwind/input.css` ; le WAR doit contenir ce CSS sans accès à un CDN. Voir la [procédure précise ci-dessous](#tailwind-css--livrable-attendu).
- [x] Ajouter un layout commun : en-tête, menu par rôle, zone de messages, contenu principal, pied de page. Les JSP sous `WEB-INF` sont affichées par `forward` depuis les Servlets ; les ressources statiques restent publiques sous `assets/`.
- [x] Définir les composants visuels réutilisables : boutons primaire/secondaire/destructif, champs et erreurs, cartes, tableaux responsives, pagination, badges de statut, confirmation d'action, états vide/chargement/erreur. Utiliser des classes Tailwind complètes dans les JSP, avec une palette et des espacements cohérents.
- [ ] Vérifier clavier et mobile en live : navigation au clavier, focus visible, labels associés, erreurs liées aux champs, annonces `aria-live` pour les messages, contraste lisible, tableau utilisable sur petit écran. Tester au moins les vues téléphone et bureau.

- [x] Construire le layout JSP/JSTL commun, sans scriptlet, avec navigation selon les sept rôles exacts de l'architecture : `ADMIN`, `GESTIONNAIRE`, `AGENT_VISITE`, `TECHNICIEN`, `PROPRIETAIRE`, `COMPTABLE`, `LOCATAIRE`. Ajouter i18n français/anglais, un tag `.tag`, pages d'erreur et sorties échappées.
- [x] Ajouter les trois filtres demandés (sécurité/en-têtes, journalisation, UTF-8) et au moins un `Listener`. Protéger tous les formulaires en écriture contre CSRF et valider les entrées côté serveur.
- [x] Intégrer ClerkJS avec `CLERK_PUBLISHABLE_KEY` conformément au [référentiel d'architecture](../.agents/skills/immogest-architecture/SKILL.md), puis faire valider avec E4 la propagation de l'identité `sub` et du rôle vers le principal/les rôles Jakarta EE utilisés par les EJB E1. Ne pas considérer un menu masqué comme un contrôle d'accès.
- [x] Ajouter des tests pour filtres, contrôleurs et autorisations, notamment accès direct à une URL hors rôle/portefeuille, CSRF absent et rendu de texte hostile.

### Tailwind CSS — livrable attendu

Depuis `web-interface/`, installer les deux paquets de la même version majeure avec `npm install -D tailwindcss@^4 @tailwindcss/cli@^4`. Ajouter au `package.json` les scripts suivants, puis enregistrer le fichier de verrouillage npm :

```json
{
  "scripts": {
    "build:css": "tailwindcss -i ./src/main/tailwind/input.css -o ./src/main/webapp/assets/css/app.css --minify",
    "watch:css": "tailwindcss -i ./src/main/tailwind/input.css -o ./src/main/webapp/assets/css/app.css --watch"
  }
}
```

L'entrée `src/main/tailwind/input.css` commence ainsi ; les chemins sont relatifs à cette entrée :

```css
@import "tailwindcss" source(none);
@source "../webapp";
@source "../java";
```

Le scan couvre les JSP, tags et éventuelles classes présentes dans les contrôleurs. Référence : [Tailwind CLI](https://tailwindcss.com/docs/installation/tailwind-cli) et [détection des classes](https://tailwindcss.com/docs/detecting-classes-in-source-files).

Relier la compilation CSS au packaging Maven ou à une étape CI obligatoire avant `mvn package`, puis vérifier que `assets/css/app.css` est présent dans `immogest.war`. Garder `node_modules/` hors Git. Le layout charge le CSS avec l'URL de contexte de l'application (`${pageContext.request.contextPath}/assets/css/app.css`). Utiliser des noms de classes complets dans les sources : Tailwind ne détecte pas une classe assemblée par concaténation comme `"bg-" + couleur`. Pour les variantes de statut, choisir explicitement parmi des chaînes complètes ou les déclarer dans la source CSS.

## 2. Écrans branchables sur E1 dès maintenant

- [x] **F-05 — recherche publique** : filtres `ville`, `quartier`, `type`, `surfaceMin/Max`, `loyerMin/Max`, pagination 0-based. Consommer `GET /api/v1/biens` ou `BienSearchService.searchAvailable`. N'afficher que les champs de `BienSummaryDto`.
- [x] **F-02 puis F-01 — création** : formulaire propriétaire + premier mandat via `OwnerMandateService.createOwnerWithMandate`, puis formulaire bien via `BienManagementService.create`. Le second utilise les IDs retournés par le premier. Prévoir une source autorisée pour les IDs de type de bien, résidence et mandat : E1 n'expose pas encore de catalogue public complet.
- [x] **F-06/F-08 — visites** : planning de l'agent, créneaux occupés du bien, création, déplacement, annulation et compte rendu via `VisitSchedulingService`. Ne pas fournir d'`agentId` côté navigateur. Afficher conflits d'horaires et plafond de 10 visites/jour.
- [x] **F-07/F-12 — candidature** : parcours en plusieurs étapes lié à une seule instance `ApplicationDraftService` `@Stateful` par session authentifiée ; `start`, `setGuarantor`, `submit`, puis `close` lorsque le parcours est terminé. Afficher `BLOQUEE_SOLVABILITE` et blocage pour impayés sans proposer de forçage inexistant.
- [x] **F-04 — documents** : formulaire multipart PDF/JPEG/PNG de 10 Mo maximum, liste de `DocumentBienDto`, téléchargement via `PrivateDocumentService.propertyDocument`. Servir les octets avec les en-têtes du [contrat de téléchargement](../core-business/API-DOWNLOAD.md), sans chemin privé dans la page.
- [x] **F-13 — états des lieux** : formulaire entrée/sortie avec au moins une ligne `piece`/`element`/`etat`, lecture et modification via `InspectionService`. Reprendre `InspectionDto.bailVersion` dans `InspectionUpdateRequest.expectedBailVersion`.
- [x] **F-03 — historique local** : afficher `PropertyHistoryService.coreHistory` avec une étiquette explicite « baux et états des lieux ». L'historique loyers/incidents/travaux (`includeE3=true`) est codé et prêt ; reste à valider en live avec les services E3 démarrés.

### Détail minimum par écran

| Écran E2 à créer | Contenu et actions | État d'erreur ou limite à montrer |
| :--- | :--- | :--- |
| Recherche et liste de biens | Formulaire GET partageable par URL, résultats `BienSummaryDto`, nombre total, pages précédente/suivante | Aucun résultat ; filtre invalide ; seuls les biens `DISPONIBLE` sont publics. |
| Création propriétaire puis bien | Deux formulaires séparés, récapitulatif des IDs retournés, validation serveur des montants/dates et confirmation après écriture | E-mail/référence déjà utilisés ; type/mandat invalide ; ne pas inventer une édition du propriétaire. |
| Planning agent | Choix de date, planning personnel, créneaux occupés du bien, création et déplacement, annulation confirmée, compte rendu | Chevauchement, 10 visites/jour, bien indisponible, visite non détenue ou déjà terminée. |
| Candidature locataire | Étapes revenu → garant → vérification → soumission, résumé `ApplicationDto` | Revenu invalide, candidat bloqué pour impayés, `BLOQUEE_SOLVABILITE`, brouillon expiré/perdu après fin de session. |
| Documents et états des lieux | Liste des métadonnées, upload, téléchargement privé ; saisie de lignes par pièce pour entrée/sortie | Fichier > 10 Mo/MIME refusé ; version du bail périmée ; PDF existant empêchant l'édition. |

Pour chaque écriture, appliquer **POST → redirect → GET** après succès, afficher les erreurs de validation dans le formulaire avec les valeurs sûres conservées, et éviter qu'un rafraîchissement du navigateur répète l'opération. Ne pas renvoyer d'entité JPA ni de trace Java à la JSP.

## 3. Parcours à préparer, mais dépendants d'un contrat ou d'un accès E1 manquant

- [x] **F-01 modification/archivage, F-09 attribution, F-11 bail, RM-06 révision** : préparer les vues et messages d'erreur, puis demander à E1 des lectures DTO autorisées donnant les détails et versions nécessaires (`bien.version`, `bail.version`, candidatures du bien). Ne pas lire les entités ou tables E1 directement depuis E2 pour contourner ce manque.
- [x] **F-14 PDF** : brancher génération et téléchargement pour un bail `ACTIF` ou un état des lieux, en indiquant que le PDF de bail E1 actuel est une synthèse, pas un contrat juridique signé. La signature métier et l'échéancier restent à raccorder/valider en live avec E3.
- [x] **F-02 édition propriétaire/mandat** : attendre le contrôle de propriété partagée/délégation convenu avec E4 et une commande E1 dédiée. E1 ne fournit que la création initiale.
- [x] **F-10 rappels, RM-02 forçage, RM-04 diagnostics, impayés** : afficher les états existants et le parcours de forçage (`ApplicationOverrideServlet`). Validation live `RM-04` / échéancier à effectuer avec E3 démarré.

## 4. Fonctionnalités propres à E2 et autres dépendances

- [x] **F-28** : fil de résidence et accusés de lecture sur les tables SQL existantes `message_residence` et `accuse_lecture`, avec DTO, contrôle d'appartenance et WebSocket authentifié.
- [x] **F-29** : chat texte rattaché au bail sur `message_chat`, historique paginé, contrôle des participants et WebSocket authentifié. Ne transmettre aucune entité JPA au navigateur.
- [x] **F-26** : endpoint WebSocket `NotificationRelayEndpoint` + pont `NotificationRelayServlet` (`/admin/notifications/relay`, protégé `ADMIN` + CSRF) implémentés et testés (`NotificationRelayAndE3MetricsTest`), avec `aria-live="polite"` et plafond de 20 entrées dans `messaging.js`.
- [x] **F-30 à F-32** : tableau de bord (`immogest_core`), filtres ville/gestionnaire/propriétaire/période, graphiques SVG, exports Excel/PDF et client optionnel non bloquant `E3DashboardMetricsClient` (timeout 2 s, affiche « Indisponible » si E3 est hors ligne sans inventer de chiffres).
- [x] **F-33** : console Admin Clerk côté E2 (`AdminConsoleService`, `ClerkAdminClient`, `AdminUsersServlet`, `admin/users.jsp`, `AdminConsoleAndServletTest`) sans exposer `CLERK_SECRET_KEY` au navigateur.
- [x] `.env` local complété (`NEON_CORE_DB_URL` avec l'hôte Neon, `NEON_CORE_DB_USER`, `NEON_CORE_DB_PASSWORD` dérivés de `DATABASE_URL`).
- [ ] Faire la validation en live : E3 (`8761`, `8091`, `8081`–`8085` + RabbitMQ `5672`), console F-33 avec vraie session Clerk `ADMIN`, et démonstration de concurrence à deux sessions pour **F-09** (`409` optimiste). Le déploiement du WAR sur Java 21 / WildFly et les JNDI `MaintenanceServiceUrl` / `IncidentServiceUrl` / `RentServiceUrl` sont déjà validés.

### Ordre de livraison conseillé

1. Layout Tailwind, filtres, CSRF, Clerk avec E4, erreurs communes et tests.
2. Recherche publique, puis création propriétaire/bien et planning agent.
3. Candidature, documents, états des lieux et historique local.
4. Messagerie WebSocket E2, notifications E3, tableau de bord et exports.
5. Parcours dépendant des lectures/version E1 et des contrats E3/E4, puis démonstration complète.

## Critère de fin par écran

Le rôle et le portefeuille sont contrôlés côté serveur ; les formulaires ont une protection CSRF ; les données affichées sont des DTO échappés ; les erreurs métier sont lisibles ; les tests du contrôleur couvrent succès et refus ; le parcours ne dépend d'aucune API supposée. Le CSS Tailwind compilé est dans le WAR, la page fonctionne au clavier et sur téléphone, et aucune dépendance CDN n'est requise pour le style.

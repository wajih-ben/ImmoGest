# Guide E2 — API HTTP du cœur E1

Ce guide décrit les **routes HTTP effectivement déclarées** dans `core-business/src/main/java/com/immogest/core/rest/`. Il porte sur E1 uniquement : les routes E3 et les routes Servlet/JSP d'E2 ont leurs propres contrats. Les DTO Java font foi en cas de changement ; les détails métier sont dans les fichiers `API-*.md` de ce dossier.

## Accès et conventions

- Préfixe JAX-RS : `/api/v1`. Le WAR E2 est construit avec `finalName=immogest` ; sous ce contexte, l'URL attendue est `/immogest/api/v1/...`. Vérifier le contexte réel au déploiement.
- JSON en entrée et sortie, sauf les commandes qui répondent `204 No Content`. Les noms JSON ci-dessous sont les noms des composants des `record` Java. Les dates sont `YYYY-MM-DD`, les dates et heures locales `YYYY-MM-DDTHH:mm:ss`, les montants des nombres décimaux. Aucun fuseau n'est inclus dans les `LocalDateTime`.
- `public` signifie qu'aucune annotation de rôle n'est posée sur la ressource. Les autres routes exigent `GESTIONNAIRE` et, pour les données métier, le **portefeuille direct** du principal. E4 doit encore valider le pont Clerk JWT → principal et rôles Jakarta EE dans WildFly. Un token dans le navigateur ne suffit pas à établir ce principal côté EJB.
- E1 dérive le gestionnaire du principal serveur ; E2 n'envoie pas de `gestionnaireId`. Les lectures détaillées ne donnent accès ni aux entités JPA ni aux chemins privés de stockage.
- Les réponses sont celles du code ; la présence d'une route ou d'une annotation OpenAPI ne prouve pas que WildFly, la datasource ou les services E3 sont déployés. Le document OpenAPI est attendu à `/openapi` si le sous-système WildFly correspondant est activé.

## Index complet des routes HTTP E1

| Méthode et chemin après `/api/v1` | Accès | Entrée | Succès |
| :--- | :--- | :--- | :--- |
| `GET /biens` | public | Filtres et pagination en query | `200 BienSearchResultDto` |
| `POST /biens` | `GESTIONNAIRE` | `BienCreateRequest` JSON | `200 BienCreatedDto` |
| `GET /biens/{id}` | `GESTIONNAIRE` | ID numérique | `200 BienDetailsDto` |
| `PUT /biens/{id}` | `GESTIONNAIRE` | `BienUpdateRequest` JSON | `204` |
| `POST /biens/{id}/archivage` | `GESTIONNAIRE` | `VersionRequest` JSON | `204` |
| `GET /biens/{bienId}/historique` | `GESTIONNAIRE` | `limit`, `Authorization`, `X-Correlation-Id` | `200 PropertyHistoryEntryDto[]` |
| `GET /proprietaires` | `GESTIONNAIRE` | `page`, `pageSize` | `200 OwnerPageDto` |
| `POST /proprietaires` | `GESTIONNAIRE` | `OwnerPortfolioCreateRequest` JSON | `200 OwnerPortfolioCreatedDto` |
| `GET /proprietaires/{ownerId}/mandats` | `GESTIONNAIRE` | IDs numériques | `200 OwnerMandateDetailsDto[]` |
| `POST /proprietaires/{ownerId}/mandats` | `GESTIONNAIRE` | `MandateTermsRequest` JSON | `200 OwnerMandateDetailsDto` |
| `GET /proprietaires/{ownerId}/mandats/{mandateId}` | `GESTIONNAIRE` | IDs numériques | `200 OwnerMandateDetailsDto` |
| `PUT /proprietaires/{ownerId}/mandats/{mandateId}` | `GESTIONNAIRE` | `OwnerMandateCreateRequest` JSON | `200 OwnerMandateDetailsDto` |
| `GET /baux/{id}` | `GESTIONNAIRE` | ID numérique | `200 LeaseDetailsDto` |
| `GET /indicateurs` | `GESTIONNAIRE` | Aucune | `200 DashboardIndicatorsDto` |
| `GET /referentiels/types-bien` | public | Aucune | `200 PropertyTypeDto[]` |

Les corps JSON ne sont consommés que sur les commandes. Les `POST` de création renvoient actuellement `200`, pas `201` ; E2 ne doit pas dépendre d'un en-tête `Location`.

## Biens

`GET /biens` retourne uniquement les biens `DISPONIBLE`, triés par ID croissant. Les filtres `ville`, `quartier` et `type` sont insensibles à la casse et correspondent exactement à la valeur recherchée ; `type` désigne `type_bien.code`, **pas** le sous-type de classe `APPARTEMENT`/`MAISON`/`LOCAL`. `surfaceMin`, `surfaceMax`, `loyerMin`, `loyerMax` sont des bornes décimales inclusives et positives. `page` commence à `0` (défaut `0`) ; `pageSize` vaut `1` à `100` (défaut `20`). Une borne invalide ou un filtre mal formé produit `400`.

La réponse `BienSearchResultDto` contient `items`, `total`, `page`, `pageSize`. Chaque item contient `id`, `reference`, `typeCode`, `ville`, `quartier`, `surface`, `nbPieces`, `loyerBase`, `charges`. Cette liste publique ne contient ni propriétaire ni version de ligne. Exemple :

```json
{
  "items": [{"id": 42, "reference": "APT-42", "typeCode": "T2", "ville": "Meknès", "quartier": "Centre", "surface": 58.50, "nbPieces": 2, "loyerBase": 4000.00, "charges": 150.00}],
  "total": 1,
  "page": 0,
  "pageSize": 20
}
```

`POST /biens` reçoit `BienCreateRequest` : `reference`, `type`, `proprietaireId`, `mandatId`, `typeBienId`, `residenceId`, `rue`, `ville`, `quartier`, `codePostal`, `surface`, `nbPieces`, `loyerBase`, `charges`, `etage`, `ascenseur`, `balcon`, `surfaceJardin`, `garage`, `activiteAutorisee`, `vitrine`. `type` vaut `APPARTEMENT`, `MAISON` ou `LOCAL` ; seuls les champs du sous-type choisi sont utiles. `proprietaireId` est obligatoire ; `mandatId`, `typeBienId` et `residenceId` peuvent être nuls. Le mandat, s'il est fourni, doit appartenir au propriétaire. La création directe exige que le propriétaire possède déjà au moins un bien dans le portefeuille direct de ce gestionnaire ; le premier bien passe par `POST /proprietaires`. Réponse : `{"id": 42}`.

`GET /biens/{id}` retourne `BienDetailsDto` avec tous les champs de création, plus `id`, `statut` et `version`. Les champs de sous-type non applicable sont nuls. Pour modifier, E2 lit d'abord ce DTO et envoie à `PUT /biens/{id}` : `rue`, `ville`, `quartier`, `codePostal`, `surface`, `nbPieces`, `loyerBase`, `charges`, `expectedVersion`. Pour archiver, E2 envoie `POST /biens/{id}/archivage` avec `{"expectedVersion": 3}`. Les deux commandes exigent un bien `DISPONIBLE` du portefeuille direct. E2 recharge la lecture après un conflit `409` ; il ne fabrique pas la version.

## Propriétaires et mandats

**Changement de contrat pour E2 :** `POST /proprietaires` crée désormais le propriétaire, son premier mandat **et** son premier bien en une transaction. Le corps a deux objets :

```json
{
  "owner": {
    "nom": "Amrani", "prenom": "Salma", "email": "salma@example.test",
    "telephone": null, "iban": null, "adresse": "Meknès",
    "mandatReference": "MAND-42", "tauxHonoraires": 8.50,
    "dateDebut": "2026-01-01", "dateFin": "2027-01-01"
  },
  "firstProperty": {
    "reference": "APT-42", "type": "APPARTEMENT",
    "proprietaireId": null, "mandatId": null,
    "typeBienId": null, "residenceId": null,
    "rue": "1 rue Exemple", "ville": "Meknès", "quartier": null, "codePostal": null,
    "surface": 58.50, "nbPieces": 2, "loyerBase": 4000.00, "charges": 150.00,
    "etage": 2, "ascenseur": true, "balcon": false,
    "surfaceJardin": null, "garage": null, "activiteAutorisee": null, "vitrine": null
  }
}
```

`firstProperty.proprietaireId` et `firstProperty.mandatId` doivent être `null` ou omis : E1 y met les IDs créés dans la même transaction. La réponse est `{"ownerId": 10, "mandateId": 11, "bienId": 42}`. L'ancien parcours en deux appels « créer propriétaire puis créer premier bien » échoue désormais. `owner.email` et `mandatReference` doivent être uniques ; le taux va de `0` à `100` avec au plus deux décimales ; les dates vérifient `dateFin >= dateDebut`.

`GET /proprietaires?page=0&pageSize=20` donne `OwnerPageDto(items,total,page,pageSize)` avec `pageSize` de `1` à `100`. Les items ont `id`, `nom`, `prenom`, `email` ; aucun IBAN. Seuls les propriétaires dont **tous** les biens appartiennent au portefeuille direct du gestionnaire sont visibles. Un propriétaire sans bien ou partagé est refusé par les routes de mandat.

`GET /proprietaires/{ownerId}/mandats` donne la liste des `OwnerMandateDetailsDto`. `GET /proprietaires/{ownerId}/mandats/{mandateId}` en donne un. Ce DTO contient `ownerId`, `mandateId`, `nom`, `prenom`, `email`, `telephone`, `iban`, `adresse`, `mandatReference`, `tauxHonoraires`, `dateDebut`, `dateFin`, `statut`. L'IBAN est réservé à ces lectures protégées ; E2 ne le journalise pas et ne le place pas dans les listes publiques.

`POST /proprietaires/{ownerId}/mandats` ajoute un mandat avec `{"reference":"MAND-43","tauxHonoraires":8.50,"dateDebut":"2027-01-02","dateFin":"2028-01-02"}`. `PUT /proprietaires/{ownerId}/mandats/{mandateId}` remplace les coordonnées du propriétaire et les termes du mandat avec **tous** les champs de l'objet `owner` ci-dessus. Les deux renvoient `OwnerMandateDetailsDto`.

## Autres lectures HTTP

| Route | Forme de réponse et règle d'affichage |
| :--- | :--- |
| `GET /referentiels/types-bien` | Tableau `{id,code,libelle}` trié par `code` ; utilisable pour filtres et formulaires. |
| `GET /baux/{id}` | `{id,reference,bienId,candidatureId,locataireId,dateDebut,dateFin,loyerMensuel,chargesMensuelles,depotGarantie,indiceRevisionPercent,statut,version}` ; lecture du portefeuille direct. `version` alimente les commandes EJB de bail. |
| `GET /indicateurs` | `{availableProperties,reservedProperties,rentedProperties,visitsToday,applicationsToReview,activeLeases,generatedAt}` ; comptes du portefeuille direct. `generatedAt` est l'heure locale du serveur. |
| `GET /biens/{bienId}/historique?limit=20` | Tableau `{type,entityId,date,reference,status}` ; `limit` de `1` à `100`. Agrège baux et états des lieux E1 avec interventions, incidents et loyers E3 ; indisponibilité E3 possible (`503`). |

Pour l'historique, E2 transmet explicitement `Authorization: Bearer <JWT Clerk>` et peut transmettre `X-Correlation-Id`. La ressource valide la présence et la forme du Bearer, puis relaie le JWT aux services E3. Le rôle serveur et le portefeuille sont aussi contrôlés. Ne pas exposer le JWT dans une URL ou un journal.

## Erreurs HTTP et conduite E2

Les mappers E1 rendent un JSON `{"message":"..."}`. Le texte peut être générique ; E2 s'appuie surtout sur le code HTTP.

| Code | Cas mappé par E1 | Conduite E2 |
| :--- | :--- | :--- |
| `400` | Paramètre ou corps invalide ; filtres de recherche mal formés | Réafficher et corriger le formulaire. |
| `401` | Bearer absent ou mal formé pour l'historique | Demander une nouvelle authentification ; `WWW-Authenticate: Bearer`. |
| `403` | Rôle absent, principal non autorisé ou objet hors portefeuille | Afficher accès refusé sans divulguer l'objet. |
| `404` | Objet absent | Afficher ressource introuvable. |
| `409` | Version dépassée ou état métier incompatible | Relire le DTO autorisé, puis laisser l'utilisateur décider de sa prochaine action. |
| `503` | Service E3 indisponible dans un flux dépendant | Afficher indisponibilité temporaire. |

Un `500` reste possible en cas d'erreur non mappée ou de déploiement incomplet. Les protections CSRF des formulaires et l'échappement HTML des JSP restent à assurer côté E2.

## Fonctions E1 disponibles uniquement par EJB local

Le JAR `immogest-core` est une dépendance du WAR E2 ; les Servlets peuvent injecter ces EJB quand l'identité Jakarta EE est établie. **Aucune route HTTP E1 correspondante n'est déclarée actuellement** pour les commandes suivantes :

| Parcours E2 | EJB E1 à utiliser | Contrat détaillé |
| :--- | :--- | :--- |
| Visites agent | `VisitSchedulingService`: `schedule`, `dailySchedule`, `propertySchedule`, `reschedule`, `cancel`, `complete` | [API-F06-F08.md](API-F06-F08.md) |
| Candidature locataire et forçage gestionnaire | `ApplicationDraftService`: `start`, `setGuarantor`, `submit`, `close` ; `ApplicationOverrideService.force` | [API-F07-RM02.md](API-F07-RM02.md) |
| Documents et téléchargements privés | `DocumentBienService`: `upload`, `listForProperty` ; `PrivateDocumentService`: `propertyDocument`, `leasePdf`, `inspectionPdf` | [API-F04.md](API-F04.md), [API-DOWNLOAD.md](API-DOWNLOAD.md) |
| Attribution et brouillon de bail | `PropertyAssignmentService.assign` ; `LeaseDraftService.create` | [API-F09-RM07.md](API-F09-RM07.md), [API-F11.md](API-F11.md) |
| Signature, clôture et révision du bail | `LeaseSigningService.sign`, `LeaseTerminationService.terminate`, `LeaseRevisionService.revise` | [API-F11.md](API-F11.md), [API-RM06-RENT.md](API-RM06-RENT.md) |
| États des lieux et PDF de synthèse | `InspectionService`: `create`, `update`, `find`, `listForLease` ; `PdfGenerationService`: `generateLease`, `generateInspection` | [API-F13.md](API-F13.md), [API-F14.md](API-F14.md) |
| Indicateurs asynchrones | `DashboardIndicatorsService.forCurrentManager()` | [API-INDICATEURS.md](API-INDICATEURS.md) |

`LeaseSigningService.sign` échoue actuellement tant qu'une preuve vérifiée de signature du locataire n'est pas raccordée par E2/E4 ; E2 ne doit pas présenter le bail comme actif après un appel refusé. Les événements de levée du blocage impayés sont également refusés jusqu'à une vérification autoritaire de l'éligibilité E3. Les PDF de bail générés aujourd'hui sont des synthèses, pas des baux juridiques signés. Voir [E1-DELIVERY-GAPS.md](E1-DELIVERY-GAPS.md) pour les dépendances restantes.

Le document `web-interface/CONTRAT-E1-E2.md` décrit un état antérieur du code et contient des routes manquantes ainsi qu'un ancien flux de création du propriétaire. Pour les routes HTTP E1 et le flux atomique propriétaire/mandat/premier bien, utiliser le présent guide et les DTO sources.

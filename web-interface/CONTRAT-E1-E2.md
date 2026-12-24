# Contrat de raccordement E2 ↔ E1 — état du code présent

Ce document décrit les méthodes **effectivement présentes** dans `core-business/src/main/java` sur `feature/F-06-reschedule`. Il guide les Servlets/JSP E2 ; ce n'est pas la spécification d'API futures. Source détaillée : [`API-*.md`](../core-business/) et [référentiel d'architecture](../.agents/skills/immogest-architecture/SKILL.md). E2 dépend du JAR `immogest-core` dans son WAR ; les Servlets peuvent injecter les EJB locaux.

## Règles de passage entre couches

1. Les contrôleurs E2 construisent les `record` de `com.immogest.core.dto` et affichent uniquement des DTO. Les entités `com.immogest.core.entity` et les chemins privés ne vont jamais dans une JSP, une réponse REST ou un WebSocket.
2. Les EJB `GESTIONNAIRE`, `AGENT_VISITE` et `LOCATAIRE` appliquent `@RolesAllowed`. Les opérations gestionnaire exigent actuellement le **portefeuille direct** ; la délégation E4 n'est pas codée. Ne pas faire confiance à un ID utilisateur/gestionnaire envoyé par le formulaire.
3. E1 résout le principal via `utilisateur.keycloak_id` puis `utilisateur.login` ; malgré son nom SQL historique, l'architecture actuelle prévoit que `keycloak_id` stocke le `sub` Clerk. **Point d'intégration E4 à valider** : un JWT Clerk dans la JSP ne garantit pas à lui seul `SessionContext.getCallerPrincipal()` ni `@RolesAllowed` dans WildFly. E4 doit fournir et tester ce pont avant les parcours protégés. Le [guide E2](../shared-documentation/repartition-equipe/E2-couche-web-temps-reel.md) parle encore de Keycloak ; suivre le référentiel d'architecture Clerk pour la nouvelle intégration.
4. Les dates E1 sont `LocalDate` (bail, état des lieux, révision) ou `LocalDateTime` (visite, limite de signature). Les montants sont `BigDecimal`. La pagination F-05 commence à `page=0`.
5. Les versions optimistes viennent d'une **lecture E1 autorisée** ; ne pas les fabriquer, les calculer côté navigateur ou les lire directement dans SQL. Les exceptions `IllegalArgumentException`, `IllegalStateException`, `SecurityException`, `EntityNotFoundException` et `OptimisticLockException` doivent produire des messages/HTTP adaptés sans exposer la pile ni des données privées.
6. Tailwind CSS sert au **rendu E2** uniquement. Il ne change ni les DTO ni les règles métier E1. La feuille compilée, le build CLI et les sources JSP à scanner sont spécifiés dans [TACHES-E2.md](TACHES-E2.md#tailwind-css--livrable-attendu). Les vues utilisent les mêmes composants visuels pour erreurs, états métier et confirmations.

## Convention Servlet → EJB → JSP proposée pour E2

Ces chemins sont des **routes web E2 à créer**, pas des endpoints E1 déjà livrés. Préfixer les URL par le contexte WAR à l'affichage. Placer les JSP sous `WEB-INF/jsp/` pour empêcher leur accès direct ; le Servlet choisit la vue après contrôle d'accès.

| Route web E2 proposée | Méthode | Rôle | Action serveur et vue |
| :--- | :---: | :--- | :--- |
| `/biens` | GET | public | Lire `BienSearchService.searchAvailable`, puis afficher liste, filtres et pagination. Cette route web est distincte de `GET /api/v1/biens`. |
| `/gestion/proprietaires/nouveau` | GET/POST | `GESTIONNAIRE` | Formulaire ; au POST créer propriétaire et premier mandat, puis rediriger vers la création du bien avec les IDs retournés. |
| `/gestion/biens/nouveau` | GET/POST | `GESTIONNAIRE` | Formulaire ; au POST appeler `BienManagementService.create`, puis rediriger vers une confirmation. Ne pas promettre de fiche détaillée E1 avant sa livraison. |
| `/agent/visites` | GET | `AGENT_VISITE` | Lire `dailySchedule(date)` et afficher le planning. |
| `/agent/visites` | POST | `AGENT_VISITE` | Construire `VisitCreateRequest`, appeler `schedule`, puis rediriger. |
| `/agent/visites/{id}/creneau`, `/annulation`, `/compte-rendu` | POST | `AGENT_VISITE` | Appeler `reschedule`, `cancel` ou `complete` après CSRF ; rediriger vers le planning. Les segments exacts sont à fixer côté E2. |
| `/locataire/candidature` | GET/POST | `LOCATAIRE` | Garder l'instance `ApplicationDraftService` liée à la session, piloter `start`/`setGuarantor`/`submit`, puis afficher l'état du DTO. |
| `/gestion/biens/{id}/documents` | GET/POST | `GESTIONNAIRE` | Lire les métadonnées ; traiter le multipart avec `DocumentBienService.upload`. Télécharger par une route E2 dédiée appelant `PrivateDocumentService`. |
| `/gestion/baux/{id}/etats-des-lieux` | GET/POST | `GESTIONNAIRE` | Lire la liste, créer un état des lieux et afficher ses lignes ; faire l'édition sur une route dédiée avec la version du bail. |

Chaque `POST` exige une session autorisée, un jeton CSRF et une validation serveur. Après réussite : redirect vers un `GET`. Les vues JSP rendent les valeurs dynamiques avec `c:out`/échappement, et emploient les classes Tailwind littérales pour les états `erreur`, `succès`, `vide` et `chargement`. La couleur d'un badge ne remplace jamais son texte de statut.

### Conversion des formulaires sans changer le contrat E1

- **Montants** : parser en `BigDecimal` avec une règle de décimales explicite ; ne pas utiliser `double`. Afficher un message sur le champ en cas de valeur non décimale ou hors limites E1.
- **Dates** : convertir les champs date en `LocalDate` et les créneaux en `LocalDateTime` avant l'appel EJB ; une visite doit commencer et finir le même jour, avec fin strictement après début.
- **Bien** : `BienCreateRequest` reçoit `reference`, `type`, `proprietaireId`, `mandatId`, `typeBienId`, `residenceId`, `rue`, `ville`, `quartier`, `codePostal`, `surface`, `nbPieces`, `loyerBase`, `charges`, puis les champs du sous-type (`etage`, `ascenseur`, `balcon`, `surfaceJardin`, `garage`, `activiteAutorisee`, `vitrine`). N'envoyer que les champs utiles au type sélectionné ; `gestionnaireId` n'existe pas dans ce DTO.
- **Propriétaire** : `OwnerMandateCreateRequest` reçoit `nom`, `prenom`, `email`, `telephone`, `iban`, `adresse`, `mandatReference`, `tauxHonoraires`, `dateDebut`, `dateFin`. `tauxHonoraires` est un pourcentage de 0 à 100 avec deux décimales au plus.
- **État des lieux** : `InspectionCreateRequest` reçoit `bailId`, `expectedBailVersion`, `typeEdl`, `dateEdl`, `observations`, `lignes`. Chaque `InspectionLineRequest` reçoit `piece`, `element`, `etat`, `commentaire`. Pour `update`, transmettre `inspectionId`, `expectedBailVersion`, `dateEdl`, `observations`, `lignes`.
- **Téléchargement** : envoyer directement les octets de `DownloadDto.content` avec le MIME et le nom fournis par le DTO ; ne jamais construire une URL vers le chemin de stockage.

### Messages d'erreur attendus côté UI

| Cause E1 ou formulaire | Comportement E2 |
| :--- | :--- |
| Champ manquant, nombre/date mal formé, fichier trop grand | Réafficher le formulaire, erreur liée au champ, sans appel EJB si la conversion échoue. |
| `SecurityException` ou rôle absent | Réponse 403 et page d'accès refusé ; aucune donnée du portefeuille dans la réponse. |
| `EntityNotFoundException` | Réponse 404 générique ; ne pas révéler si l'objet appartient à un autre portefeuille. |
| `OptimisticLockException` | Réponse 409 ou message de conflit ; demander un rechargement depuis une lecture E1 autorisée avant nouvel essai. |
| `IllegalStateException` métier | Message lisible adapté au statut (bien indisponible, visite occupée, plafond journalier, candidature bloquée), sans trace Java. |
| Erreur inattendue | Page 500 générique et journal serveur avec corrélation, sans secret ni contenu de document. |

## Surface E1 utilisable par E2

| Bloc / rôle | Méthode ou endpoint existant | Entrée et retour exacts | Attention E2 |
| :--- | :--- | :--- | :--- |
| F-05 / public | `GET /api/v1/biens` ; `BienSearchService.searchAvailable(BienSearchRequest)` | `BienSearchRequest(ville, quartier, typeCode, surfaceMin, surfaceMax, loyerMin, loyerMax, page, pageSize)` → `BienSearchResultDto(items, total, page, pageSize)` | Seul endpoint JAX-RS métier présent ; filtre SQL `DISPONIBLE`. Paramètre HTTP `type`, pas `typeCode`. Défauts HTTP `page=0`, `pageSize=20`, maximum 100. |
| F-02 / `GESTIONNAIRE` | `OwnerMandateService.createOwnerWithMandate(OwnerMandateCreateRequest)` | Coordonnées propriétaire + `mandatReference`, `tauxHonoraires`, `dateDebut`, `dateFin` → `OwnerMandateCreatedDto(proprietaireId, mandatId)` | Création atomique uniquement ; pas d'édition ou de recherche de propriétaire. |
| F-01 / `GESTIONNAIRE` | `BienManagementService.create(BienCreateRequest)` | Adresse, surface, loyer, charges, IDs propriétaire/mandat/type/résidence et champs du sous-type → `Long` ID bien | `type` vaut `APPARTEMENT`, `MAISON` ou `LOCAL` ; gestionnaire pris du principal. |
| F-01 / `GESTIONNAIRE` | `update(long id, BienUpdateRequest)` ; `archive(long id, int expectedVersion)` | `BienUpdateRequest(..., expectedVersion)` → `void` ; archivage → `void` | Bien `DISPONIBLE` du portefeuille direct. E1 n'expose pas encore de lecture détaillée avec `bien.version` pour alimenter ces formulaires. |
| F-06/F-08 / `AGENT_VISITE` | `VisitSchedulingService.schedule(VisitCreateRequest)` ; `reschedule(long, LocalDateTime, LocalDateTime)` ; `cancel(long)` ; `complete(long, String)` | `VisitCreateRequest(bienId, candidatId, dateDebut, dateFin)` → `VisitDto` ; déplacement → `VisitDto` | Agent dérivé du principal. Créneau sur une journée, pas de chevauchement agent/bien, 10 visites/jour maximum. Le déplacement remet `rappel_envoye=false`. |
| F-06 / `AGENT_VISITE` | `dailySchedule(LocalDate)` ; `propertySchedule(long bienId, LocalDate)` | `List<VisitDto>` ; `List<VisitSlotDto>` | Le second DTO ne contient pas les données du candidat. |
| F-07/F-12 / `LOCATAIRE` | `ApplicationDraftService.start(long, BigDecimal)` ; `setGuarantor(boolean, String, BigDecimal)` ; `submit()` ; `close()` | Chaque étape, sauf `close`, → `ApplicationDto(id, bienId, candidatId, revenusFoyer, aGarant, statut)` | EJB `@Stateful` : conserver la même référence pendant le parcours ; `close()` ne supprime pas la ligne. Candidat lié à un utilisateur actif requis. |
| F-04 / `GESTIONNAIRE` | `DocumentBienService.upload(long, InputStream, String, String, String, LocalDate)` ; `listForProperty(long)` | → `DocumentBienDto` ; → `List<DocumentBienDto>` | Paramètres après le flux : nom original, MIME déclaré, catégorie, expiration. Catégories `PHOTO`, `BAIL_SIGNE`, `DIAGNOSTIC` ; diagnostic avec date d'expiration. Pas de pièces de candidature. |
| F-04/F-14 / `GESTIONNAIRE` | `PrivateDocumentService.propertyDocument(long)` ; `leasePdf(long)` ; `inspectionPdf(long)` | `DownloadDto(fileName, mimeType, content)` | Servir `Content-Type`, `Content-Disposition: attachment` encodé, `X-Content-Type-Options: nosniff`. Aucun `chemin_stockage`/`chemin_pdf` exposé. |
| F-03 / `GESTIONNAIRE` | `PropertyHistoryService.coreHistory(long bienId)` | `List<PropertyHistoryEntryDto(type, entityId, date, reference, status)>` | Seulement débuts de baux et états des lieux, triés par date décroissante ; pas encore les données E3. |
| F-09/RM-07 / `GESTIONNAIRE` | `PropertyAssignmentService.assign(long bienId, long candidatureId, int expectedVersion)` | → `AssignmentDto(bienId, candidatureId, candidatId, dateLimiteSignature, waitingCount)` | Réservation initiale 72 h ; E1 ne fournit pas encore la liste autorisée de candidatures et la version du bien pour ce formulaire. Contrôle RM-04 E3 absent. |
| F-11 / `GESTIONNAIRE` | `LeaseDraftService.create(LeaseDraftRequest)` | `LeaseDraftRequest(bienId, candidatureId, expectedBienVersion, reference, dateDebut, dateFin, depotGarantie, indiceRevisionPercent)` → `LeaseDto` | Crée `EN_ATTENTE_SIGNATURE`, pas un bail signé. Le loyer/les charges viennent du bien. `indiceRevisionPercent` est le plafond en pourcentage, pas un indice fourni à chaque révision. |
| RM-06 / `GESTIONNAIRE` | `LeaseRevisionService.revise(long leaseId, int expectedVersion, LocalDate revisionDate, BigDecimal newRent)` | → `RentRevisionDto(leaseId, previousRent, newRent, indexPercent, revisionDate, version)` | Bail `ACTIF`, révision au plus une fois par année glissante ; lecture autorisée de `bail.version` manquante pour le formulaire. Synchronisation E3 absente. |
| F-13 / `GESTIONNAIRE` | `InspectionService.create(InspectionCreateRequest)` ; `update(InspectionUpdateRequest)` ; `find(long)` ; `listForLease(long)` | `InspectionDto(id, bailId, bailVersion, typeEdl, dateEdl, observations, lignes)` | Types `ENTREE`/`SORTIE`, lignes avec `etat` parmi `NEUF`, `BON`, `USAGE`, `DEGRADE`. La modification transmet `expectedBailVersion` issu de `InspectionDto.bailVersion`. |
| F-14 / `GESTIONNAIRE` | `PdfGenerationService.generateLease(long)` ; `generateInspection(long)` | → `GeneratedPdfDto(entityId, fileName, sizeBytes)` | Une seule génération ; bail `ACTIF` requis. Le PDF bail actuel est une synthèse, sans modèle juridique ni signature. |

## Écarts à régler avant de construire certains parcours

| Écart observé | Action E2 / interlocuteur |
| :--- | :--- |
| Seul `GET /api/v1/biens` est exposé en JAX-RS métier ; les autres lignes du tableau sont des EJB locaux. | Utiliser des Servlets injectant le JAR E1, ou convenir avec E1 d'endpoints DTO précis. Ne pas coder des appels HTTP vers `/api/v1/visites`, `/api/v1/baux`, etc. tant qu'ils n'existent pas. |
| Pas de DTO de détail bien avec `version`, liste de candidatures du bien, lecture de bail avec `version`, référentiels complets. | Demander à E1 ces lectures filtrées par portefeuille avant de finaliser les formulaires update/archive/assign/bail/révision. La recherche publique ne contient pas ces données. |
| Pas de signature/résiliation métier de bail, de forçage RM-02, de rappel F-10 ni de contrôle RM-04 E3 branché dans ce checkout. | Ne pas afficher ces opérations comme disponibles. Le [contrat officiel E1–E3](../shared-documentation/contrats/CONTRAT-E1-E3.md) décrit l'intégration cible ; sa présence ne signifie pas que le code E1 l'exécute. |
| `F-28/F-29` et dashboard `F-30` à `F-32` n'ont pas de services E1 livrés ici. | E2 implémente sa messagerie dans son périmètre SQL et convient des projections de reporting avec E1/E3. Aucune table nouvelle. |
| Les PDF bail et le téléchargement propriétaire/locataire ont des limites de rôle et de contenu. | Réserver les téléchargements E1 actuels au `GESTIONNAIRE` du portefeuille direct ; attendre E4/E1 pour les autres rôles. Ne pas présenter la synthèse PDF comme bail légal signé. |

## Vérification conjointe E1–E2

- Compiler `mvn -pl web-interface -am package` avec Java 21 avant livraison ; le `-Dmaven.compiler.release=17` utilisé localement par E1 ne remplace pas ce contrôle.
- Tester le principal et les rôles Clerk → Jakarta EE avec E4, puis chaque EJB protégé en succès, refus de rôle et refus de portefeuille.
- Tester la concurrence F-09 avec deux sessions seulement après disponibilité de la lecture des versions et du contrôle RM-04.
- Tester les écritures sur une base isolée. Aucun essai d'écriture sur Neon de production.

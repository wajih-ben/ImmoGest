# E1-12 — API versionnée et documentation OpenAPI

Le guide de raccordement E2 complet est [`E2-API-GUIDE.md`](E2-API-GUIDE.md) : toutes les routes HTTP réellement déclarées, paramètres, DTO, rôles, erreurs, exemples et fonctions EJB sans route HTTP.

L'application JAX-RS utilise `/api/v1`. Les ressources publiées actuellement sont :

- `GET`/`POST /biens`, `GET`/`PUT /biens/{id}`, `POST /biens/{id}/archivage`, `GET /referentiels/types-bien`, `GET /baux/{id}`, `GET /biens/{bienId}/historique` et `GET /indicateurs` ;
- `GET`/`POST /proprietaires`, `GET`/`POST /proprietaires/{ownerId}/mandats` et `GET`/`PUT /proprietaires/{ownerId}/mandats/{mandateId}`.

Elles retournent uniquement des DTO. `POST /proprietaires` reçoit `owner` et `firstProperty` et crée le propriétaire, son premier mandat et son premier bien dans une transaction ; voir `API-F02.md`. La lecture d'un bail exige le rôle `GESTIONNAIRE` et le portefeuille direct ; elle fournit `bail.version` pour les commandes concurrentes. L'historique exige le même rôle et relaie le JWT Clerk aux services E3. Les indicateurs comptent le portefeuille direct du gestionnaire. Les données du propriétaire et du mandat ne sont accessibles que si tous ses biens sont dans le portefeuille direct. `ApiApplication` et les ressources portent les métadonnées MicroProfile OpenAPI 3.1 pour générer le document `/openapi`.

Sur WildFly 31, le sous-système `microprofile-openapi-smallrye` est présent dans `standalone-microprofile.xml`. Si l'environnement utilise un autre profil WildFly, E4 doit activer ce sous-système avant de demander `/openapi`. La génération et la publication du document restent à confirmer au déploiement.

Les `ExceptionMapper` JAX-RS renvoient `{ "message": "..." }` pour les paramètres invalides (`400`), les jetons Bearer absents ou mal formés (`401` avec `WWW-Authenticate`), les refus d'accès (`403`), les ressources absentes (`404`), les versions périmées ou conflits métier (`409`) et les services E3 indisponibles (`503`).

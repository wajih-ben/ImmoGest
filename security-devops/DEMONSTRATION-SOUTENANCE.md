# ImmoGest E4 — Runbook de démonstration soutenance

Séquence ordonnée pour démontrer la partie E4 sécurité / DevOps, avec le
résultat attendu à chaque étape et les replis en cas d'imprévu. Le contexte
et les limites sont dans [`README.md`](README.md) du même dossier.

## Avant de commencer

- Docker Desktop démarré, réseau disponible pour Clerk, Neon, Atlas, Resend.
- Environnement local complet présent, sans jamais l'afficher à l'écran :
  ne pas ouvrir `.env` ni `.env.local` pendant la démonstration.
- Mots de passe des comptes de test connus du présentateur, hors dépôt.
- Captures de secours prêtes dans [`../screen/E4/`](../screen/E4/) si un
  service externe est indisponible.

## Étape 1 — Démarrage complet

```powershell
docker compose up -d
docker compose ps
```

Attendu : 11 conteneurs `Up (healthy)` — web, gateway, discovery,
maintenance, incident, rent, notification, garantie-soap, rabbitmq,
prometheus, grafana. Compter environ 90 secondes depuis un arrêt propre.

Repli : si un conteneur redémarre en boucle, montrer `docker compose ps` et
la capture `04-docker-compose-ps.png`, expliquer les healthchecks et les
dépendances, puis diagnostiquer après la démonstration plutôt que devant le
jury.

## Étape 2 — Sécurité anonyme

```powershell
curl.exe -s -o NUL -w "%{http_code}" http://localhost:8080/immogest/connexion
curl.exe -s -o NUL -w "%{http_code}" http://localhost:8080/immogest/api/v1/biens
curl.exe -s http://localhost:8091/actuator/health
```

Attendu : page de connexion `200`, API publique des biens `200` avec les
données de démonstration, health gateway `{"status":"UP"}`. Montrer ensuite
une API protégée sans jeton puis avec un jeton invalide : `401` dans les
deux cas. Ouvrir `/admin` en anonyme : redirection vers la connexion.

Phrase jury : « Aucun rôle par défaut n'est inventé : sans jeton valide,
l'API protégée répond 401. »

## Étape 3 — Connexion ADMIN et F-33 / F-34

1. Ouvrir `http://localhost:8080/immogest/connexion`.
2. Se connecter avec `admin+clerk_test@example.com` et son mot de passe.
3. Si Device Trust demande un code, saisir le code de test Clerk
   Development `424242`, en précisant que c'est un code de test, pas un
   mécanisme de production.
4. Console admin, onglet Utilisateurs : rôles, agences, activation.
5. Onglet Journal d'audit : filtres, pagination, traces RM-08, bouton
   Exporter CSV.

Attendu : identité ADMIN visible, journal avec traces de lecture et de
modification. Ne pas créer ni supprimer de compte réel pendant la
démonstration ; la provision Clerk complète n'est pas câblée dans
l'interface, limite assumée du README.

Repli login : vérifier que publishable key, issuer, JWKS et secret key
appartiennent à la même application Clerk. Si le login échoue malgré tout,
montrer les captures `01a`, `01b`, `02a`, `02b` et expliquer le claim rôle.

## Étape 4 — Mauvais rôle, 403

Se déconnecter, se reconnecter avec `locataire+clerk_test@example.com`,
puis aller directement sur
`http://localhost:8080/immogest/admin/utilisateurs`.

Attendu : page `403` accès refusé. C'est la preuve RBAC serveur, capture de
secours `03-acces-refuse-403.png`.

## Étape 5 — Rate limiting gateway

Boucler sur le health de la gateway jusqu'au refus, par exemple :

```powershell
1..105 | ForEach-Object { (Invoke-WebRequest http://localhost:8091/actuator/health -SkipHttpErrorCheck).StatusCode }
```

Attendu : 100 réponses `200`, puis `429` avec `Retry-After`. Attendre la fin
de la fenêtre d'une minute avant de montrer un appel gateway normal, sinon
il répondra encore `429`.

## Étape 6 — S-04, jeton technique service-à-service

Préparer avant la démonstration, hors écran, la variable PowerShell
`$ServiceToken` avec la valeur locale de `IMMOGEST_SERVICE_TOKEN`. Ne jamais
afficher ni taper cette valeur devant le jury ; les commandes ci-dessous ne
montrent que le nom de la variable.

```powershell
$Eligibility = "http://localhost:8081/api/v1/maintenance/diagnostics/biens/1/eligibility"
curl.exe -s -o NUL -w "%{http_code}" $Eligibility
curl.exe -s -o NUL -w "%{http_code}" -H "X-Immogest-Service-Token: mauvais-jeton" $Eligibility
curl.exe -s -o NUL -w "%{http_code}" -H "X-Immogest-Service-Token: $ServiceToken" $Eligibility
curl.exe -s -o NUL -w "%{http_code}" -H "X-Immogest-Service-Token: $ServiceToken" http://localhost:8081/api/v1/maintenance/interventions
```

Attendu : `401` sans jeton, `401` avec un mauvais jeton, `200` avec le bon
jeton sur l'endpoint interne d'éligibilité, puis `401` avec le même bon jeton
sur un autre endpoint. Le rôle technique `ROLE_SERVICE` est donc limité aux
deux endpoints internes prévus, éligibilité diagnostics et création
d'échéancier de loyer.

Limite à dire spontanément : c'est un équivalent interne par secret
d'environnement, pas le flux OAuth2 `client_credentials` formel avec jeton
signé de courte durée.

## Étape 7 — En-têtes, cookie et profil HTTPS S-13

Montrer d'abord les en-têtes de la page HTTP dans les outils navigateur ou
par curl : CSP, `nosniff`, `X-Frame-Options: DENY`, referrer, permissions,
COOP, et cookie de session `HttpOnly; SameSite=Lax`. En HTTP local, ni HSTS
ni cookie `Secure`, pour ne pas casser la démonstration par défaut.

Activer ensuite le profil HTTPS local :

```powershell
docker compose -f docker-compose.yml -f docker-compose.https.yml up -d
curl.exe -k -s -D - -o NUL https://localhost:8443/immogest/connexion
```

Attendu : page `200` sur `https://localhost:8443/immogest/connexion`,
certificat auto-signé local à accepter dans le navigateur, en-tête
`Strict-Transport-Security` présent et cookie émis avec `Secure`, en plus de
`HttpOnly` et `SameSite=Lax`.

Retour au profil HTTP par défaut avant de continuer :

```powershell
docker compose up -d --force-recreate web
docker compose ps web
```

Attendu : web de nouveau `Up (healthy)` et page HTTP
`http://localhost:8080/immogest/connexion` en `200`, sans HSTS ni `Secure`.
Limite à dire : HTTPS démontré au point d'entrée web avec certificat
auto-signé local ; les appels internes Compose restent en HTTP sur le réseau
privé et la gateway n'a pas de listener HTTPS propre.

## Étape 8 — S-15, upload sécurisé

Préparer deux fichiers de démonstration non sensibles : un fichier texte
inoffensif renommé en `.pdf`, et un vrai petit PDF ou PNG valide. Connecté
avec un rôle autorisé à gérer les documents d'un bien, ouvrir l'écran
d'upload des documents du bien (`POST /gestion/documents`).

1. Envoyer le fichier texte renommé `.pdf` : attendu, refus côté serveur,
   car le type réel lu dans le contenu ne correspond ni au MIME déclaré ni
   à l'extension.
2. Envoyer le PDF ou PNG valide : attendu, acceptation si la taille reste
   sous 10 Mo.
3. Vérifier le stockage hors racine web et le renommage aléatoire :

```powershell
docker compose exec web ls -lt /app/uploads
```

Attendu : le fichier accepté apparaît sous un nom `UUID` avec l'extension du
type réel, jamais sous le nom d'origine ; le fichier dangereux refusé n'y
apparaît pas. Limite à dire : détection par magic bytes d'en-tête, sans
antivirus ni validation structurelle complète.

## Étape 9 — Observabilité

1. Générer quelques appels applicatifs avant d'ouvrir Grafana, pour remplir
   latence et erreurs.
2. Ouvrir `http://localhost:3000`, dashboard « ImmoGest - Observabilite ».
3. Montrer 7 cibles UP, taux de requêtes, heap JVM, files RabbitMQ.
4. Montrer un journal JSON corrélé : un appel avec `X-Correlation-Id`
   retrouvé dans les logs gateway et web, sans aucun secret journalisé.

Repli : si latence et erreurs affichent « No data », expliquer que le trafic
n'était que des healthchecks et montrer la capture
`06-monitoring-grafana.png`.

## Étape 8 — CI, scans, release

1. GitHub Actions, workflow CI : dernier run vert, job Java 21, artefact
   JaCoCo. Capture de secours `05-github-actions-ci.png`.
2. Workflow Security scans : montrer les trois jobs et leurs rapports en
   artefacts, en assumant l'état rouge : dette de dépendances Spring Boot
   3.3.5, chiffres et plan dans le README E4. Ne jamais prétendre un scan
   vert.
3. Tag `v0.3.0` et les 8 images GHCR publiées par le workflow Release.

## Étape 11 — Arrêt propre

```powershell
docker compose down
```

Sans `-v` : les volumes et les données sont conservés.

## Questions probables et réponses courtes

- **Pourquoi Clerk et pas Keycloak ?** Choix cloud de l'équipe, feu vert de
  l'enseignant avant le démarrage, même modèle OIDC/JWT/rôles.
- **Que se passe-t-il sans jeton, avec un jeton expiré ou un mauvais rôle ?**
  `401` sans jeton valide, `403` mauvais rôle, aucun rôle par défaut.
- **Le journal d'audit peut-il être modifié ?** Non : trigger PostgreSQL
  insert-only, UPDATE et DELETE prouvés rejetés.
- **Pourquoi les scans sont-ils rouges ?** Dépendances anciennes, seuils non
  masqués, rapports publiés, plan de montée de version coordonnée.
- **La plateforme démarre-t-elle sur une machine vierge ?** Compose et
  healthchecks prouvés sur la machine de développement ; dépendances cloud
  et environnement complet requis, machine vierge non prouvée.
- **Où sont les secrets ?** Hors Git, dans l'environnement local ; rotation
  et révocation des clés de démonstration après la soutenance.
- **Les appels entre services sont-ils authentifiés ?** Oui, par jeton
  technique d'environnement et rôle `ROLE_SERVICE` limité à deux endpoints
  internes ; équivalent interne assumé, pas `client_credentials` formel.
- **Le HTTPS est-il démontré ?** Oui, en profil local auto-signé sur le
  port 8443, avec HSTS et cookie `Secure` ; la démo par défaut reste en HTTP
  local et l'interne Compose en HTTP privé.
- **Un fichier dangereux renommé peut-il passer l'upload ?** Non : type réel
  lu dans le contenu, taille maximale 10 Mo, renommage UUID et stockage hors
  racine web ; limite, magic bytes sans antivirus.

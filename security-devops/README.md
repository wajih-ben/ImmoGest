# ImmoGest — Partie E4 : sécurité et DevOps

Ce document décrit uniquement la partie **E4 — sécurité / DevOps** d'ImmoGest.
Il ne remplace ni le README principal du projet, ni la documentation partagée
des autres parties. Son objectif est de permettre à un lecteur, à un
coéquipier ou au jury de comprendre ce qui a été réalisé, comment le
reproduire, quelles preuves existent et quelles limites restent assumées.

Le déroulé pas à pas de la démonstration est dans
[`DEMONSTRATION-SOUTENANCE.md`](DEMONSTRATION-SOUTENANCE.md).

## Sommaire

1. [Rôle et périmètre E4](#1-rôle-et-périmètre-e4)
2. [Choix cloud validés](#2-choix-cloud-validés)
3. [Authentification et autorisation](#3-authentification-et-autorisation)
4. [Fonctionnalités F-33, F-34, F-35 et règle RM-08](#4-fonctionnalités-f-33-f-34-f-35-et-règle-rm-08)
5. [Protections applicatives](#5-protections-applicatives)
6. [DevOps : Docker, CI, scans, release](#6-devops--docker-ci-scans-release)
7. [Données de démonstration D-11](#7-données-de-démonstration-d-11)
8. [Observabilité et journaux](#8-observabilité-et-journaux)
9. [Démarrage et vérification](#9-démarrage-et-vérification)
10. [Traçabilité S-01 à S-18](#10-traçabilité-s-01-à-s-18)
11. [Traçabilité D-01 à D-14](#11-traçabilité-d-01-à-d-14)
12. [Captures d'évaluation](#12-captures-dévaluation)
13. [Secrets et hygiène de sécurité](#13-secrets-et-hygiène-de-sécurité)
14. [Limites restantes et plan d'amélioration](#14-limites-restantes-et-plan-damélioration)

---

## 1. Rôle et périmètre E4

La partie E4 couvre la sécurité transverse et l'industrialisation du projet :

| Périmètre | Contenu |
|---|---|
| `F-33` | Administration des utilisateurs, rôles, agences et types de biens |
| `F-34` | Consultation et export du journal d'audit |
| `F-35` | Délégation temporaire de portefeuille entre gestionnaires |
| `RM-08` | Audit des lectures et modifications des candidatures et des baux, journal insert-only |
| `S-01` à `S-18` | Authentification, autorisation, protections web, secrets, audit, scan de dépendances |
| `D-01` à `D-14` | Git/GitHub, CI/CD, Docker, données de démonstration, observabilité |

Les sept rôles métier utilisés dans toute la plateforme sont :

`ADMIN`, `GESTIONNAIRE`, `AGENT_VISITE`, `TECHNICIEN`, `PROPRIETAIRE`,
`COMPTABLE`, `LOCATAIRE`.

### Organisation des fichiers E4

```text
security-devops/
├── README.md                         # ce document
├── DEMONSTRATION-SOUTENANCE.md       # runbook de démonstration
├── db/
│   ├── 01-immogest-core.sql
│   ├── 02-immogest-maintenance.sql
│   ├── 03-immogest-incident.sql
│   ├── 04-immogest-rent.sql
│   ├── 05-mongodb-notifications-init.mjs
│   ├── migration-2026-12-27-rename-keycloak-id-to-clerk-id.sql
│   ├── seed-admin-user.sql
│   └── seed-d11-demo.sql
├── observability/
│   ├── prometheus/prometheus.yml
│   └── grafana/                      # provisioning + dashboard versionné
└── wildfly/
    ├── configure-jakarta-security.cli
    └── configure-neon-datasource.cli
```

Les éléments E4 ne vivent pas uniquement dans ce dossier : les workflows
sont dans [`.github/workflows/`](../.github/workflows/), les fichiers Compose
à la racine ([`docker-compose.yml`](../docker-compose.yml),
[`docker-compose.prod.yml`](../docker-compose.prod.yml),
[`docker-compose.https.yml`](../docker-compose.https.yml) pour le profil
HTTPS local S-13), les Dockerfile dans
chaque module, et le code de sécurité dans `core-business`, `web-interface`
et `microservices-integration`.

---

## 2. Choix cloud validés

Le guide initial proposait des solutions plutôt locales, dont Keycloak.
L'équipe a choisi une orientation cloud et **l'enseignant a donné son feu
vert pour le cloud avant le démarrage du développement**. Ce document
présente donc ces choix comme des choix validés, pas comme des écarts
improvisés.

| Besoin | Proposition locale du guide | Choix de l'équipe | Équivalence |
|---|---|---|---|
| Identité, OIDC/JWT, rôles | Keycloak | Clerk | Même modèle : fournisseur d'identité, jetons JWT signés RS256, JWKS public, rôles portés par le jeton |
| Base relationnelle | PostgreSQL local | Neon PostgreSQL | Même moteur PostgreSQL, mêmes schémas SQL versionnés dans [`db/`](db/) |
| Base documentaire notifications | MongoDB local | MongoDB Atlas | Même moteur MongoDB |
| Envoi d'e-mails | Serveur local / MailHog | Resend | API d'envoi transactionnel, clé par variable d'environnement |

### Conséquences assumées

- L'application elle-même reste entièrement conteneurisée et configurée par
  variables d'environnement : revenir à des services locaux serait un
  changement de configuration, pas une réécriture.
- En contrepartie, le démarrage complet dépend de services externes : sans
  réseau, sans comptes cloud ou sans les clés correspondantes, la plateforme
  ne peut pas fonctionner de bout en bout. Il n'existe pas de profil de
  repli 100 % local, choix explicitement retenu par l'équipe.
- Les secrets cloud ne sont jamais dans Git : ils sont fournis par
  l'environnement local de chaque développeur, voir la section 13.

---

## 3. Authentification et autorisation

### 3.1 Clerk : configuration de l'instance de développement

L'application Clerk de développement **ImmoGest** est configurée ainsi :

- accès **Invite-only** : pas d'inscription publique, pas d'allowlist ;
- connexion **e-mail + mot de passe** uniquement, aucune connexion sociale ;
- longueur minimale de mot de passe : **15 caractères**, rejet des mots de
  passe compromis activé ;
- verrouillage après **5 échecs** de connexion, pendant **1 heure** ;
- **Device Trust** activé : un nouvel appareil déclenche un code de
  vérification après le mot de passe ;
- protection contre l'énumération d'utilisateurs activée ;
- le rôle métier est porté par les métadonnées publiques Clerk
  `publicMetadata.role` et injecté dans le jeton de session par le claim
  personnalisé suivant, au niveau racine du JWT :

```json
{
  "role": "{{user.public_metadata.role}}"
}
```

Le claim est volontairement à la racine (`role`) et non imbriqué
(`metadata.role`), car c'est ce format que lisent WildFly, la gateway et les
microservices.

### 3.2 Comptes de test par rôle

Sept comptes de test existent, un par rôle. Les mots de passe sont détenus
hors dépôt et ne figurent dans aucun document :

| Rôle | Adresse de test |
|---|---|
| `ADMIN` | `admin+clerk_test@example.com` |
| `GESTIONNAIRE` | `gestionnaire+clerk_test@example.com` |
| `AGENT_VISITE` | `agent+clerk_test@example.com` |
| `TECHNICIEN` | `technicien+clerk_test@example.com` |
| `PROPRIETAIRE` | `proprietaire+clerk_test@example.com` |
| `COMPTABLE` | `comptable+clerk_test@example.com` |
| `LOCATAIRE` | `locataire+clerk_test@example.com` |

Pour ces adresses `+clerk_test@example.com`, en environnement Clerk
**Development uniquement**, le code de vérification Device Trust est le code
de test fixe `424242`. Ce code n'a aucune valeur en production et ne doit
jamais être présenté comme un mécanisme de sécurité réel.

### 3.3 Validation des jetons côté WildFly

Le module web utilise un mécanisme d'authentification Jakarta Security
personnalisé qui :

- accepte le jeton en en-tête `Authorization: Bearer …` ou via le cookie de
  session Clerk ;
- valide la signature **RS256** via le JWKS Clerk, l'émetteur (`iss`),
  l'expiration avec une tolérance d'horloge de 30 secondes, `nbf`, un sujet
  (`sub`) non vide et un rôle appartenant à la liste blanche des sept rôles ;
- rejette tout jeton invalide et tout rôle absent ou inconnu : aucun rôle
  par défaut n'est inventé, en particulier jamais `LOCATAIRE` par défaut ;
- expose un principal applicatif portant l'identifiant Clerk, le rôle,
  l'e-mail et le nom d'affichage, sans jamais contenir le jeton ;
- alimente la sécurité EJB : `@DeclareRoles` déclare les sept rôles et
  `@RolesAllowed` protège les services métier.

Comportement vérifié au runtime :

| Cas | Résultat |
|---|---|
| Page publique | `200` |
| `GET /api/v1/biens` et `GET /api/v1/referentiels/types-bien`, seuls endpoints API publics | `200` |
| API protégée sans jeton | `401` |
| API protégée avec jeton invalide | `401` |
| `/admin` en anonyme | redirection `302` vers la page de connexion |
| `/admin/utilisateurs` connecté en `LOCATAIRE` | page `403` |

### 3.4 Microservices et gateway

La gateway et les quatre microservices métier Spring Boot agissent en
resource servers OAuth2 : signature, émetteur, expiration et rôle sont
validés, le rôle étant converti en autorité `ROLE_<ROLE>` après contrôle de
la liste blanche des sept rôles. Un rôle absent ou inconnu ne donne aucune
autorité.

Limite connue : le contrôle explicite de l'audience (`aud`) du jeton n'est
pas démontré dans la configuration actuelle, voir S-03 dans la traçabilité.

**S-04 — Appels service-à-service (rôle technique dédié).**

Clerk, dans l'application de développement actuelle, ne fournit pas de
client machine `client_credentials` sans créer une application et un
secret supplémentaires. L'équivalent interne retenu, assumé comme tel,
est un jeton technique dédié :

- variable d'environnement `IMMOGEST_SERVICE_TOKEN`, jamais codée en dur
  ni commitée avec une valeur réelle (`.env.example` et Compose ne
  contiennent qu'une valeur de démonstration `change-me`) ;
- en-tête `X-Immogest-Service-Token`, comparé en temps constant ;
- rôle technique distinct `ROLE_SERVICE`, qui n'est aucun des sept rôles
  métier, accordé uniquement sur deux endpoints internes précis, ceux
  que le cœur appelle réellement (`LeaseIntegrationClient`) :
  `GET /api/v1/maintenance/diagnostics/biens/{id}/eligibility` et
  `POST /api/v1/rents/schedules` ;
- jeton absent : la propagation du JWT utilisateur reste le chemin
  habituel, inchangée ; jeton faux, ou jeton présenté sur tout autre
  endpoint : `401` ;
- le client du cœur envoie le jeton technique en plus du JWT utilisateur
  propagé, uniquement si la variable est présente dans l'environnement.

Preuves : tests unitaires du filtre dans maintenance (5) et rent (4),
puis au runtime, services reconstruits et healthy : eligibility sans
jeton `401`, mauvais jeton `401`, jeton de démonstration `200`, même
jeton sur `/interventions` `401` ; rent schedules sans jeton `401`,
mauvais jeton `401`, jeton de démonstration avec corps invalide `400`
(authentification franchie, validation métier, aucune création).

Limite honnête : ce n'est pas le flux OAuth2 `client_credentials`
formel (pas de jeton signé à durée courte émis par le fournisseur
d'identité) ; c'est un secret partagé d'environnement, à faire tourner
et à remplacer par un vrai client machine si l'équipe crée une
application Clerk/Keycloak dédiée.

### 3.5 Rate limiting et corrélation à la gateway

- Limite de **100 requêtes par minute** par utilisateur authentifié, avec
  repli sur l'adresse IP réelle pour les appels anonymes ;
  `X-Forwarded-For` n'est pas cru.
- Réponse `429` avec en-têtes `X-RateLimit-Limit`,
  `X-RateLimit-Remaining` et `Retry-After`.
- Chaque requête reçoit ou propage un `X-Correlation-Id`, présent aussi sur
  les réponses `401` et `429`, et repris dans les journaux JSON.

Preuve de répétition : 100 requêtes admises, `429` à la 101e.

---

## 4. Fonctionnalités F-33, F-34, F-35 et règle RM-08

### 4.1 F-33 — Console d'administration

Réservée au rôle `ADMIN`, la console permet de gérer les utilisateurs
(rôle, agence, activation/désactivation), les agences et les types de
biens, avec validation des entrées, contrainte des sept rôles et gardes
anti-auto-rétrogradation et anti-auto-désactivation.

Synchronisation Clerk : le changement de rôle est répercuté dans
`publicMetadata.role` via l'API Backend Clerk, la clé secrète n'étant lue
que depuis l'environnement par l'application. La désactivation coupe
l'accès partout : l'utilisateur localement désactivé reçoit `403` sur le web
et l'API même avec un JWT Clerk encore valide, et le compte est banni côté
Clerk, puis débanni à la réactivation.

Limite connue : la création et la suppression complètes d'un compte Clerk
(`provisionUser` / `deprovisionUser`) existent au niveau service et ont été
prouvées avec un compte jetable, mais ne sont pas encore câblées dans
l'interface : la création depuis la console crée l'utilisateur local seul.

### 4.2 F-34 — Consultation du journal d'audit

L'onglet Journal d'audit de la console admin affiche les traces avec
filtres (utilisateur, action, entité, période), pagination et export CSV
filtré. L'export est lui-même journalisé. L'adresse IP enregistrée est
l'adresse réelle de la requête, jamais `X-Forwarded-For`.

### 4.3 F-35 — Délégation de portefeuille

Un gestionnaire peut déléguer temporairement son portefeuille à un autre
gestionnaire, pour **1 à 30 jours**, avec les règles suivantes :

- source et cible différentes, toutes deux gestionnaires actifs ;
- pas deux délégations actives qui se chevauchent pour une même source ;
- création et révocation journalisées de façon durable ;
- le délégué voit les biens délégués dans les listes et compteurs, pas
  seulement en accès direct ;
- expiration ou révocation coupe l'accès immédiatement, l'ensemble des
  gestionnaires accessibles étant relu à chaque appel.

### 4.4 RM-08 — Audit insert-only

Les lectures et modifications des candidatures et des baux sont tracées
dans `journal_audit` : acteur, action, entité, identifiant, détails,
adresse IP réelle et date.

- Les lectures sont écrites dans une transaction séparée
  (`REQUIRES_NEW`) pour survivre à un rollback métier.
- Les modifications sont écrites dans la transaction métier, pour
  l'atomicité.
- Les refus d'accès S-07 sont journalisés avant le rejet `403`, dans une
  transaction séparée.
- Un trigger PostgreSQL rejette tout `UPDATE` et tout `DELETE` sur
  `journal_audit` : le journal est **insert-only**. Cela a été prouvé en
  conditions réelles sur Neon, les deux tentatives rejetées et les compteurs
  inchangés.

Le schéma et le trigger sont versionnés dans
[`db/01-immogest-core.sql`](db/01-immogest-core.sql).

---

## 5. Protections applicatives

### 5.1 S-07 — Restriction au portefeuille

Un gestionnaire ne peut agir que sur son propre portefeuille, ou sur un
portefeuille qui lui est délégué (F-35). Tout accès hors périmètre est
refusé en `403` et journalisé. Un `ADMIN` actif n'est pas bloqué par ce
contrôle.

### 5.2 S-08 — Masquage des champs selon le rôle

Un filtre de champs applique le principe du moindre privilège dans les DTO :

- revenus du candidat : visibles `ADMIN`, `GESTIONNAIRE` et le locataire
  concerné ; masqués pour `PROPRIETAIRE` ;
- IBAN et coordonnées du propriétaire : complets pour l'administration et la
  gestion, IBAN seul pour `COMPTABLE`, IBAN masqué pour `PROPRIETAIRE` ;
- identifiants internes, adresse exacte, code postal et version des biens
  masqués hors gestion ;
- rôle absent ou inconnu : vue la plus restrictive.

### 5.3 En-têtes, CSRF, cookies

Vérifié sur la page servie :

- Content-Security-Policy restrictive, dont `object-src 'none'`,
  `base-uri 'self'`, `frame-ancestors 'none'`, l'origine Clerk étant dérivée
  de la configuration et non codée en dur ;
- `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`,
  `Referrer-Policy: strict-origin-when-cross-origin`,
  `Permissions-Policy` restrictive,
  `Cross-Origin-Opener-Policy: same-origin-allow-popups` ;
- protection CSRF sur les formulaires et les appels API authentifiés par
  cookie, les appels API Bearer en étant exemptés ;
- cookie de session `HttpOnly` et `SameSite=Lax`.

**S-13 — Profil HTTPS local.** Un override Compose dédié,
[`docker-compose.https.yml`](../docker-compose.https.yml), active le
HTTPS au point d'entrée web sans toucher à la démonstration HTTP par
défaut :

```powershell
docker compose -f docker-compose.yml -f docker-compose.https.yml up -d
# https://localhost:8443/immogest/  (certificat auto-signé local)
```

- le certificat auto-signé est généré localement dans le conteneur au
  premier démarrage (`keytool`, SAN `localhost`/`127.0.0.1`), jamais
  commité ni présent dans l'image ; le mot de passe du keystore vient de
  `IMMOGEST_HTTPS_KEYSTORE_PASSWORD` (valeur de démonstration dans
  l'override, à changer) ; le listener HTTPS WildFly/Elytron est déclaré
  par `web-interface/src/main/wildfly/setup-https.cli` ;
- sur une requête réellement HTTPS : en-tête
  `Strict-Transport-Security: max-age=31536000; includeSubDomains`
  (S-12) et attribut `Secure` ajouté aux cookies émis, en plus de
  `HttpOnly` et `SameSite=Lax` ; le cookie de session est aussi posé
  `Secure` quand `IMMOGEST_HTTPS_ENABLED=true` ;
- en HTTP local (profil par défaut) : ni HSTS ni `Secure`, la
  démonstration n'est pas cassée.

Preuves au runtime, web reconstruit avec l'override :
`https://localhost:8443/immogest/connexion` répond `200` avec HSTS et
cookie de session `secure; HttpOnly`, et la même page en HTTP répond
toujours `200`. Tests unitaires : Secure+HSTS uniquement en HTTPS,
aucun des deux en HTTP.

Limite honnête : certificat auto-signé local (accepté par l'exigence),
HTTPS au point d'entrée web seulement ; les appels internes Compose
restent en HTTP sur le réseau privé, et la gateway n'a pas de listener
HTTPS propre.

### 5.4 Swagger et Prometheus protégés

Sur la gateway et les microservices métier, Swagger/OpenAPI et l'endpoint
Prometheus sont réservés au rôle `ADMIN` : sans jeton, `401`. Seuls
`health` et `info` restent publics, pour les healthchecks Docker.
Prometheus ne scrape les services que via un jeton interne dédié, accepté
uniquement depuis le réseau privé Compose ; depuis l'hôte, même avec ce
jeton de démonstration, l'accès est refusé.

### 5.5 S-15 — Upload sécurisé des documents de bien

Le seul endpoint d'upload réel est celui des documents de bien
(F-04/F-14, `POST /gestion/documents`, authentifié : en anonyme,
redirection `302` vers la connexion). La validation est faite côté
serveur, en profondeur :

- taille maximale **10 Mo**, imposée à trois niveaux :
  `@MultipartConfig` (`maxFileSize`/`maxRequestSize`), contrôle servlet
  et lecture bornée dans `DocumentStorage` (`readNBytes(MAX + 1)`) ;
- **type réel lu dans le contenu** (magic bytes PDF `%PDF-`, JPEG
  `FF D8 FF`, PNG) : seuls PDF, JPEG et PNG sont acceptés, et le MIME
  réel doit correspondre à la fois au MIME déclaré et à l'extension du
  nom d'origine — un exécutable renommé `.pdf`, un script HTML renommé
  `.png`, une extension `.php` ou double `.pdf.exe` sont refusés ;
- **renommage aléatoire** : le fichier est stocké sous un nom `UUID`
  avec l'extension du type réel, jamais sous le nom fourni (le nom
  d'origine, nettoyé de tout chemin, ne sert qu'aux métadonnées) ;
- **stockage hors racine web** : `UPLOAD_STORAGE_DIR`, soit
  `/app/uploads` sur volume Docker dédié en Compose, jamais servi en
  statique ; le téléchargement repasse par le service privé, qui
  vérifie que le chemin réel reste dans le répertoire de stockage
  (anti-traversée et anti-lien symbolique) et sert en pièce jointe avec
  `nosniff` et `Cache-Control: private, no-store`.

Preuves : `DocumentStorageTest` (10 tests : renommage aléatoire,
MIME/extension incohérents, exécutable et HTML renommés, extensions
dangereuses et doubles, fichier vide, plus de 10 Mo, JPEG/PNG valides,
lecture bornée, chemin hors stockage refusé) et tests servlet
(4 tests, dont refus au-delà de 10 Mo avant tout appel métier).

Limite honnête : la détection repose sur les magic bytes d'en-tête,
sans analyse antivirus ni validation structurelle complète du PDF ou
des images (un fichier polyglotte commençant par un en-tête valide
n'est pas détecté).

### 5.6 Limites de sécurité assumées

- **S-03** : audience JWT non prouvée comme contrôle explicite.
- **S-04** : équivalent interne par jeton technique d'environnement et
  rôle `ROLE_SERVICE` sur deux endpoints précis (section 3.4), pas le
  flux OAuth2 `client_credentials` formel d'un client machine.
- **S-12/S-13** : HTTPS démontré au point d'entrée web en profil local
  auto-signé (section 5.3) ; appels internes Compose en HTTP privé,
  pas de listener HTTPS sur la gateway.
- **S-15** : upload sécurisé démontré (section 5.5) ; détection par
  magic bytes d'en-tête, sans antivirus ni validation structurelle.
- **S-10/S-11** : échappement des sorties et requêtes paramétrées largement
  présents, sans preuve d'exhaustivité absolue.

---

## 6. DevOps : Docker, CI, scans, release

### 6.1 Images Docker

Huit images applicatives, chacune avec un Dockerfile multi-stage, runtime
JRE et utilisateur non-root :

| Image | Dockerfile |
|---|---|
| discovery-service | `microservices-integration/discovery-service/Dockerfile` |
| api-gateway | `microservices-integration/api-gateway/Dockerfile` |
| maintenance-service | `microservices-integration/maintenance-service/Dockerfile` |
| incident-service | `microservices-integration/incident-service/Dockerfile` |
| rent-service | `microservices-integration/rent-service/Dockerfile` |
| notification-service | `microservices-integration/notification-service/Dockerfile` |
| garantie-soap-service | `microservices-integration/garantie-soap-service/Dockerfile` |
| web WildFly | `web-interface/Dockerfile` |

Le `.dockerignore` racine exclut secrets, `.git`, artefacts de build et
`node_modules` du contexte de construction.

### 6.2 Docker Compose

[`docker-compose.yml`](../docker-compose.yml) démarre la plateforme complète :
web WildFly, gateway, discovery, quatre microservices métier,
garantie-soap, RabbitMQ avec initialisation idempotente de la topologie du
contrat E1/E3, Prometheus et Grafana. Points de conception :

- healthchecks sur chaque service et dépendances conditionnées à l'état
  `healthy` ;
- réseaux séparés `frontend`, `backend`, `data` ;
- volumes nommés pour RabbitMQ, les uploads, Prometheus et Grafana ;
- Prometheus et Grafana liés à `127.0.0.1` uniquement ;
- fichiers d'environnement chargés dans l'ordre `.env` puis `.env.local`,
  le second ayant priorité, en cohérence avec les scripts de l'équipe ;
- URL internes forcées sur les noms de services Compose.

Redémarrage complet mesuré en répétition : arrêt propre sans suppression de
volumes, puis **11/11 conteneurs healthy en environ 90 secondes**.

[`docker-compose.prod.yml`](../docker-compose.prod.yml) décrit le même
ensemble à partir des images GHCR publiées, sans rebuild local, version
sélectionnée par `IMMOGEST_TAG`.

Limite D-10 : le démarrage sur machine vierge avec le seul `.env.example`
n'est pas prouvé, à cause des dépendances cloud et de l'environnement
complet requis, voir section 9.

### 6.3 Intégration continue

[`.github/workflows/ci.yml`](../.github/workflows/ci.yml) : sur push `main` et
pull request, JDK 21, Node pour Tailwind, `./mvnw -B verify`, rapport JaCoCo
publié en artefact, permissions minimales en lecture seule. Le module core
a une porte de couverture JaCoCo de **60 %** d'instructions ; couverture
mesurée lors de la remise en vert : **64,48 %**, sans abaissement de seuil.

### 6.4 Scans de sécurité : état rouge assumé

[`.github/workflows/security.yml`](../.github/workflows/security.yml) exécute
trois jobs, rapports publiés en artefacts :

- OWASP Dependency-Check, échec à partir de CVSS 9 ;
- Trivy filesystem, échec sur CRITICAL corrigeable ;
- Trivy image de la gateway, échec sur CRITICAL corrigeable.

État constaté, sans masquage de seuil :

- Trivy filesystem : **261 CRITICAL corrigeables** en comptant les doublons
  entre modules, principalement liés à l'ancienneté de Spring Boot 3.3.5 /
  Spring Cloud 2023.0.3 ;
- Trivy image gateway : **4 CRITICAL corrigeables** restantes après correction
  Netty ;
- Dependency-Check ne produit pas encore de rapport exploitable faute de clé
  `NVD_API_KEY` dans les secrets GitHub Actions, à ajouter par le
  propriétaire du dépôt sans jamais la coller dans un chat ou un fichier.

Plan : montée de version coordonnée Spring Boot / Spring Cloud avec
l'équipe, puis re-scan ; en attendant, S-18 est présenté comme une dette de
dépendances documentée, jamais comme un scan vert.

### 6.5 Release

[`.github/workflows/release.yml`](../.github/workflows/release.yml) : sur tag
`v*`, build et tests Java 21, puis publication des 8 images sur GHCR,
`ghcr.io/wajih-ben/immogest-<service>:<tag>` et `latest`, avec le seul
`GITHUB_TOKEN`.

Le tag **`v0.3.0`** a été publié : Release réussie, 8 images disponibles.
C'est un tag honnête d'étape, pas un `v1.0.0` : les scans et les limites
ci-dessus restent ouverts. Les packages GHCR sont publics par défaut car le
dépôt est public ; leur visibilité n'a pas été modifiée.

### 6.6 Protection de `main`

Protection légère active : force-push et suppression de `main` bloqués, push
direct autorisé, pas d'obligation de pull request ni de CI verte. C'est un
choix d'équipe assumé, qui ne satisfait pas formellement D-02/D-03 dans
leur forme stricte.

---

## 7. Données de démonstration D-11

[`db/seed-d11-demo.sql`](db/seed-d11-demo.sql) est idempotent et strictement
limité aux lignes de démonstration, sans écraser les données de l'équipe.
Contenu vérifié après double application, compteurs inchangés :

| Donnée | Volume |
|---|---|
| Agence | 1 |
| Types de biens | 3 |
| Résidences | 5 |
| Propriétaires et mandats | 30 |
| Locataires / candidats | 80 |
| Biens | 100 |
| Documents | 200 lignes |
| Baux actifs | 25 |

Limites : le seed n'est pas chargé automatiquement au démarrage Compose, et
les 200 lignes de documents pointent vers des fichiers absents du dépôt :
les photos et diagnostics de démonstration ne s'affichent pas tant que les
fichiers ne sont pas fournis dans le stockage d'uploads. Les comptes du
seed sont des lignes locales ; les comptes connectables par rôle restent les
sept comptes de test Clerk de la section 3.2.

---

## 8. Observabilité et journaux

### 8.1 Prometheus et Grafana

- Prometheus et Grafana sont dans Compose, liés à `127.0.0.1` :
  Grafana sur `http://localhost:3000`, Prometheus sur
  `http://localhost:9090`.
- Configuration versionnée :
  [`observability/prometheus/prometheus.yml`](observability/prometheus/prometheus.yml),
  provisioning Grafana et dashboard
  [`observability/grafana/dashboards/immogest-observability.json`](observability/grafana/dashboards/immogest-observability.json).
- **7 cibles UP** : gateway, quatre services métier, RabbitMQ et ses files.
- Dashboard « ImmoGest - Observabilite » : cibles UP, taux de requêtes HTTP,
  latence p95, erreurs 4xx/5xx, heap JVM, messages RabbitMQ prêts.
- Limite visuelle : sans trafic métier suffisant, latence et erreurs
  affichent « No data » ; générer quelques appels avant la démonstration.
- Le web WildFly n'est pas scrapé par Prometheus, limite D-12.

### 8.2 Journaux JSON corrélés

Gateway, microservices et web émettent des journaux JSON structurés :
horodatage, niveau, service, logger, message et `correlationId`. Une ligne
`http_request` par requête avec méthode, chemin sans query string, statut et
durée. Aucun en-tête d'authentification, corps, query string, jeton ou
secret n'est journalisé. Le `X-Correlation-Id` d'un appel a été retrouvé dans
les journaux gateway et web pendant la répétition.

---

## 9. Démarrage et vérification

### 9.1 Prérequis

- Docker Desktop démarré, avec Docker Compose ;
- accès réseau aux services cloud : Clerk, Neon, MongoDB Atlas, Resend ;
- un environnement local complet, voir ci-dessous ;
- pour construire hors Docker : JDK 21 et Node/npm, le wrapper Maven du
  dépôt suffisant pour Maven.

### 9.2 Variables d'environnement, noms uniquement

Le modèle est [`.env.example`](../.env.example). Les valeurs réelles vivent
dans `.env` et/ou `.env.local`, jamais commitées. Noms utilisés :

```text
DATABASE_URL, DATABASE_URL_UNPOOLED
NEON_CORE_DB_URL, NEON_CORE_DB_USER, NEON_CORE_DB_PASSWORD
NEON_MAINTENANCE_DB_URL, NEON_INCIDENT_DB_URL, NEON_RENT_DB_URL
MONGODB_ATLAS_URI
RESEND_API_KEY, RESEND_FROM_EMAIL
CLERK_PUBLISHABLE_KEY, CLERK_SECRET_KEY, CLERK_ISSUER_URL, CLERK_JWKS_URL
RABBITMQ_HOST, RABBITMQ_PORT, BROKER_USER, BROKER_PASSWORD
UPLOAD_STORAGE_DIR, OPENAI_API_KEY
DISCOVERY_PORT, GATEWAY_PORT, MAINTENANCE_PORT, INCIDENT_PORT,
RENT_PORT, NOTIFICATION_PORT, GARANTIE_SOAP_PORT
MAINTENANCE_SERVICE_BASE_URL, INCIDENT_SERVICE_BASE_URL,
RENT_SERVICE_BASE_URL, API_GATEWAY_BASE_URL
EUREKA_URL, GARANTIE_SOAP_URL
IMMOGEST_SCRAPE_TOKEN, GRAFANA_ADMIN_USER, GRAFANA_ADMIN_PASSWORD
IMMOGEST_SERVICE_TOKEN  # S-04, jeton technique service-a-service
IMMOGEST_HTTPS_ENABLED, IMMOGEST_HTTPS_KEYSTORE_PASSWORD  # S-13
IMMOGEST_TAG            # compose prod uniquement
```

Attention à la cohérence Clerk : publishable key, issuer, JWKS et secret
key doivent appartenir à la **même** application Clerk. Un mélange
d'applications laisse les scénarios anonymes verts mais fait échouer le
login réel.

### 9.3 Commandes

Depuis la racine du dépôt :

```powershell
docker compose up -d
docker compose ps
```

Arrêt propre, en conservant les volumes et les données :

```powershell
docker compose down
```

Ne pas ajouter `-v` sauf décision explicite de tout réinitialiser :
`-v` supprime les volumes, donc les données locales RabbitMQ, uploads,
Prometheus et Grafana.

Variante HTTPS locale du point d'entrée web (S-13, certificat
auto-signé généré dans le conteneur, `https://localhost:8443/immogest/`) :

```powershell
docker compose -f docker-compose.yml -f docker-compose.https.yml up -d
```

Variante images publiées :

```powershell
docker compose -f docker-compose.prod.yml up -d
```

### 9.4 URL locales

| Service | URL |
|---|---|
| Application web | `http://localhost:8080/immogest/` |
| Page de connexion | `http://localhost:8080/immogest/connexion` |
| Console admin | `http://localhost:8080/immogest/admin/utilisateurs` |
| Gateway | `http://localhost:8091` |
| Discovery Eureka | `http://localhost:8761` |
| Maintenance / Incident / Rent / Notification / SOAP | ports `8081` à `8085` |
| Grafana | `http://localhost:3000` |
| Prometheus | `http://localhost:9090` |

### 9.5 Vérifications rapides attendues

```powershell
curl.exe -s -o NUL -w "%{http_code}" http://localhost:8080/immogest/connexion
# attendu : 200

curl.exe -s -o NUL -w "%{http_code}" http://localhost:8080/immogest/api/v1/biens
# attendu : 200, données de démonstration

curl.exe -s http://localhost:8091/actuator/health
# attendu : {"status":"UP"}
```

Pour une API protégée sans jeton, le résultat attendu est `401` ; le choix
exact de l'endpoint protégé dépend de l'état des données, le runbook de
démonstration donne la séquence complète.

---

## 10. Traçabilité S-01 à S-18

| ID | État | Preuve | Limite |
|---|---|---|---|
| S-01 | Partiel, écart validé | Clerk OIDC/JWT, feu vert prof avant démarrage | Des références Keycloak subsistent dans la documentation partagée |
| S-02 | OK | Mécanisme Jakarta Security, `@DeclareRoles`, `@RolesAllowed`, 401 runtime | Pas le mécanisme OIDC standard, équivalent fonctionnel |
| S-03 | Partiel | Resource servers JWT, signature/issuer/expiration/rôle | Audience non prouvée |
| S-04 | OK, équivalent interne | Jeton technique d'environnement, `ROLE_SERVICE` sur eligibility + schedules, 401/200/400 runtime, tests 5+4 | Pas le flux `client_credentials` formel, secret partagé à faire tourner |
| S-05 | OK | Clerk : 15 caractères, lockout 5/1 h, Device Trust vu au login réel | Configuration dans Clerk, pas dans Git |
| S-06 | OK | RBAC serveur, 403 LOCATAIRE validé | — |
| S-07 | OK | ManagerAccess, délégation, refus journalisé | Scénario connecté à rejouer si le jury demande |
| S-08 | OK | RoleFieldFilter et tests | — |
| S-09 | OK | CSRF formulaires et API cookie, 403 prouvé | — |
| S-10 | Partiel | Échappement largement présent dans les JSP | Exhaustivité non prouvée |
| S-11 | OK avec réserve | Requêtes paramétrées | Un grep ne prouve pas l'absence totale de JPQL dynamique risqué |
| S-12 | OK | CSP, nosniff, frame, referrer, permissions, COOP, HSTS sur requête HTTPS | HSTS volontairement absent en HTTP local |
| S-13 | OK, profil local | `docker-compose.https.yml`, certificat auto-signé généré dans le conteneur, HTTPS 200 + HSTS + cookie Secure prouvés, HTTP par défaut inchangé | Auto-signé local, interne Compose en HTTP privé, gateway sans HTTPS |
| S-14 | OK | Rate limit 100/min, 429 à la 101e, Retry-After | — |
| S-15 | OK | Magic bytes PDF/JPEG/PNG, MIME réel = déclaré = extension, ≤ 10 Mo à 3 niveaux, renommage UUID, `/app/uploads` hors racine web, tests 10+4 | Magic bytes d'en-tête seulement, pas d'antivirus |
| S-16 | OK | `.gitignore` durci, historique Git scanné sans secret réel | Rotations OpenAI/broker côté coéquipier en attente |
| S-17 | OK | Journal insert-only prouvé, F-34, capture audit | — |
| S-18 | Non OK | Scans en place, seuils honnêtes, rapports en artefacts | Scans rouges, voir section 6.4 |

---

## 11. Traçabilité D-01 à D-14

| ID | État | Preuve | Limite |
|---|---|---|---|
| D-01 | Partiel | Monorepo GitHub | Enseignant collaborateur non vérifiable depuis le dépôt |
| D-02 | Partiel | `main` protégée légèrement, branches feature existantes | Pas de branche `develop`, pas le flux strict |
| D-03 | Partiel, écart assumé | PR #1 à #3, puis direct sur `main` autorisé | Pas de PR/review/CI obligatoires |
| D-04 | Partiel | Commits largement conventionnels | Références d'issues quasi absentes |
| D-05 | Non vérifiable | — | Issues/Kanban non prouvés depuis le dépôt |
| D-06 | Partiel | Tag `v0.3.0` | Pas de `v1.0.0` final ni notes formelles |
| D-07 | OK, écart mineur | Release GHCR 8 images version + latest | Pas de tag image SHA séparé |
| D-08 | OK | `docker-compose.prod.yml` sans rebuild | — |
| D-09 | OK | 8 Dockerfile multi-stage non-root | — |
| D-10 | Partiel | Compose healthchecks, réseaux, volumes, redémarrage mesuré | Machine vierge non prouvée, dépendances cloud |
| D-11 | Partiel | Seed idempotent, volumes vérifiés | Pas automatique au démarrage, fichiers documents absents |
| D-12 | Partiel | Actuator health/metrics Spring | Web WildFly non scrapé |
| D-13 | OK, limite visuelle | Prometheus, Grafana, dashboard, 7 cibles UP | Latence/erreurs « No data » sans trafic |
| D-14 | OK | Logs JSON corrélés gateway/services/web | — |

---

## 12. Captures d'évaluation

Les huit captures E4 sont versionnées dans [`screen/E4/`](../screen/E4/) :

| Fichier | Preuve |
|---|---|
| `01a-page-connexion.png` | Formulaire de connexion Clerk |
| `01b-clerk-dashboard.png` | Application Clerk, Invite-only, claim rôle |
| `02a-admin-users.png` | Console admin, utilisateurs, connecté ADMIN |
| `02b-admin-audit.png` | Journal d'audit avec traces RM-08 |
| `03-acces-refuse-403.png` | LOCATAIRE refusé sur l'administration, 403 |
| `04-docker-compose-ps.png` | 11 conteneurs healthy |
| `05-github-actions-ci.png` | CI verte, artefact JaCoCo |
| `06-monitoring-grafana.png` | Dashboard Grafana, 7 cibles UP |

---

## 13. Secrets et hygiène de sécurité

- Ne jamais committer `.env` ni `.env.local` : ils sont ignorés par Git et
  exclus des contextes Docker.
- Ne jamais coller une clé, un mot de passe ou un jeton dans un chat, une
  capture, un ticket ou un document. Les captures d'écran d'un fichier
  d'environnement ouvert sont à proscrire.
- La clé secrète Clerk n'est lue que par l'application depuis
  l'environnement ; elle ne doit être ni affichée ni journalisée.
- Toute clé exposée doit être rotée immédiatement, l'ancienne révoquée.
- Les clés partagées pour la démonstration, y compris celles transmises
  entre coéquipiers, doivent être **révoquées ou régénérées après la
  soutenance**, et les messages les contenant supprimés quand c'est
  possible. Les rotations OpenAI et broker restent à la charge du
  coéquipier propriétaire.
- Les valeurs de démonstration Grafana, du jeton de scrape, du jeton
  technique S-04 et du mot de passe keystore S-13 présentes dans
  `.env.example` et les fichiers Compose sont des valeurs de démo
  locales `change-me`, à changer pour tout usage réel.
- L'historique Git a été scanné : seul `.env.example` a été commité parmi
  les fichiers sensibles, aucun secret réel trouvé.

---

## 14. Limites restantes et plan d'amélioration

Par priorité soutenance :

1. **Scans S-18 rouges** : montée coordonnée Spring Boot / Spring Cloud,
   ajout de `NVD_API_KEY` par le propriétaire du dépôt, re-scan complet.
2. **Machine vierge D-10** : tester un clone propre avec environnement
   minimal documenté, ou assumer formellement les prérequis cloud.
3. **S-04** : équivalent interne démontré (jeton technique +
   `ROLE_SERVICE`) ; passage éventuel à un vrai client machine
   `client_credentials` si l'équipe crée l'application dédiée.
4. **S-13/S-12** : profil HTTPS local démontré ; certificat reconnu et
   HTTPS interne/gateway seulement si un déploiement réel l'exige.
5. **S-15** : upload sécurisé démontré ; antivirus et validation
   structurelle des fichiers en durcissement ultérieur.
6. **F-33** : câbler provision/déprovision Clerk dans l'interface.
7. **Process Git D-02/D-03/D-05** : `develop`, PR obligatoires,
   Issues/Kanban, ou assumer l'écart d'équipe par écrit.
8. **Release finale** : `v1.0.0` et notes de version quand tout est prêt,
   sans réécrire le tag `v0.3.0`.
9. **Détails** : fichiers documents du seed, trafic Grafana avant démo,
   SonarCloud si l'équipe veut l'ajouter avec un compte dédié.

Ce qui est assumable tel quel, à condition de le dire clairement : Clerk au
lieu de Keycloak avec le feu vert du prof, le direct sur `main` comme choix
d'équipe autorisé, et les scans rouges comme dette de dépendances documentée
avec rapports et plan. Ce qui ne doit jamais être prétendu : un scan vert,
une machine vierge prouvée, un flux `client_credentials` formel, ou un
HTTPS de production à certificat reconnu — le HTTPS démontré est le
profil local auto-signé de la section 5.3.

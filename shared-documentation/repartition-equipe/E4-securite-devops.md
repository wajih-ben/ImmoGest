# E4 — Sécurité et DevOps (`security-devops/`)

## 1. Rôle et objectif
Tu es le garant de **la sécurité globale de la plateforme**, de **l'administration / audit** et de **toute l'industrialisation DevOps** (Git, CI/CD, Docker, observabilité).  
C'est grâce à ton travail que le projet démarre sur une machine vierge avec une seule commande (`docker compose up -d`) et passe les tests de sécurité en direct lors de la soutenance (3 points / 20).

---

## 2. Ton périmètre fonctionnel (`F-33` à `F-35`) et audit (`RM-08`)

### Module 5.10 — Administration et audit
* **`F-33`** : Gestion des utilisateurs, des rôles, des agences et des types de biens.
* **`F-34`** : Journal d'audit consultable et exportable : *qui, quoi, quand, depuis quelle adresse IP*.
* **`F-35`** : Délégation temporaire de portefeuille entre gestionnaires (1 à 30 jours, tracée).

### Règle métier obligatoire (`RM-08`)
* **`RM-08`** *(Intercepteur EJB/CDI `@AroundInvoke`, table en insertion seule)* : Toute lecture ou modification d'un dossier de candidature ou d'un bail est tracée (utilisateur, action, entité, date, IP). **Le journal ne peut jamais être modifié ou supprimé, même par un `ADMIN`.**

---

## 3. Sécurité (`S-01` à `S-18`)

* **Keycloak 24+ (`S-01`, `S-05`)** :
  * Configurer le realm **`immogest`** en OpenID Connect (export JSON du realm pour démarrage automatique).
  * Créer les **7 rôles** (`ADMIN`, `GESTIONNAIRE`, `AGENT_VISITE`, `TECHNICIEN`, `PROPRIETAIRE`, `COMPTABLE`, `LOCATAIRE`) + comptes de test.
  * Politique de mot de passe : **12 caractères minimum** + verrouillage après **5 échecs** (et option Google OAuth si activée).
* **Sécurité applicative (`S-02` à `S-04`, `S-06` à `S-15`)** :
  * **Jakarta Security** sur le cœur (`@OpenIdAuthenticationMechanismDefinition`, `@DeclareRoles`, `@RolesAllowed`).
  * Validation JWT sur les microservices + appels inter-services en **`client_credentials`**.
  * Vérification côté serveur du RBAC (`S-06`), de la propriété des ressources (`403` journalisé sur `/biens/1234`, `S-07`) et du filtrage des champs (`S-08`).
  * Protections web : CSRF (`S-09`), XSS (`S-10`), requêtes paramétrées (`S-11`), en-têtes HTTP (`S-12`), HTTPS + cookies sécurisés (`S-13`), Rate Limiting Gateway (`S-14`), upload sécurisé (`S-15`).
* **Secrets (`S-16` à `S-18`)** :
  * **Zéro secret dans Git** : `.env` dans `.gitignore`, fournir `.env.example` complet (Neon, MongoDB Atlas, Resend, Keycloak), utiliser GitHub Secrets pour la CI.

---

## 4. DevOps, CI/CD et Observabilité (`D-01` à `D-14`)

* **Git & GitHub (`D-01` à `D-06`)** :
  * Protection de `main`, flux `develop` + `feature/F-xx-...`, PR avec 1 relecture + CI verte, commits conventionnels, Issues/Kanban, tags `v0.1.0` (S4), `v0.2.0` (S6), `v1.0.0` (rendu).
* **GitHub Actions (`ci.yml` & `release.yml`)** :
  * `ci.yml` : build Maven, tests unitaires + Testcontainers, JaCoCo (échec si < 60 %), **SonarCloud**, **OWASP Dependency-Check**, **Trivy**.
  * `release.yml` (`D-07`, `D-08`) : sur tag `v*`, build & push des images sur **GHCR** + `docker-compose.prod.yml`.
* **Docker (`D-09` à `D-11`)** :
  * `Dockerfile` multi-stage (JRE légère, utilisateur non-root) pour chaque service.
  * `docker-compose.yml` avec `healthchecks`, `depends_on` conditionnés, volumes nommés, réseaux séparés (`frontend`, `backend`, `data`).
  * **Jeu de données de démo au démarrage (`D-11`)** : 100 biens, 30 propriétaires, 80 locataires, 5 employés, 1 compte par rôle.
* **Observabilité (`D-12` à `D-14`)** :
  * **Prometheus + Grafana** dans Compose avec au moins 1 dashboard (req/s, latence, erreurs, taille des files JMS).
  * Logs structurés en **JSON** avec identifiant de corrélation du Gateway.

---

## 5. Collaboration avec les autres membres & Tests
* **Avec E1, E2, E3** : Tu leur fournis la config Keycloak, les règles de sécurité, les Dockerfiles/Compose et l'environnement `.env` prêt à lancer.
* **Tests obligatoires** : Test **`RM08Test`**, tests des accès refusés (`401`/`403` sans jeton, jeton expiré, mauvais rôle, accès à un bien d'un autre gestionnaire), validation du démarrage complet `docker compose up -d`, et relecture d'au moins **30 % des PR** de l'équipe.

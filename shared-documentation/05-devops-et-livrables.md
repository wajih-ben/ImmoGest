# DevOps, Observabilité, Livrables et Soutenance

## 1. Git et GitHub (`D-01` à `D-06`)

* **`D-01`** : Dépôt GitHub (monorepo), enseignant ajouté comme collaborateur dès la semaine 1.
* **`D-02`** : Branches `main` (protégée), `develop`, `feature/F-xx-description` et `fix/...`.
* **`D-03`** : Fusion uniquement par **Pull Request** (au moins 1 relecture approuvée par un autre membre + CI au vert). Aucun push direct sur `main`.
* **`D-04`** : Commits conventionnels (`feat:`, `fix:`, `test:`, `docs:`, `ci:`) référençant l'issue (ex. `#12`).
* **`D-05`** : Backlog dans GitHub Issues + tableau Kanban GitHub Projects (1 issue par fonctionnalité `F-xx`).
* **`D-06`** : Versions taguées : `v0.1.0` (S4), `v0.2.0` (S6), `v1.0.0` (rendu final) avec notes de version.

---

## 2. CI/CD (GitHub Actions)

* **Pipeline `ci.yml`** (à chaque Pull Request et push sur `develop`) :
  1. Compilation Maven de tous les modules ;
  2. Tests unitaires et d'intégration (Testcontainers) ;
  3. Rapport de couverture JaCoCo (échec si < 60 %) ;
  4. Analyse qualité **SonarCloud** (quality gate) ;
  5. Scan des dépendances (**OWASP Dependency-Check**) et des images (**Trivy**).
* **Pipeline `release.yml`** (`D-07`, `D-08` — déclenché sur tag `v*`) :
  * Construit chaque image Docker, la tague avec la version et le SHA du commit, puis la publie sur **GitHub Container Registry (GHCR)**.
  * Fournit un `docker-compose.prod.yml` qui utilise les images publiées sans rien reconstruire.

---

## 3. Docker & Jeu de données (`D-09` à `D-11`)

* **`D-09`** : 1 `Dockerfile` multi-stage par service (build Maven, puis image JRE légère, utilisateur non root).
* **`D-10`** : `docker-compose.yml` avec :
  * `healthchecks` et `depends_on` conditionnés sur la santé des services ;
  * volumes nommés pour les bases ;
  * réseaux séparés (`frontend`, `backend`, `data`).
  * **Condition critique** : doit démarrer sur une machine vierge avec `docker compose up -d` après copie de `.env.example` en `.env`.
* **`D-11`** : Jeu de données de démonstration chargé au démarrage : **100 biens, 30 propriétaires, 80 locataires, 5 employés, 1 compte par rôle**.

---

## 4. Observabilité (`D-12` à `D-14`)

* **`D-12`** : Points de santé et métriques sur chaque service (Spring Actuator ou MicroProfile Health / Metrics).
* **`D-13`** : **Prometheus** et **Grafana** dans Docker Compose, avec au moins 1 tableau de bord (requêtes/sec, latence, erreurs, taille des files JMS).
* **`D-14`** : Logs structurés en **JSON** avec identifiant de corrélation propagé par le Gateway.

---

## 5. Livrables finaux (tag `v1.0.0`) et Soutenance

* **Livrables** :
  1. Dépôt GitHub complet (code, Dockerfiles, `docker-compose.yml`, `.env.example`, workflows CI/CD).
  2. `README.md` complet (architecture, lancement, URLs, comptes de test par rôle, répartition des membres, badges CI).
  3. Documentation API : OpenAPI/Swagger par service, WSDL SOAP, collection Postman.
  4. Rapport technique PDF (15 à 25 pages) : contexte, UML (cas d'utilisation, classes, séquence pour `RM-01` et `RM-03`, déploiement), choix techniques, sécurité, DevOps, difficultés, déclaration d'usage d'IA, bilan individuel (1/2 page par membre).
  5. Vidéo de démonstration ≤ 5 min (lien dans le README).
  6. Images publiées sur GHCR.
* **Soutenance** : 40 min par groupe, note individuelle (`partie groupe /17 × coeff [0,5..1,2] + soutenance /3 + bonus`, plafonnée à 20) avec modification de code en direct.

---

## 6. Bonus possibles (jusqu'à +2 points)

* Déploiement Kubernetes (Minikube ou Kind) avec manifests ou chart Helm.
* Tracing distribué avec OpenTelemetry et Jaeger ou Zipkin.
* Logs centralisés avec Loki ou ELK.
* Déploiement automatique sur une VM cloud depuis GitHub Actions.
* *Idée d'ajout optionnel (non bloquant)* : assistant IA (ex. OpenAI) pour la rédaction d'annonces ou la pré-qualification d'incidents, tout en gardant les règles `RM-01` à `RM-08` 100 % fonctionnelles sans clé API.

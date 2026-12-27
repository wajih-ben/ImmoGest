# Captures d'ecran a faire — E4 (Securite & DevOps : `security-devops`)

Enregistre toutes tes captures directement dans ce dossier (`screen/E4/`).

---

## Screen 1 : `01-clerk-connexion-et-dashboard.png` — Auth Clerk & Roles JWT (S-01, S-03)
1. Ouvre `http://localhost:8080/immogest/connexion` et fais un screen du formulaire Clerk (`01a-page-connexion.png`).
2. Connecte-toi sur https://dashboard.clerk.com -> ton app **ImmoGest** -> **Sessions** (montrant `"role": "{{user.public_metadata.role}}"`) et **Users** (montrant le compte `ADMIN`).
3. Fais un screen (`01b-clerk-dashboard.png`).

---

## Screen 2 : `02-console-admin-et-audit.png` — Console Admin & Journal d'audit (F-33, F-34, RM-08)
1. Connecte-toi en tant que `ADMIN` sur `http://localhost:8080/immogest/admin/utilisateurs`.
2. Fais un screen de l'onglet **Utilisateurs** (`02a-admin-users.png`).
3. Clique sur l'onglet **Journal d'audit** (`?section=audit`) et fais un screen montrant les traces automatiques `RM-08` (`02b-admin-audit.png`).

---

## Screen 3 : `03-acces-refuse-403.png` — Preuve RBAC 403 Forbidden (S-06, S-07)
1. Connecte-toi avec un compte `LOCATAIRE` (ou non-admin).
2. Essaie d'ouvrir directement dans la barre d'adresse :
   ```text
   http://localhost:8080/immogest/admin/utilisateurs
   ```
3. Fais un screen de la page d'erreur **403 Acces refuse**.

---

## Screen 4 : `04-docker-compose-ps.png` — Conteneurs Docker (D-09, D-10)
1. Dans PowerShell (`D:\ImmoGest`), lance :
   ```powershell
   docker compose up -d
   docker compose ps
   ```
2. Attends que tous les conteneurs soient `Up` / `healthy`, puis fais un screen du terminal montrant `docker compose ps`.

---

## Screen 5 : `05-github-actions-ci.png` — Pipeline CI/CD GitHub Actions (D-06, D-07)
1. Ouvre ton depot sur GitHub -> onglet **Actions**.
2. Ouvre le dernier workflow **CI** au vert (et **Release** si deja ajoute).
3. Fais un screen montrant les etapes passees (build Maven, tests, JaCoCo >= 60 %).

---

## Screen 6 : `06-monitoring-grafana.png` — Observabilite Prometheus / Grafana (D-12, D-13)
1. Une fois Prometheus et Grafana ajoutes dans `docker-compose.yml`, ouvre Grafana dans ton navigateur (ex. `http://localhost:3000`).
2. Ouvre le tableau de bord ImmoGest (requetes/s, latence, erreurs, files JMS/RabbitMQ) et fais un screen.

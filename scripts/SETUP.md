# ImmoGest — guide de setup local (équipe)

## Prérequis

- **JDK 21** (minimum 17 pour compiler ; livraison ciblée Java 21)
- **Maven 3.9+** (ou wrapper via l'IDE)
- **Comptes cloud** : Neon (`immogest_core` + bases E3), MongoDB Atlas, Clerk, Resend (optionnel OpenAI)
- **RabbitMQ** local (127.0.0.1:5672 + management 15672) pour E3 et, plus tard, le pont JMS E1
- **DNS** fonctionnel vers Neon et MongoDB (éviter un resolver LAN qui bloque les SRV)

## Première installation

```powershell
git clone <repo>
cd ImmoGest
.\scripts\setup.ps1
```

Le script :

1. Détecte ou installe un JDK
2. Copie `.env.example` → `.env.local` si absent
3. Crée `data/uploads`, `data/run-all/logs`
4. Tente `bootstrap-rabbitmq.ps1` (exchange + files)
5. Lance `mvn clean package -DskipTests`

Complétez **`.env.local`** avec les vraies valeurs (jamais commitées).

## Premier compte `ADMIN` (sans dashboard Clerk)

Il suffit des secrets partagés par **E4** dans `.env.local` :

- `CLERK_SECRET_KEY` — crée le compte via l’API Backend Clerk
- `NEON_CORE_DB_*` — ligne `utilisateur` (avec `-ApplySql` et `psql`, ou SQL généré pour Neon)

```powershell
.\scripts\bootstrap-admin.ps1 -Email admin@votre.agence -GeneratePassword -ApplySql
# ou mot de passe choisi (souvent 15+ caracteres selon la politique Clerk) :
.\scripts\bootstrap-admin.ps1 -Email admin@votre.agence -Password "VotreMotDePasseLong15+" -ApplySql
```

Si l’e-mail existe déjà dans Clerk, le script se contente de forcer `public_metadata.role = ADMIN`.

Sans accès au console Neon : les scripts utilisent **`NEON_CORE_DB_URL` / `USER` / `PASSWORD`** dans `.env.local` :

```powershell
.\scripts\neon-apply-sql.ps1 -SqlFile .\data\bootstrap-admin-last.sql
```

(`bootstrap-admin.ps1 -ApplySql` appelle ce chemin automatiquement si `psql` est absent.)

Console F-33 : http://localhost:8080/immogest/admin/users

L’UI login charge **Clerk Core 3** (`@clerk/clerk-js@6` + `@clerk/ui@1` dans `web-interface/.../clerk-auth.js`). Un message « outdated version of Clerk » indique un WAR ancien : recompiler/redéployer `web-interface`.

## Variables essentielles

| Variable | Usage |
| :--- | :--- |
| `NEON_CORE_DB_URL` / `USER` / `PASSWORD` | WildFly → `ImmoGestDS` → `immogest_core` |
| `NEON_*_DB_URL` (maintenance, incident, rent) | Microservices E3 |
| `NEON_CORE_DB_USER` / `PASSWORD` | Partagés par les JDBC E3 dans `.env.example` |
| `CLERK_*` | JWT pour gateway, servlets E2, appels E1→E3 |
| `MONGODB_ATLAS_URI` | `notification-service` |
| `UPLOAD_STORAGE_DIR` | Chemin **absolu** conseillé vers `data/uploads` |
| `MAINTENANCE_SERVICE_BASE_URL` | JNDI WildFly (défaut `http://localhost:8081`) |
| `INCIDENT_SERVICE_BASE_URL` | défaut `http://localhost:8082` |
| `RENT_SERVICE_BASE_URL` | défaut `http://localhost:8083` |
| `API_GATEWAY_BASE_URL` | défaut `http://localhost:8091` |
| `BROKER_USER` / `BROKER_PASSWORD` | RabbitMQ |

Les ports par défaut sont dans `.env.example` (`GATEWAY_PORT=8091`, etc.).

## Démarrage

| Commande | Effet |
| :--- | :--- |
| `.\scripts\start-all.ps1 -All` | E1 WildFly :8080 + Eureka + Gateway :8091 + 5 services E3 + UI test :5500 |
| `.\scripts\start-wildfly.ps1` | E1 seul (compile WAR + `wildfly:run`) |
| `.\scripts\start-all.ps1 -Status` | Santé HTTP des composants |
| `.\scripts\start-all.ps1 -Stop` | Arrête les PID suivis |

WildFly applique [`web-interface/src/main/wildfly/setup.cli`](../web-interface/src/main/wildfly/setup.cli) : datasource Neon, topic JMS, bindings URL E3, et `integrated-jaspi=false` (obligatoire pour que `/accueil` fonctionne une fois connecté via Clerk).

**URL E1** : http://localhost:8080/immogest  
**Santé publique** : `GET /immogest/api/v1/referentiels/types-bien`

## E2 (interface web)

Les **JSP, servlets et filtres** sont dans `web-interface/` (membre **E2**). E1 fournit le jar `core-business` et l'API JAX-RS embarquée dans le même WAR `immogest.war`.

## Tests

```powershell
.\scripts\clean-build.ps1 -WithTests
mvn -pl core-business -am verify "-Dmaven.compiler.release=17"
```

Les tests Neon en lecture seule nécessitent `NEON_CORE_DB_*` dans l'environnement.

## Dépannage rapide

| Symptôme | Piste |
| :--- | :--- |
| E1 ne démarre pas JPA | `NEON_CORE_DB_*`, DNS, `immogest_core` existant |
| E3 `503` depuis E1 | Services E3 down ou JNDI URL incorrectes ; démarrer `start-all` |
| Listeners E3 RabbitMQ | `.\scripts\bootstrap-rabbitmq.ps1` |
| E3 `ARRETE` en 1–3 s, log `UnsupportedClassVersionError` / class 65.0 | Bytecode Java 21 lancé avec Java 17 : relancer **sans** `-SkipBuild`, ou installer JDK 21 (`.\scripts\setup.ps1`) |
| JWT / 403 sur E1 | Pont Clerk → principal WildFly (E4) pas encore validé |
| Upload documents | `UPLOAD_STORAGE_DIR` writable, hors webroot |
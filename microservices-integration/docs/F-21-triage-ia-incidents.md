# F-21 (Extension IA) : Triage & Pré-diagnostic IA des Incidents (`RM-05`)

## Objectif métier
Assister les locataires, gestionnaires et techniciens lors de la déclaration ou qualification d'un incident via un endpoint d'analyse sémantique côté serveur (`OPENAI_API_KEY` lu exclusivement côté serveur, avec repli déterministe hors ligne si la clé est absente ou OpenAI indisponible).

## Endpoint REST
- `POST /api/v1/incidents/triage`
  - Corps JSON : `{ "description": "...", "categorieOptionnelle": "..." }`
  - Réponse JSON (`200 OK`) :
    - `gravite` : `CRITIQUE` | `HAUTE` | `NORMALE`
    - `graviteRm05` : `GRAVE` (si `CRITIQUE`/`HAUTE` ou catégorie critique `RM-05` : `DEGAT_EAUX`, `FUITE_GAZ`, `PANNE_ELEC`) ou `NORMALE`
    - `categorie` : `FUITE_GAZ` | `DEGAT_EAUX` | `PANNE_ELEC` | `CHAUFFAGE` | `SERRURERIE` | `PLOMBERIE` | `AUTRE`
    - `rm05AlerteGrave` : booléen aligné sur `RM-05`
    - `consignesSecurite` : consignes immédiates en français
    - `preDiagnostic` : pré-diagnostic technique synthétique
    - `source` : `openai` ou `fallback`

## Contrôle d'accès (RBAC)
- Autorisés (`200 OK`) : `LOCATAIRE`, `GESTIONNAIRE`, `TECHNICIEN`, `ADMIN`
- Refusés (`403 Forbidden`) : `PROPRIETAIRE`, `COMPTABLE`, `AGENT_VISITE`
- Non authentifié : `401 Unauthorized`
- Description vide/manquante : `400 Bad Request`

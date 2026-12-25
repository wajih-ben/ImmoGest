# F-24 : Reversement mensuel aux proprietaires & calcul des honoraires agence

## Objectif metier
Calculer et preparer les reversements mensuels dus aux proprietaires apres encaissement des loyers, en deduisant les honoraires de gestion de l'agence (`tauxHonoraires`), puis valider le versement (`VERSE`).

## Regles metier
- `honorairesAgence = montantBrut * tauxHonoraires / 100` (arrondi a 2 decimales, `8 %` par defaut si non fourni).
- `montantNet = montantBrut - honorairesAgence`.
- Validations : `montantBrut > 0`, `tauxHonoraires` dans `[0, 100]`, `mois` dans `[1, 12]`.
- Idempotence : un seul reversement par `(proprietaireId, bienId, mois, annee)`.
- Versement (`PATCH /reversements/{id}/verser`) : passage de `PREPARE` a `VERSE` avec `dateReversement = LocalDate.now()` et publication de `ReversementEffectue` sur `immogest.events.topic`. Impossible de verser un dossier deja `VERSE`.

## Endpoints REST
- `POST /api/v1/rents/reversements` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`)
- `PATCH /api/v1/rents/reversements/{id}/verser` (`ADMIN`, `COMPTABLE`)
- `GET /api/v1/rents/reversements?proprietaireId={id}` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`, `PROPRIETAIRE`)

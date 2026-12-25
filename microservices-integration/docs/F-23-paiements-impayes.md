# F-23 : Enregistrement des paiements, calcul du solde & gestion des impayes

## Objectif metier
Gerer le recouvrement des appels de loyer emis dans `rent-service` (`immogest_rent`) :
1. Enregistrer les paiements (`ESPECES`, `CARTE`, `VIREMENT`) et calculer dynamiquement le solde restant du.
2. Passer automatiquement l'appel en `PARTIEL` ou `PAYE` (avec generation d'une reference de quittance PDF) et publier `PaiementRecu`.
3. Detecter les loyers impayes apres depassement de `date_echeance`, ouvrir un `dossier_impaye`, activer `RM-06` (`procedure_recouvrement = true` si `> 2` mois impayes sur le meme bail) et declencher la declaration SOAP `RM-03`.

## Regles metier
- `montant > 0` et `modePaiement` dans `{ESPECES, CARTE, VIREMENT}`.
- Refus (`422 BusinessException`) si l'appel est deja `PAYE` ou si `totalPaye + montant > montantTotal`.
- Si `newTotal == montantTotal` : `appel.statut = PAYE`, `refQuittancePdf` renseignee, publication `PaiementRecu`.
- Si `0 < newTotal < montantTotal` : `appel.statut = PARTIEL`.
- Detection impayes : tout appel `EMIS` ou `PARTIEL` avec `dateEcheance < dateReference` passe en `IMPAYE` et cree un `dossier_impaye` unique (`appel_loyer_id` UNIQUE).
- `RM-06` : si le bail cumule plus de 2 dossiers impayes (`> 2`), `procedure_recouvrement = true` et `statut_garantie = RECOUVREMENT`.

## Endpoints REST
- `POST /api/v1/rents/paiements` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`, `LOCATAIRE`)
- `GET /api/v1/rents/appels/{id}/solde` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`, `PROPRIETAIRE`, `LOCATAIRE`)
- `POST /api/v1/rents/impayes/detecter` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`)
- `POST /api/v1/rents/impayes/{id}/garantie` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`)
- `GET /api/v1/rents/impayes?bailId={id}` (`ADMIN`, `GESTIONNAIRE`, `COMPTABLE`, `PROPRIETAIRE`)

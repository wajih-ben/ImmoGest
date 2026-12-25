# RM-03 : Declaration des impayes au service SOAP Garantie Loyers

## Objectif metier
Lorsqu'un appel de loyer passe en `IMPAYE`, `rent-service` interroge le simulateur externe SOAP `garantie-soap-service` (port `8085`, `/ws`) via Spring Web Services protege par **Resilience4j** (Circuit Breaker + Retry).

## Regles de decision
- **SOAP accepte** -> `statut_garantie = COUVERT`, `montant_couvert` et `plafond_annuel_restant` enregistres.
- **SOAP refuse** (plafond annuel depasse ou dossier non eligible) -> `statut_garantie = REFUSE`, `montant_couvert = 0`.
- **SOAP indisponible / timeout / panne** -> Fallback Resilience4j sans erreur bloquante : `statut_garantie = EN_ATTENTE_GARANTIE`, `nb_tentatives_soap` incremente pour reprise ulterieure.
- Si `RM-06` est actif (`> 2` mois impayes sur le bail) -> `procedure_recouvrement = true`, `statut_garantie = RECOUVREMENT`.

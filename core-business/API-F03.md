# F-03 — Historique d'un bien

`PropertyHistoryService.coreHistory(bienId)` renvoie les événements détenus par `immogest_core` : début des baux et dates des états des lieux, triés par date décroissante. Il exige le rôle serveur `GESTIONNAIRE` et l'appartenance du bien au portefeuille direct. Le DTO n'expose aucune entité JPA ni donnée de candidat.

L'historique F-03 demandé comprend aussi les loyers, incidents et travaux. Ces données appartiennent aux bases et services E3. E1 ne lit pas directement leurs tables ; l'agrégation complète attend leurs endpoints, autorisations et contrats de pagination. L'absence de ces contrats signifie que `coreHistory` est un sous-ensemble explicite de F-03.

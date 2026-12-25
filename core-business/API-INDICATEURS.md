# E1-11 — Indicateurs du tableau de bord E2

`DashboardIndicatorsService.forCurrentManager()` est un EJB `@Asynchronous` réservé au rôle serveur `GESTIONNAIRE`. Il renvoie un `Future<DashboardIndicatorsDto>` ; E2 peut attendre ce résultat hors du thread de rendu ou afficher un état de chargement. Les requêtes comptent uniquement les données des biens du portefeuille direct du gestionnaire authentifié.

Le DTO contient les nombres de biens `DISPONIBLE`, `RESERVE` et `LOUE`, les visites `PLANIFIEE` ou `CONFIRMEE` commençant aujourd'hui selon la date locale du serveur, les candidatures `SOUMISE` ou `FORCEE` à examiner, les baux `ACTIF`, et l'heure locale du calcul. Aucune entité JPA ni donnée personnelle n'est retournée. Les incidents et loyers E3 ne sont pas inclus dans ces compteurs.

`GET /api/v1/indicateurs` expose le même calcul de façon synchrone aux clients REST autorisés. `DashboardIndicatorsService.snapshot()` réutilise la logique de `forCurrentManager()` ; les deux méthodes vérifient le rôle `GESTIONNAIRE` et l'identité du gestionnaire côté serveur. La méthode asynchrone reste disponible pour les appels EJB d'E2.

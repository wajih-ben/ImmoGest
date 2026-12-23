# F-09 / RM-07 — Attribution initiale et liste d'attente

`PropertyAssignmentService.assign(bienId, candidatureId, expectedVersion)` est un EJB `GESTIONNAIRE` en transaction JTA `REQUIRED`. Il exige le portefeuille direct du gestionnaire connecté et le numéro `bien.version` vu par E2. Il renvoie `AssignmentDto` sans entité JPA.

La méthode verrouille la ligne `bien` en `PESSIMISTIC_WRITE`, contrôle sa version puis exige le statut `DISPONIBLE`. La candidature choisie doit appartenir à ce bien et avoir le statut `SOUMISE`, `FORCEE` ou `LISTE_ATTENTE`. Le candidat ne doit pas être bloqué pour impayés ; une candidature non forcée est de nouveau contrôlée par la règle de solvabilité avec le loyer actuel.

Dans la même transaction, la candidature choisie passe à `RETENUE`, reçoit `date_proposition` et une limite de signature de **72 h**. Le bien passe à `RESERVE`. Les autres candidatures soumises, forcées ou déjà en attente passent à `LISTE_ATTENTE`, avec des rangs continus. Les rangs existants sont conservés avant les nouvelles candidatures. Le verrou de la ligne `bien` sérialise deux attributions concurrentes ; le deuxième appel trouve le bien réservé ou une version périmée et échoue clairement.

Cette étape couvre l'attribution initiale. Le timer d'expiration et la proposition automatique au suivant avec **48 h** sont décrits dans [`API-RM01.md`](API-RM01.md). Les événements JMS et le test concurrent à deux transactions/navigateurs restent à réaliser avec E2/E3. Le contrôle des diagnostics obligatoires `RM-04` dépend du contrat E3 et doit être ajouté avant d'exposer l'attribution dans un parcours de location complet. La délégation de portefeuille dépend d'E4. Aucun test d'écriture n'a été exécuté sur Neon de production.

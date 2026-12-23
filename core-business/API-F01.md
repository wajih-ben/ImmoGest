# F-01 — Contrat EJB de gestion des biens

Le service E1 `BienManagementService` expose `create(BienCreateRequest)`, `update(id, BienUpdateRequest)` et `archive(id, expectedVersion)` aux écrans E2. Il utilise des DTO en entrée ; aucune entité JPA ne doit sortir vers la couche web.

Ces commandes sont réservées au rôle serveur `GESTIONNAIRE` (`@RolesAllowed`). Le service résout le principal connecté via `utilisateur.keycloak_id`, puis `utilisateur.login`, et exige un profil actif de gestionnaire. E4 doit confirmer que l'un de ces identifiants est fourni par Jakarta Security. Un nouveau bien est automatiquement attribué à ce gestionnaire ; E2 ne fournit pas de `gestionnaire_id`.

Pour `update` et `archive`, le service exige que le bien appartienne au portefeuille direct du gestionnaire, que son statut soit `DISPONIBLE` et que la version envoyée corresponde à `bien.version`. L'accès à un portefeuille délégué reste refusé tant que E4 n'a pas fourni le contrat de délégation. Cette décision évite d'autoriser un accès sur la seule base d'un identifiant reçu du navigateur.

La création choisit l'un des sous-types SQL `APPARTEMENT`, `MAISON` ou `LOCAL`, valide les champs communs, associe un propriétaire existant et vérifie que le mandat éventuel appartient à ce propriétaire. Elle persiste avec `bien.statut = DISPONIBLE`. L'unicité de `reference` est précontrôlée ; la contrainte unique de la base reste l'arbitre en cas de création concurrente. La modification ne change ni le type, ni le propriétaire, ni le mandat, ni le gestionnaire. L'archivage change le statut et ne supprime pas la ligne.

L'application de `RM-04` au moment d'une attribution ou d'un bail doit encore vérifier les diagnostics obligatoires avec E3. La gestion des documents (`F-04`) et la délégation (`F-35`, E4) restent des contrats distincts.

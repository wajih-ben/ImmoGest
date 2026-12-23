# F-05 — Contrat de recherche des biens disponibles

Endpoint E1 : `GET /api/v1/biens` (application Jakarta EE). Il ne retourne que les biens dont `bien.statut = DISPONIBLE` et n'expose aucune entité JPA.

| Paramètre | Type | Comportement |
| :--- | :--- | :--- |
| `ville`, `quartier` | Texte | Correspondance exacte, sans tenir compte de la casse |
| `type` | Texte | Code de `type_bien.code`, sans tenir compte de la casse |
| `surfaceMin`, `surfaceMax` | Décimal | Bornes inclusives sur `bien.surface` |
| `loyerMin`, `loyerMax` | Décimal | Bornes inclusives sur `bien.loyer_base` |
| `page` | Entier | Index de page à partir de 0 ; défaut `0` |
| `pageSize` | Entier | Taille de page de 1 à 100 ; défaut `20` |

Les résultats sont triés par `bien.id` croissant. La réponse JSON contient `items`, `total`, `page` et `pageSize`. Chaque item contient `id`, `reference`, `typeCode`, `ville`, `quartier`, `surface`, `nbPieces`, `loyerBase` et `charges`. Aucun identifiant de propriétaire, de gestionnaire, de mandat ou document n'est renvoyé. Les filtres mal formés retournent HTTP 400 avec `{ "message": "Invalid property search filters" }`.

E2 peut utiliser ce DTO pour la recherche publique. Les vues de gestion et les biens réservés ou loués nécessitent un autre service avec contrôle du portefeuille. Le Gateway et sa limitation de débit relèvent de E3/E4.

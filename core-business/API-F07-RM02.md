# F-07 / F-12 / RM-02 — Candidature et solvabilité

`ApplicationDraftService` est un EJB `@Stateful` réservé au rôle serveur `LOCATAIRE`. E2 conserve sa référence pour le parcours en plusieurs étapes. Le candidat doit être lié à un `utilisateur` actif par `candidat.utilisateur_id` ; l'EJB retrouve ce compte par l'identifiant Keycloak ou le login du principal. Il n'accepte pas d'ID de candidat fourni par le navigateur.

1. `start(bienId, householdIncome)` crée une ligne `candidature` en statut `BROUILLON` pour un bien `DISPONIBLE`. Le revenu est obligatoire dès cette étape, car `revenus_foyer` est `NOT NULL` dans le SQL existant. Un verrou sur `candidat` et une recherche d'application active empêchent deux brouillons actifs créés simultanément par ce service pour le même bien et candidat.
2. `setGuarantor(hasGuarantor, name, income)` enregistre ou retire les coordonnées du garant sur le brouillon.
3. `submit()` vérifie de nouveau le blocage pour impayés et applique `SolvencyPolicy`. Si `loyer_base` dépasse strictement **33 %** des revenus du foyer sans garant, le statut devient `BLOQUEE_SOLVABILITE`; sinon il devient `SOUMISE`.

Chaque étape utilise une transaction JTA `REQUIRED` et laisse le brouillon persisté dans la base entre les appels. `close()` termine l'instance EJB ; il ne supprime pas le brouillon. Les montants sont des `BigDecimal` et le seuil est calculé sans arrondi.

`ApplicationOverrideService.force(candidatureId, justification)` permet à un `GESTIONNAIRE` actif de forcer une candidature `BLOQUEE_SOLVABILITE` pour un bien `DISPONIBLE` de son portefeuille direct. Le service verrouille le bien puis la candidature. Il refuse un candidat bloqué pour impayés et une candidature dont la solvabilité ne nécessite plus de forçage. La justification non vide de 2 000 caractères au plus est contrôlée par la contrainte Bean Validation `@OverrideReason` et à l'intérieur de l'EJB. Le statut passe à `FORCEE`, la justification est persistée, puis l'événement contractuel `CandidatureForcee` est publié avec `candidatureId`, `bienId`, `proprietaireId`, `gestionnaireId` et `justification`.

Le producteur cherche `java:/jms/topic/ImmoGestEvents` ; sa liaison au topic RabbitMQ `immogest.events.topic` et l'acheminement vers le propriétaire doivent être validés au déploiement. Il reste à raccorder les écrans E2 et l'audit E4 (`RM-08`). Le schéma existant n'a aucune table pour les pièces de candidature ; ce passage ne les stocke pas. Aucun test d'écriture n'a été exécuté sur Neon de production.

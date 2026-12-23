# F-02 — Création d'un propriétaire et de son premier mandat

Le service E1 `OwnerMandateService.createOwnerWithMandate(OwnerMandateCreateRequest)` est réservé au rôle serveur `GESTIONNAIRE`. Il crée `proprietaire` puis `mandat_gestion` dans la même transaction JTA (`REQUIRED`) et retourne leurs IDs. Le DTO contient les coordonnées du nouveau propriétaire, la référence du mandat, le taux d'honoraires et ses dates. Aucun mot de passe n'est géré dans le cœur ; `proprietaire.utilisateur_id` reste facultatif jusqu'au rattachement Keycloak avec E4.

Le service valide les champs obligatoires, les longueurs correspondant au SQL, le format de l'e-mail, un taux de 0 à 100 avec deux décimales au plus, et `date_fin >= date_debut`. L'e-mail est normalisé en minuscules. Les contraintes uniques de la base protègent `proprietaire.email` et `mandat_gestion.reference` en cas d'appels concurrents.

Cette première opération ne permet pas de modifier un propriétaire existant. Le schéma ne comporte pas de `created_by` ou de relation directe entre propriétaire et gestionnaire ; une autorisation de modification fiable doit passer par les biens du portefeuille et le contrat de délégation E4. E2 peut utiliser cette opération pour le formulaire de création initiale, puis associer les IDs retournés à la création d'un bien F-01.

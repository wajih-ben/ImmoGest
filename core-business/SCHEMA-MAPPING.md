# E1 — Mapping JPA de `immogest_core`

Source de vérité : [`security-devops/db/01-immogest-core.sql`](../security-devops/db/01-immogest-core.sql). Ce document prépare E1-01. Il décrit le mapping prévu par le script ; il ne demande aucune création ou modification SQL. Neon contient les 22 tables du cœur dans la base `immogest_core`. La base par défaut `neondb` est vide. Un test Hibernate `validate` a confirmé les entités E1 contre `immogest_core`, sans modifier le schéma.

## Vérification de Neon (23 décembre 2026)

Une lecture des métadonnées PostgreSQL des quatre bases métier a comparé les scripts du dépôt avec les tables, colonnes, types, nullabilité, présence de valeurs par défaut, clés étrangères, contraintes uniques, contraintes `CHECK` et colonnes des index nommés. Aucun écart n'a été trouvé : `immogest_core` (22 tables, 175 colonnes), `immogest_maintenance` (5 tables, 41 colonnes), `immogest_incident` (2 tables, 20 colonnes) et `immogest_rent` (4 tables, 37 colonnes). Le trigger d'audit du cœur intercepte bien `UPDATE` et `DELETE` et appelle une fonction qui lève une exception. Cette vérification ne porte pas sur MongoDB Atlas, les données des tables ou le déploiement WildFly.

## Conventions de mapping

- Package racine : `com.immogest.core.entity`. Les classes Java utilisent les noms ci-dessous ; `@Table` et `@Column` gardent les noms SQL exacts.
- Les clés `BIGSERIAL` sont des `Long` avec `@GeneratedValue(strategy = GenerationType.IDENTITY)`. Les clés des sous-types de `Bien` sont partagées avec `bien.id` via `@PrimaryKeyJoinColumn(name = "id")`.
- Les montants `NUMERIC` utilisent `BigDecimal`, les `DATE` utilisent `LocalDate`, les `TIMESTAMP` utilisent `LocalDateTime`, les compteurs/versions `INT` utilisent `Integer`, et les indicateurs `BOOLEAN` utilisent `boolean` ou `Boolean` selon la nullabilité.
- `Bien` utilise `@Inheritance(strategy = InheritanceType.JOINED)` et `@DiscriminatorColumn(name = "type_discriminant")`. Les valeurs sont `APPARTEMENT`, `MAISON` et `LOCAL`, conformément au script.
- `Adresse` est un `@Embeddable` dans `Bien` : `rue`, `ville`, `quartier`, `code_postal`. Ce n'est pas une table.
- `Bien`, `Candidature` et `Bail` mappent leur colonne `version` avec `@Version`. Les valeurs par défaut et `created_at` sont fournies par la base ; le mapping ne doit pas contredire ces valeurs.
- Les codes de statut stockés en `VARCHAR` doivent être mappés avec `EnumType.STRING` seulement si toutes les valeurs SQL prévues sont représentées. Les rôles Keycloak restent ceux du référentiel commun.
- `persistence.xml` conserve `jakarta.persistence.schema-generation.database.action=none`. Aucun `hbm2ddl` de création ou mise à jour.

## Inventaire des 22 tables

| Table SQL | Entité proposée | Périmètre | Relations à mapper |
| :--- | :--- | :--- | :--- |
| `agence` | `Agence` | E4, utilisée par E1 | `utilisateur.agence_id` |
| `utilisateur` | `Utilisateur` | E4, utilisée par E1 | `agence_id` → `Agence` ; `keycloak_id` est l'identifiant externe |
| `delegation_portefeuille` | `DelegationPortefeuille` | E4 | `gestionnaire_source_id` et `gestionnaire_cible_id` → `Utilisateur` |
| `proprietaire` | `Proprietaire` | E1 | `utilisateur_id` → `Utilisateur` (unique, facultatif) |
| `mandat_gestion` | `MandatGestion` | E1 | `proprietaire_id` → `Proprietaire` |
| `type_bien` | `TypeBien` | E1 | Référencé par `bien.type_bien_id` |
| `residence` | `Residence` | E1, utilisée par E2 | Référencée par `bien.residence_id` et `message_residence.residence_id` |
| `bien` | `Bien` | E1 | `type_bien_id`, `proprietaire_id`, `mandat_id`, `gestionnaire_id`, `residence_id` ; adresse embarquée |
| `appartement` | `Appartement` | E1 | Sous-type de `Bien`, clé `id` partagée |
| `maison` | `Maison` | E1 | Sous-type de `Bien`, clé `id` partagée |
| `local_commercial` | `LocalCommercial` | E1 | Sous-type de `Bien`, clé `id` partagée |
| `document_bien` | `DocumentBien` | E1 | `bien_id` → `Bien` ; `date_expiration` pour les diagnostics |
| `candidat` | `Candidat` | E1 | `utilisateur_id` → `Utilisateur` (unique, facultatif) ; `bloque_impayes` pour RM-06 |
| `visite` | `Visite` | E1 | `bien_id` → `Bien`, `agent_id` → `Utilisateur`, `candidat_id` → `Candidat` |
| `candidature` | `Candidature` | E1 | `bien_id` → `Bien`, `candidat_id` → `Candidat` ; `date_limite_signature` pour RM-01 |
| `bail` | `Bail` | E1 | `bien_id` → `Bien`, `locataire_id` → `Candidat`, `candidature_id` → `Candidature` (unique, facultatif) |
| `etat_des_lieux` | `EtatDesLieux` | E1 | `bail_id` → `Bail` |
| `ligne_etat_lieux` | `LigneEtatLieux` | E1 | `etat_des_lieux_id` → `EtatDesLieux` |
| `message_residence` | `MessageResidence` | E2 | `residence_id` → `Residence`, `auteur_id` → `Utilisateur` |
| `accuse_lecture` | `AccuseLecture` | E2 | `message_residence_id` → `MessageResidence`, `utilisateur_id` → `Utilisateur` ; couple unique |
| `message_chat` | `MessageChat` | E2 | `bail_id` → `Bail`, `expediteur_id` → `Utilisateur` |
| `journal_audit` | `JournalAudit` | E4 | `entite_id` est un ID logique, sans clé étrangère ; insertion seule |

Le noyau métier E1 contient déjà 15 entités possibles, de `Proprietaire` à `LigneEtatLieux` dans le tableau. `Utilisateur` et `Agence` peuvent être partagés avec E4 ; E2 et E4 restent responsables de leur comportement métier respectif. Toute relation JPA bidirectionnelle ajoutée doit utiliser les clés étrangères présentes, sans supposer de table de jointure.

## Règles à garantir dans le code

- `RM-07` : `bien.version` existe, mais aucune contrainte SQL ne garantit une seule attribution active. L'attribution doit verrouiller et relire le bien dans la même transaction avant de changer son statut et la candidature retenue.
- `RM-01` : l'offre est représentée par `candidature.statut`, `rang_attente`, `date_proposition` et `date_limite_signature`. Il n'existe pas de table `offre_location`.
- `RM-02` : les revenus, le garant et la justification de forçage sont dans `candidature`. La validation des 33 % appartient au service métier.
- `RM-06` : le blocage de candidature utilise `candidat.bloque_impayes` ; la dernière révision et l'indice sont dans `bail`. Les conflits et le plafond de 10 visites/jour sont vérifiés avant insertion.
- `RM-04` : un diagnostic est un `document_bien` de catégorie `DIAGNOSTIC`, avec `date_expiration`. Le blocage de mise en location doit consulter ces données et le signal reçu de E3.
- L'unicité d'un état des lieux d'entrée et de sortie par bail n'a pas de contrainte SQL dans ce script. La vérifier dans le service et dans les tests.

## Écarts à traiter avec l'équipe

Le schéma ne contient pas de table pour les pièces de candidature, de relation `N-N`, d'historique des révisions, ni de tables `outbox`/`inbox`. Ces éléments apparaissent dans d'autres documents. E1 ne crée pas de schéma supplémentaire : il faut définir avec E2/E3/E4 ce qui est réalisable avec les tables actuelles et consigner les limites restantes avant de promettre ces fonctions.

## Ordre d'implémentation après validation du mapping

1. `Utilisateur`, `Proprietaire`, `MandatGestion`, `TypeBien`, `Residence`, `Adresse`, `Bien` et ses trois sous-types.
2. `DocumentBien`, `Candidat`, `Visite`, `Candidature`.
3. `Bail`, `EtatDesLieux`, `LigneEtatLieux`.
4. Services EJB, DTO, API, événements et tests par fonctionnalité.

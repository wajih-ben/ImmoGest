# Contexte de travail E1 — ImmoGest

Ce fichier résume l'avancement technique E1 pour reprendre le travail sans relire tout l'historique. La checklist détaillée est dans `TACHES-E1.md` (fichier local ignoré par Git) ; les contrats suivis par Git sont les fichiers `API-*.md` de ce dossier.

## Périmètre et décision sur les bases

- E1 développe `core-business/` : JPA, EJB, règles métier, DTO, JAX-RS et JMS côté cœur. E2 développe l'UI (Servlets/JSP) ; E3 fournit les services et contrats d'événements ; E4 fournit l'authentification, la délégation et l'audit.
- Les scripts `security-devops/db/01-immogest-core.sql` à `04-immogest-rent.sql` sont la référence. **Ne créer ni modifier SQL, table, colonne ou migration pour E1.** `persistence.xml` garde la génération de schéma désactivée.
- Neon possède `immogest_core` (22 tables), `immogest_maintenance` (5), `immogest_incident` (2) et `immogest_rent` (4). Le `neondb` par défaut est vide. La comparaison en lecture seule des schémas vivants avec les scripts n'a trouvé aucun écart ; voir `SCHEMA-MAPPING.md`.
- `.env.local` contient localement `NEON_CORE_DB_URL`, `NEON_CORE_DB_USER` et `NEON_CORE_DB_PASSWORD` et reste ignoré par Git. Ne copier ni afficher les secrets dans les documents ou les sorties de commande. Aucun test d'écriture n'a été lancé sur Neon de production.

## Code réalisé

| Bloc | État actuel | Contrat |
| :--- | :--- | :--- |
| Socle JPA | 17 entités E1 et `Adresse`, mapping validé contre `immogest_core` | `SCHEMA-MAPPING.md` |
| F-01 | Création, modification et archivage des biens avec contrôle du gestionnaire et du portefeuille direct | `API-F01.md` |
| F-02 | Création atomique d'un nouveau propriétaire et de son premier mandat | `API-F02.md` |
| F-03 | Historique local des débuts de baux et états des lieux, trié et autorisé par portefeuille ; agrégation E3 encore absente | `API-F03.md` |
| F-04 | Upload PDF/JPEG/PNG de 10 Mo max, liste des métadonnées `document_bien`, nettoyage à l'annulation JTA | `API-F04.md` |
| F-05 | Recherche Criteria paginée, DTO et `GET /api/v1/biens` | `API-F05.md` |
| F-06 / F-08 / RM-06 | Création, déplacement, annulation et compte rendu des visites avec verrous agent puis bien, conflit horaire et plafond de 10 visites/jour incluant les visites terminées ; plannings agent et bien | `API-F06-F08.md` |
| F-07 / F-12 / RM-02 | Brouillon `@Stateful` persisté, garant, règle de solvabilité à 33 %, blocage des impayés | `API-F07-RM02.md` |
| F-09 / RM-07 | Attribution initiale sous verrou du bien, version optimiste, réservation 72 h et rangs de liste d'attente | `API-F09-RM07.md` |
| RM-01 | Balayage EJB des offres expirées et réattribution du suivant sous 48 h, état conservé en base | `API-RM01.md` |
| F-11 | Création d'un bail `EN_ATTENTE_SIGNATURE` à partir d'une offre encore valide ; fermeture du brouillon si l'offre expire | `API-F11.md` |
| RM-06 loyer | Plafond de révision en pourcentage fixé dans le bail ; révision au plus une fois par période glissante d'un an | `API-RM06-RENT.md` |
| F-13 | Création, lecture et modification d'états des lieux entrée/sortie avec lignes par pièce ; contrôle du portefeuille et de `bail.version` | `API-F13.md` |
| F-14 | PDF privés de synthèse pour bail actif et état des lieux, avec nettoyage du fichier en cas d'annulation JTA | `API-F14.md` |
| F-04 / F-14 | Téléchargement privé des documents et PDF avec contrôle du portefeuille et confinement du chemin de stockage | `API-DOWNLOAD.md` |

Tous ces blocs restent partiels au sens de la livraison complète : les contrats de chaque fichier précisent les dépendances E2/E3/E4 et les cas non encore implémentés. Les services E1 exposent des DTO ; aucune entité JPA ne doit être renvoyée au navigateur.

## Contrat à trancher

L'utilisateur a confirmé que `bail.indice_revision` est un plafond en pourcentage fixé par un gestionnaire autorisé. Le calcul E1 est documenté dans `API-RM06-RENT.md`. Le format des événements JMS et le contrat de l'échéancier `rent-service` ne sont pas encore convenus avec E3 ; les points précis à trancher sont dans `E1-E3-CONTRACTS-TO-AGREE.md` (proposition, non validée).

## Vérification actuelle

- `mvn -pl core-business -am clean verify '-Dmaven.compiler.release=17' -q` : **74 tests, 0 échec, 2 ignorés** dans cet environnement (tests Neon en lecture seule ignorés sans variables `NEON_CORE_DB_*`). Rapport JaCoCo : **73,06 % d'instructions** couvertes.
- `mvn -pl web-interface -am package '-Dmaven.compiler.release=17' '-DskipTests' -q` : WAR empaqueté après ces ajouts.
- Le POM vise Java 21. Le Maven local utilise JDK 17 ; le paramètre `-Dmaven.compiler.release=17` sert uniquement à vérifier dans cet environnement. Revalider avec Java 21 avant livraison.

## Suite prioritaire pour E1

1. Convenir avec E3 du format et de l'acheminement des événements, de la reprise sans outbox/inbox SQL, des endpoints loyers et de l'agrégation F-03. Raccorder ensuite attribution/expiration, forçage RM-02, signature/révision de bail, impayés, rappels F-10 et diagnostics RM-04.
2. Convenir avec E4 de la délégation de portefeuille, des droits de modification d'un propriétaire/mandat partagé entre gestionnaires et de l'audit RM-08. F-02 ne permet actuellement que la création.
3. Finaliser le modèle juridique et les polices Unicode des PDF F-14, puis les modifications de créneau de visite si le contrat produit les exige.
4. Tester les écritures et la concurrence sur une **base de test isolée**, démarrer WildFly avec la datasource, revalider avec Java 21 et finaliser les PR/CI. Ne pas utiliser Neon de production pour ces essais.

Le prochain intervenant doit lire `.agents/skills/immogest-architecture/SKILL.md` avant d'écrire du code et consulter le contrat `API-*.md` du bloc concerné.

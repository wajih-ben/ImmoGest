# Contexte de travail E1 — ImmoGest

Ce fichier résume l'avancement technique E1 pour reprendre le travail sans relire tout l'historique. La checklist détaillée est dans `TACHES-E1.md` (fichier local ignoré par Git) ; les contrats suivis par Git sont les fichiers `API-*.md` de ce dossier. Le catalogue des routes HTTP et des DTO pour E2 est dans [`E2-API-GUIDE.md`](E2-API-GUIDE.md).

## Périmètre et décision sur les bases

- E1 développe `core-business/` : JPA, EJB, règles métier, DTO, JAX-RS et JMS côté cœur. E2 développe l'UI (Servlets/JSP) ; E3 fournit les services et contrats d'événements ; E4 fournit l'authentification, la délégation et l'audit.
- Les scripts `security-devops/db/01-immogest-core.sql` à `04-immogest-rent.sql` sont la référence. **Ne créer ni modifier SQL, table, colonne ou migration pour E1.** `persistence.xml` garde la génération de schéma désactivée.
- Neon possède `immogest_core` (22 tables), `immogest_maintenance` (5), `immogest_incident` (2) et `immogest_rent` (4). Le `neondb` par défaut est vide. La comparaison en lecture seule des schémas vivants avec les scripts n'a trouvé aucun écart ; voir `SCHEMA-MAPPING.md`.
- `.env.local` contient localement `NEON_CORE_DB_URL`, `NEON_CORE_DB_USER` et `NEON_CORE_DB_PASSWORD` et reste ignoré par Git. Ne copier ni afficher les secrets dans les documents ou les sorties de commande. Aucun test d'écriture n'a été lancé sur Neon de production.

## Code réalisé

| Bloc | État actuel | Contrat |
| :--- | :--- | :--- |
| Socle JPA | 17 entités E1 et `Adresse`, mapping validé contre `immogest_core` | `SCHEMA-MAPPING.md` |
| F-01 | Création, lecture, modification et archivage des biens avec contrôle du gestionnaire et du portefeuille direct ; commandes JAX-RS | `API-F01.md` |
| F-02 | Création atomique d'un propriétaire, de son premier mandat et de son premier bien ; liste paginée des propriétaires, ajout et liste des mandats, lecture et modification si tous les biens sont dans le portefeuille direct | `API-F02.md` |
| F-03 | Historique local et agrégation des interventions, incidents et loyers E3, avec `GET /api/v1/biens/{bienId}/historique` ; déploiement E3 à valider | `API-F03.md` |
| F-04 | Upload PDF/JPEG/PNG de 10 Mo max, liste des métadonnées `document_bien`, nettoyage à l'annulation JTA | `API-F04.md` |
| F-05 | Recherche Criteria paginée, DTO et `GET /api/v1/biens` | `API-F05.md` |
| F-06 / F-08 / RM-06 | Création, replanification, annulation et compte rendu des visites avec verrous agent puis bien, conflit horaire et plafond de 10 visites/jour incluant les visites terminées ; plannings agent et bien | `API-F06-F08.md` |
| F-07 / F-12 / RM-02 | Brouillon `@Stateful` persisté, garant, règle de solvabilité à 33 %, blocage des impayés et forçage motivé par un gestionnaire | `API-F07-RM02.md` |
| F-09 / RM-07 | Attribution initiale sous verrou du bien, version optimiste, réservation 72 h, rangs de liste d'attente et événement `OffreAttribuee` | `API-F09-RM07.md` |
| RM-01 | Balayage EJB des offres expirées, réattribution du suivant sous 48 h et événements `OffreExpiree` / `OffreAttribuee` | `API-RM01.md` |
| F-11 | Brouillon `EN_ATTENTE_SIGNATURE` ; activation bloquée tant que la preuve vérifiée de signature du locataire n'est pas raccordée, puis flux de contrôle diagnostic et échéancier idempotent | `API-F11.md` |
| F-11 fin de bail | Clôture d'un bail actif sous verrou, libération du bien et événement `BailTermine` ; consommation E3 à raccorder | `API-F11.md` |
| RM-06 loyer | Plafond de révision en pourcentage fixé dans le bail ; révision au plus une fois par période glissante d'un an et événement `LoyerRevise` | `API-RM06-RENT.md` |
| F-13 | Création, lecture et modification d'états des lieux entrée/sortie avec lignes par pièce ; contrôle du portefeuille et de `bail.version` | `API-F13.md` |
| F-14 | PDF privés de synthèse avec Noto Sans embarquée et nettoyage du fichier en cas d'annulation JTA ; texte juridique et composition arabe à finaliser | `API-F14.md` |
| F-04 / F-14 | Téléchargement privé des documents et PDF avec contrôle du portefeuille et confinement du chemin de stockage | `API-DOWNLOAD.md` |
| F-10 | Balayage horaire J-1 et rappel immédiat à la création ou replanification pour le lendemain, avec drapeau persistant | `API-F10.md` |
| E1-11 | Cache `@Singleton @Startup` des types de bien, DTO immuables et rafraîchissement périodique | `API-REFERENTIEL.md` |
| E1-11 indicateurs | Comptages synchrones et asynchrones du portefeuille du gestionnaire, avec `GET /api/v1/indicateurs` | `API-INDICATEURS.md` |
| E1-12 | API `/api/v1`, référentiel des types, lecture des baux avec `version`, mappers JSON et annotations MicroProfile OpenAPI ; déploiement à valider | `API-REST.md` |
| RM-06 impayés | MDB durable qui applique `RecouvrementOuvert` ; levée du blocage refusée jusqu'à disponibilité d'une vérification autoritaire de l'état courant | `API-RM06-IMPAYES.md` |

Tous ces blocs restent partiels au sens de la livraison complète : les contrats de chaque fichier précisent les dépendances E2/E3/E4 et les cas non encore implémentés. Les services E1 exposent des DTO ; aucune entité JPA ne doit être renvoyée au navigateur.

## Contrat à trancher

L'utilisateur a confirmé que `bail.indice_revision` est un plafond en pourcentage fixé par un gestionnaire autorisé. Le calcul E1 est documenté dans `API-RM06-RENT.md`. Le format des événements JMS et le contrat de l'échéancier `rent-service` sont fixés dans `shared-documentation/contrats/CONTRAT-E1-E3.md` ; le document `E1-E3-CONTRACTS-TO-AGREE.md` reste une ancienne proposition. Le topic JMS WildFly doit encore être relié au topic RabbitMQ utilisé par E3.

## Vérification actuelle

- La vérification de la présente série de changements est une compilation / empaquetage Maven avec `-Dmaven.test.skip=true`, conformément à la demande de l'utilisateur. Les intégrations HTTP et JMS ne sont pas validées au déploiement.
- Une exécution **antérieure** de `mvn -pl core-business -am clean verify '-Dmaven.compiler.release=17' -q` avait donné **74 tests, 0 échec, 2 ignorés** et **73,06 % d'instructions** couvertes. Ces chiffres ne couvrent pas les ajouts récents et ne doivent pas être présentés comme résultat actuel.
- Le POM vise Java 21. Le Maven local utilise JDK 17 ; le paramètre `-Dmaven.compiler.release=17` sert uniquement à vérifier dans cet environnement. Revalider avec Java 21 avant livraison.

## Suite prioritaire pour E1

1. Faire configurer et valider par E4/E3 la liaison du topic JMS WildFly à RabbitMQ, sa DLQ et l'ordre des événements par locataire. Configurer les trois URL JNDI E3, puis valider les appels avec JWT Clerk. Les méthodes E1 et leurs contrats sont prêts, pas le parcours déployé.
2. Faire définir par E4 la délégation de portefeuille, les droits sur les propriétaires/mandats partagés et le contexte d'audit RM-08, notamment `journal_audit.adresse_ip` obligatoire. F-02 permet déjà la lecture et la modification dans un portefeuille direct exclusif.
3. Faire approuver le modèle juridique des PDF F-14, définir la preuve de signature du locataire avec E2/E4 et ajouter une police/composition arabe si cette langue est requise. La replanification des visites est déjà codée.
4. Une fois les intégrations disponibles et les tests autorisés, valider les écritures et la concurrence sur une **base de test isolée**, démarrer WildFly avec la datasource, revalider avec Java 21 et finaliser les PR/CI. Ne pas utiliser Neon de production pour ces essais.

La matrice des dépendances et des preuves manquantes est dans `E1-DELIVERY-GAPS.md`. Le fichier temporaire `preview-e1.temp.html` présente les routes et des données fictives ; son mode direct nécessite un WildFly déployé.

Le prochain intervenant doit lire `.agents/skills/immogest-architecture/SKILL.md` avant d'écrire du code et consulter le contrat `API-*.md` du bloc concerné.

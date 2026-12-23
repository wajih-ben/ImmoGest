# F-11 — Brouillon de bail

`LeaseDraftService.create(LeaseDraftRequest)` crée un bail `EN_ATTENTE_SIGNATURE` pour une candidature `RETENUE`. L'EJB est réservé au rôle serveur `GESTIONNAIRE`, exige le portefeuille direct et vérifie `bien.version`. Il renvoie un `LeaseDto` sans entité JPA ni chemin de fichier.

Le service verrouille d'abord le `bien` en `PESSIMISTIC_WRITE`, comme le worker d'expiration RM-01. Le bien doit être `RESERVE`, l'offre sélectionnée doit appartenir au bien et sa `date_limite_signature` doit être encore future. Un candidat bloqué pour impayés ne peut pas obtenir de brouillon. Le bail reprend le loyer et les charges du bien au moment de sa création ; E2 fournit la référence, les dates, le dépôt de garantie et le plafond de révision en pourcentage décidé par le gestionnaire. Les dates, montants, longueurs et versions sont validés contre le SQL existant. Les contraintes uniques de `bail.reference` et `bail.candidature_id` restent l'arbitre en cas de concurrence. Voir [`API-RM06-RENT.md`](API-RM06-RENT.md) pour la révision annuelle.

Lorsqu'une offre expire, `OfferExpirationService` passe tout bail lié encore `EN_ATTENTE_SIGNATURE` à `RESILIE` dans la même transaction que l'expiration. Ce statut sert ici à fermer un brouillon non signé, faute de statut d'annulation distinct dans le SQL existant. Aucun bail n'est déclaré signé par cette opération et aucun échéancier de loyer n'est créé.

Restent la signature avec verrou sur le bien, le contrôle des diagnostics obligatoires `RM-04` d'E3, l'échéancier idempotent `rent-service`, les événements JMS, la génération PDF et l'audit E4. La délégation de portefeuille attend E4. Aucun test d'écriture n'a été effectué sur Neon de production.

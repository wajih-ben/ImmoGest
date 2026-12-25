# E1-11 — Référentiel des types de bien

`PropertyTypeCache` charge `type_bien` au démarrage de WildFly dans un EJB `@Singleton @Startup`. `list()` retourne une liste immuable de `PropertyTypeDto` (`id`, `code`, `libelle`) et n'expose pas d'entité JPA. Un timer non persistant rafraîchit le cliché toutes les 15 minutes pour prendre en compte les modifications faites hors du cœur.

Ce référentiel ne contient aucune donnée de portefeuille et peut être lu par E2 pour les formulaires et filtres de recherche. La création et la modification des types de bien ne sont pas ouvertes par ce service.

L'API versionnée expose `GET /api/v1/referentiels/types-bien` avec une liste JSON de `PropertyTypeDto`, triée par `code`. Ce même DTO peut être obtenu directement par l'EJB depuis E2.

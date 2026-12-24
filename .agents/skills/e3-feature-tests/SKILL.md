---
name: e3-feature-tests
description: >-
  Convention obligatoire pour chaque fonctionnalité F-xx de E3 (microservices-integration) :
  documentation dédiée, test Java FxxTest.java avec FeatureReportExtension et @DisplayName détaillés
  pour afficher chaque condition métier et règle RBAC dans run-tests.ps1.
---

# Convention des tests par fonctionnalité E3 (`F-xx`)

À appliquer **systématiquement pour chaque nouvelle fonctionnalité `F-15`, `F-16`, `F-17`…** dans `microservices-integration/` :

1. **Documentation dédiée**
   * Créer `microservices-integration/docs/F-<xx>-<nom>.md` expliquant : objectif métier, toutes les règles/conditions, droits par rôle (RBAC) et endpoints REST.

2. **Test Java centralisé dans `microservices-integration/tests/`**
   * Créer `microservices-integration/tests/src/test/java/com/immogest/ms/tests/F<xx>Test.java`.
   * Ajouter **`@ExtendWith(FeatureReportExtension.class)`** sur la classe de test.
   * Mettre un **`@DisplayName("...")` clair en français** (ASCII sans accents pour compatibilité PowerShell) sur chaque méthode `@Test` selon le format **`[Action/Role + Condition testee] -> [Comportement attendu/verifie]`** (ex. `"GET /prestataires en tant que LOCATAIRE -> Acces refuse comme prevu (403 Forbidden)"`).
   * Couvrir **à la fois** :
     * les cas valides et les rejets/blocages métier ;
     * les règles d'accès RBAC (`401` sans jeton, rôles interdits `403`, lecture seule vs écriture `200`/`201`).

3. **Vérification via le lanceur E3**
   * Exécuter `.\microservices-integration\run-tests.ps1`.
   * Le script détecte automatiquement tous les `*Test.java`, les exécute un par un et affiche chaque condition `[OK]` / `[ECHEC]` grâce à `FeatureReportExtension`.

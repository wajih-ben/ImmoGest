# Sécurité et stratégie de tests

## 1. Exigences de sécurité (`S-01` à `S-18`)

La sécurité compte pour **3 points sur 20** et est testée en direct pendant la soutenance (ex. appel sans jeton, jeton expiré, jeton d'un autre rôle).

### Authentification (`S-01` à `S-05`)
* **`S-01`** : **Keycloak 24+** comme fournisseur d'identité (realm `immogest`), en OpenID Connect (OIDC).
* **`S-02`** : Cœur Jakarta EE sécurisé via **Jakarta Security** (`@OpenIdAuthenticationMechanismDefinition` ou formulaire) et `@DeclareRoles` / `@RolesAllowed` sur les EJB.
* **`S-03`** : Microservices configurés en **serveurs de ressources OAuth2** (validation signature, expiration, audience du JWT).
* **`S-04`** : Appels de service à service en `client_credentials` avec un rôle technique dédié.
* **`S-05`** : Politique de mot de passe (12 caractères minimum) et verrouillage après 5 échecs dans Keycloak (hachage BCrypt ou PBKDF2 si compte local).

### Autorisation (`S-06` à `S-08`)
* **`S-06`** : Contrôle par rôle (**RBAC**) appliqué côté serveur (masquer un bouton dans la JSP ne suffit pas).
* **`S-07`** : Contrôle par **propriété de la ressource** : un gestionnaire n'accède qu'aux biens de son portefeuille (ou délégués). Un accès direct par URL (`/biens/1234`) renvoie `403` et est journalisé.
* **`S-08`** : Filtrage des champs selon le rôle dans les réponses API (ex. un propriétaire ne reçoit jamais les pièces justificatives des candidats).

### Protection de l'application (`S-09` à `S-15`)
* **`S-09`** : Jeton **CSRF** sur tous les formulaires JSP.
* **`S-10`** : Échappement systématique des sorties (`c:out`, `fn:escapeXml`) contre le **XSS**.
* **`S-11`** : Requêtes paramétrées uniquement (zéro concaténation dans JPQL ou SQL).
* **`S-12`** : En-têtes de sécurité ajoutés par un `Filter` : `Content-Security-Policy`, `X-Content-Type-Options`, `X-Frame-Options`, `Strict-Transport-Security`.
* **`S-13`** : **HTTPS** de bout en bout au point d'entrée (certificat auto-signé accepté) et cookies `HttpOnly`, `Secure`, `SameSite`.
* **`S-14`** : Limitation de débit (**Rate Limiting**) sur le Gateway : **100 requêtes/minute/utilisateur** sur les API publiques.
* **`S-15`** : Upload sécurisé : vérification du type réel (MIME), de la taille (≤ 10 Mo), renommage aléatoire, stockage hors racine web.

### Secrets et traçabilité (`S-16` à `S-18`)
* **`S-16`** : **Aucun secret dans le dépôt Git** (mots de passe, clés, `client_secret`). Utiliser `.env` (ignoré par Git) + `.env.example` + GitHub Secrets pour la CI. *(Un secret retrouvé dans l'historique Git coûte 1 point.)*
* **`S-17`** : Journal d'audit conforme à `RM-08` (table en insertion seule).
* **`S-18`** : Aucune vulnérabilité critique non justifiée lors du scan de dépendances en CI.

---

## 2. Stratégie de tests et qualité

* **Tests unitaires** : **JUnit 5** + **Mockito**.
* **Tests d'intégration** : **Testcontainers** ou **Arquillian**.
* **Tests des règles métier** : Au moins 1 test automatisé par règle métier nommé **`RMxxTest`** (`RM01Test` à `RM08Test`).
* **Couverture de code** : **JaCoCo >= 60 %** sur le cœur métier (le pipeline CI échoue en dessous de 60 %).

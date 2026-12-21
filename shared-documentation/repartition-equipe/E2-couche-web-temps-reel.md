# E2 — Couche web et temps réel (`web-interface/`)

## 1. Rôle et objectif
Tu es responsable de **toute l'interface utilisateur web** (Portail interne agence/propriétaires + Espace locataire), des échanges **temps réel (WebSocket)** et du **tableau de bord / reporting**.  
Ton code s'appuie sur le cœur Jakarta EE (`core-business/`) et tourne sur **WildFly 31+ / Payara 6+**.

---

## 2. Ton périmètre fonctionnel (`F-28` à `F-32` + vues de `F-01` à `F-14`)

### Vues web du cœur métier
* Tu construis les **Servlets** et les **pages JSP/JSTL** qui permettent aux utilisateurs d'utiliser les fonctionnalités de E1 (recherche de biens, fiches biens, planning de visites, formulaire de candidature multi-étapes, baux, états des lieux, upload de documents `F-04`).

### Module 5.8 — Messagerie temps réel (`F-28`, `F-29`)
* **`F-28`** : Fil d'information en temps réel par résidence (coupures d'eau, travaux…), avec **accusé de lecture**.
* **`F-29`** : Chat texte locataire–gestionnaire en temps réel, avec historique rattaché au bail.

### Module 5.9 — Tableau de bord et reporting (`F-30` à `F-32`)
* **`F-30`** : Indicateurs clés : taux d'occupation, durée moyenne de vacance, taux d'impayés, délai de résolution des incidents, honoraires de gestion.
* **`F-31`** : Filtres dynamiques (par ville, gestionnaire, propriétaire et période) avec **graphiques**.
* **`F-32`** : **Export Excel et PDF** des rapports.

### Notifications temps réel côté navigateur (`F-26`)
* Afficher en direct les notifications reçues (dont les alertes graves `RM-05` et les retours temps réel).

---

## 3. Technologies et règles imposées
* **Servlets** :
  * Contrôleur frontal ou contrôleurs par module (architecture MVC propre).
  * Au moins **3 `Filter`** : sécurité et en-têtes HTTP (`S-12`), journalisation, encodage UTF-8.
  * Au moins **1 `Listener`**.
  * Gestion de l'**upload multipart** pour les documents (`F-04`, `S-15`).
* **JSP / JSTL / EL** :
  * **Aucun scriptlet Java** (`<% ... %>` strictement interdit).
  * Utilisation de **JSTL** (`c:`, `fmt:`) et **EL** (`${...}`).
  * Au moins **1 tag personnalisé** (`.tag`).
  * Mise en page commune (en-tête, menu adapté au rôle de l'utilisateur connecté).
  * **Internationalisation (i18n)** : messages en **français et en anglais** via `fmt:`.
* **WebSocket** :
  * Connexion **authentifiée** (pas de WebSocket anonyme).
  * Utilisé pour le fil de résidence (`F-28`), le chat (`F-29`) et les notifications temps réel (`F-26`).
* **Sécurité côté web (en lien avec E4)** :
  * Jeton **CSRF** sur tous les formulaires JSP (`S-09`).
  * Échappement systématique des sorties (`c:out`, `fn:escapeXml`) contre les attaques **XSS** (`S-10`).

---

## 4. Collaboration avec les autres membres & Tests
* **Avec E1** : Tu appelles ses EJB / services métier et tu respectes ses DTO pour afficher les écrans sans exposer d'entités JPA.
* **Avec E3** : Tu récupères les données agrégées / notifications temps réel nécessaires au tableau de bord et à l'interface.
* **Avec E4** : Tu intègres les filtres de sécurité, la gestion de session Keycloak/Jakarta Security, les jetons CSRF et le menu conditionné par rôle.
* **Tests obligatoires** : Tests sur les Servlets/Filters/contrôleurs et WebSocket, vérification de l'absence de scriptlets et des protections XSS/CSRF, et relecture d'au moins **30 % des PR** de l'équipe.

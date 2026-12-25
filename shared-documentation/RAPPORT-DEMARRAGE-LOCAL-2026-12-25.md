# Rapport du dernier démarrage local — 25 décembre 2026

## Résultat vérifié

Le 25 décembre 2026 vers 21:13 UTC, les neuf endpoints répondaient directement en HTTP 200 :

| Composant | Port | Endpoint vérifié |
| --- | ---: | --- |
| E1 WildFly | 8080 | `/immogest/api/v1/referentiels/types-bien` |
| Discovery | 8761 | `/actuator/health` |
| API Gateway | 8091 | `/actuator/health` |
| Maintenance | 8081 | `/actuator/health` |
| Incident | 8082 | `/actuator/health` |
| Rent | 8083 | `/actuator/health` |
| Notification | 8084 | `/actuator/health` |
| Garantie SOAP | 8085 | `/actuator/health` |
| Console HTML de test | 5500 | `/__proxy_info` |

La route E1 de référence a répondu `[]` : le déploiement fonctionne, mais cette réponse ne prouve pas que les données de référence sont remplies. Le parcours complet de réservation n'a pas été exécuté pendant cette intervention.

## Corrections réalisées

1. **RabbitMQ natif sous Windows.** Erlang/OTP 29.2.1 et RabbitMQ 4.4.2 ont été installés sous `%LOCALAPPDATA%\Programs`. RabbitMQ démarre à la connexion de l'utilisateur, écoute uniquement sur `127.0.0.1:5672`, et son interface de gestion écoute sur `127.0.0.1:15672`. Le compte du projet utilise `BROKER_USER` et `BROKER_PASSWORD` de `.env`, avec priorité à `.env.local` si ces clés y sont redéfinies.
2. **Topologie RabbitMQ.** L'échange durable `immogest.events.topic` de type `topic`, les files durables `immogest.events.topic`, `immogest.incidents.queue` et `immogest.dlq`, ainsi que la liaison `#` de l'échange vers la file des événements ont été créés sur le broker local. Les listeners Incident et Notification ne démarrent pas sur un broker vierge tant que leurs files ne sont pas créées. Cette topologie persiste dans les données locales du broker ; sa création automatique n'est pas encore codée dans le dépôt.
3. **Déploiement E1.** Le [POM web](../web-interface/pom.xml) lance WildFly avec `standalone-full.xml`, déploie le pilote PostgreSQL, puis exécute le [script CLI](../web-interface/src/main/wildfly/setup.cli) qui crée le topic JMS et la datasource `java:jboss/datasources/ImmoGestDS`. L'ancien descripteur `WEB-INF/immogest-ds.xml`, qui produisait une URL JDBC vide, a été retiré.
4. **Démarrage JPA E1.** Le [persistence.xml](../core-business/src/main/resources/META-INF/persistence.xml) fixe le dialecte PostgreSQL et évite l'accès aux métadonnées JDBC à l'initialisation. Le [cache des types de bien](../core-business/src/main/java/com/immogest/core/ejb/PropertyTypeCache.java) charge les données lors du premier appel, ce qui évite qu'une panne DNS ponctuelle fasse échouer tout le déploiement.
5. **Suivi des processus.** Le [lanceur global](../scripts/start-all.ps1) reconnaît un WildFly déjà actif sur 8080 même lorsque son PID manque dans le fichier de suivi. Le processus E1 de cette session a été rattaché à `data/run-all/processes.json`.
6. **DNS Windows.** Le DNS Wi-Fi précédent (`192.168.1.1`) échouait à résoudre l'hôte Neon et les enregistrements TXT/SRV de MongoDB. Les DNS Wi-Fi ont été réglés sur `1.1.1.1` et `8.8.8.8`, puis les quatre services E3 arrêtés ont été relancés. L'ancienne valeur est conservée dans `%LOCALAPPDATA%\ImmoGest\wifi-dns-before.txt`. Ce réglage concerne toute la connexion Wi-Fi de Windows.

## Vérification et points à suivre

- Compilation Maven et démarrage effectués avec les tests ignorés, conformément à la demande. Les vérifications de cette intervention sont les réponses HTTP et les journaux de démarrage.
- Le topic JMS interne à WildFly et l'échange RabbitMQ E3 sont distincts ; leur liaison métier reste à réaliser pour les événements E1 ↔ E3.
- Une fusion Git a été terminée pendant la rédaction. Les conflits de [start-all.ps1](../scripts/start-all.ps1) et [start-wildfly.ps1](../scripts/start-wildfly.ps1) ont été résolus ; `start-all.ps1 -Status` s'exécute de nouveau et affiche les neuf composants `UP` (HTTP 200). La branche locale `main` est à jour avec `origin/main` au moment de cette vérification.
- Aucun secret de `.env` ou `.env.local` n'est reproduit dans ce rapport.

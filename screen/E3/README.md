# Captures d'ecran a faire — E3 (Microservices & Integration : `microservices-integration`)

Enregistre toutes tes captures directement dans ce dossier (`screen/E3/`).

---

## Screen 1 : `01-run-tests-e3.png` — Suite complete de tests E3 (17/17 PASSES)
1. Ouvre PowerShell dans `D:\ImmoGest`.
2. Lance :
   ```powershell
   .\microservices-integration\run-tests.ps1
   ```
3. Attends la fin (`BILAN E3 : Tous les fichiers de test (17/17) sont PASSES !`).
4. Fais un screen du terminal montrant les `[OK]` et le bilan final `17/17`.

---

## Screen 2 : `02-eureka-dashboard.png` — Service Discovery Eureka (F-27)
1. Demarre les microservices (via `docker compose up -d` ou en lancant `discovery-service` puis les autres avec `mvn -pl ... spring-boot:run`).
2. Ouvre dans ton navigateur :
   ```text
   http://localhost:8761
   ```
3. Fais un screen montrant tous les services enregistres (`API-GATEWAY`, `MAINTENANCE-SERVICE`, `INCIDENT-SERVICE`, `RENT-SERVICE`, `NOTIFICATION-SERVICE`).

---

## Screen 3 : `03-swagger-et-soap-wsdl.png` — Swagger REST & WSDL SOAP (RM-03)
1. Avec les microservices lances, ouvre dans ton navigateur :
   - Swagger (`rent-service` ou `maintenance-service`) : `http://localhost:8083/swagger-ui/index.html` (ou `http://localhost:8081/swagger-ui/index.html`).
   - Fais un screen (`03a-swagger-api.png`).
2. Ouvre le WSDL du service SOAP Garantie Loyers :
   ```text
   http://localhost:8085/ws/garantie.wsdl
   ```
3. Fais un screen du XML WSDL affiche (`03b-garantie-wsdl.png`).

---

## Screen 4 : `04-rabbitmq-queues.png` — Broker RabbitMQ (F-19, F-26)
1. Si RabbitMQ est lance avec le plugin management (ex. `docker compose up -d`), ouvre :
   ```text
   http://localhost:15672
   ```
2. Connecte-toi (`BROKER_USER` / `BROKER_PASSWORD` depuis `.env.local`).
3. Va dans l'onglet **Queues and Streams** montrant `immogest.events.topic`, `immogest.incidents.queue` et `immogest.dlq`.
4. Fais un screen de la liste des queues/exchanges.

---

## Screen 5 : `05-mongodb-et-resend.png` — MongoDB Atlas & E-mail Resend (F-25, F-26)
1. Connecte-toi sur https://cloud.mongodb.com -> **Browse Collections** -> base **`immogest_notifications`**.
2. Fais un screen des collections `notifications` et `event_logs`.
3. *(Optionnel)* Connecte-toi sur https://resend.com/emails et fais un screen d'un e-mail envoye (`05b-resend-email.png`).

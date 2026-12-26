# F-27 : Service Discovery (Eureka) & API Gateway (Routage, JWT Clerk, X-Correlation-Id)

## Objectif metier
Fournir un point d'entree unique securise (`api-gateway` sur le port `8080`) et un annuaire de services (`discovery-service` Eureka sur le port `8761`) pour tous les microservices E3.

## Architecture & Routage
- `/api/v1/maintenance/**` -> `lb://maintenance-service` (`8081`)
- `/api/v1/incidents/**` -> `lb://incident-service` (`8082`)
- `/api/v1/rents/**` -> `lb://rent-service` (`8083`)
- `/api/v1/notifications/**` -> `lb://notification-service` (`8084`)

## Regles techniques
- **Validation JWT Clerk** : toute requete vers `/api/v1/**` exige un jeton JWT valide (`401 Unauthorized` sinon). `/actuator/health` et `/actuator/info` restent publics.
- **Tracabilite `X-Correlation-Id`** : `CorrelationIdFilter` (`GlobalFilter`) conserve le header `X-Correlation-Id` s'il est present ou genere un UUID v4, puis le propage au microservice aval et dans la reponse HTTP.

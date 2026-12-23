# RM-06 — Révision annuelle du loyer

Décision de l'équipe : `bail.indice_revision` représente un **plafond en pourcentage** fixé par un gestionnaire autorisé lors de la rédaction du bail. `LeaseDraftRequest.indiceRevisionPercent` est obligatoire et limité à 0–100 avec trois décimales au plus ; `LeaseDraftService` le persiste dans la colonne SQL existante. Le service de révision ne reçoit pas de nouvel indice depuis le navigateur.

`LeaseRevisionService.revise(leaseId, expectedVersion, revisionDate, newRent)` exige le rôle serveur `GESTIONNAIRE` et le portefeuille direct. Il verrouille et rafraîchit le bail, vérifie `bail.version`, le statut `ACTIF` et une date de révision non future, située dans la période du bail. La première révision attend au moins un an après `date_debut` ; les suivantes attendent un an après `derniere_revision`, même si l'année civile a changé. Le loyer proposé doit être positif et ne pas dépasser `loyer_mensuel × (1 + indice_revision / 100)`, arrondi vers le bas au centime. La date et le montant sont enregistrés ensemble ; `@Version` protège la concurrence.

L'événement `LoyerRevise` et la mise à jour de l'échéancier `rent-service` attendent le contrat E3, encore non défini. Le schéma ne conserve que la dernière révision, pas un historique complet ; aucun SQL n'a été ajouté. Aucun test d'écriture n'a été effectué sur Neon de production.

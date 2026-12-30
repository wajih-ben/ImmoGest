# Démonstration filmée — de la création du locataire à l'offre retenue

Durée visée : 4 à 6 minutes. Utiliser un compte locataire et une référence de bien propres à la démonstration. Masquer le mot de passe pendant l'enregistrement.

## Avant d'enregistrer

- Vérifier avec `.\scripts\start-all.ps1 -Status` que `e1-wildfly`, les services E3 et l'interface sont `UP`.
- Préparer un compte `ADMIN` et un compte `GESTIONNAIRE` autorisés à se connecter.
- Disposer d'un propriétaire actif dans le portefeuille direct du gestionnaire. Si le propriétaire n'a pas encore de premier bien, le formulaire « Nouveau bien » demande aussi les quatre informations de son premier mandat.
- Choisir un courriel de démonstration inédit pour le locataire et une référence de bien inédite, par exemple `DEMO-APT-01`. Ne pas réutiliser une candidature déjà soumise pour ce bien.
- Utiliser un loyer de **4 000 MAD** et un revenu net du foyer de **15 000 MAD**. Le loyer représente ainsi moins de 33 % du revenu, ce qui permet de soumettre sans garant.

## Scénario à l'écran

| Plan | Compte et écran | Actions à montrer | Résultat à montrer / phrase à dire |
| --- | --- | --- | --- |
| 1 | **ADMIN** → `/immogest/admin/utilisateurs` | Ouvrir « Nouvel utilisateur ». Saisir un login inédit, le courriel de démonstration, prénom, nom et mot de passe. Choisir `LOCATAIRE`, puis créer le compte. | Montrer la ligne du nouveau compte avec le rôle `LOCATAIRE` et l'état `ACTIF`. « L'administrateur prépare l'accès du futur locataire. » |
| 2 | Déconnexion, puis **GESTIONNAIRE** → `/immogest/gestion/biens/nouveau` | Choisir le propriétaire. Choisir un mandat existant, ou renseigner la référence, le taux d'honoraires et les dates du premier mandat si le propriétaire n'a pas encore de bien. Saisir la référence `DEMO-APT-01`, le type, l'adresse, la surface, le nombre de pièces, le loyer **4 000 MAD** et les charges, puis créer le bien. | Ouvrir la fiche du bien et montrer son statut `DISPONIBLE`. « Le gestionnaire publie un bien dans son portefeuille. » |
| 3 | Déconnexion, puis **LOCATAIRE** → « Biens disponibles » | Trouver `DEMO-APT-01`, ouvrir sa fiche et démarrer la candidature. Saisir **15 000 MAD** dans « Revenus nets du foyer », puis cliquer sur « Démarrer le brouillon ». À l'étape du garant, laisser « sans garant » et enregistrer si nécessaire. Cliquer sur « Soumettre la candidature ». | Montrer le statut `SOUMISE`. « Le locataire demande ce logement ; il ne le réserve pas lui-même. » |
| 4 | Déconnexion, puis **GESTIONNAIRE** → fiche de `DEMO-APT-01` | Dans « Attribuer le bien », sélectionner la candidature du locataire par son nom ou son courriel, puis cliquer sur « Attribuer le bien ». | Montrer le bien `RESERVE`, la candidature `RETENUE` et la date limite de signature. « Le gestionnaire retient la candidature et réserve le logement pour 72 heures. » |
| 5 | Déconnexion, puis **LOCATAIRE** → `/immogest/locataire/mon-logement` | Ouvrir « Mon logement ». | Montrer la référence `DEMO-APT-01`, le statut du bien `RESERVE`, « Offre retenue », le statut `RETENUE` et la date limite de signature. « Le locataire voit que sa réservation a été confirmée par le gestionnaire. » |

## Fin de la vidéo

Terminer sur la page « Mon logement » pendant quelques secondes. La preuve finale de ce scénario est **l'offre retenue et le bien réservé**. Le bail reste à préparer et à signer ; ne pas présenter cette étape comme un bail déjà confirmé.

## Blocage à lever avant la prise finale

Une tentative locale de `POST /gestion/biens/2/attribution` a renvoyé **500** avec une exception WildFly/Weld dans la chaîne d'interception de `PropertyAssignmentService.assign`. Refaire le plan 4 après correction et vérifier que le statut passe réellement à `RESERVE` avant d'enregistrer la vidéo complète.

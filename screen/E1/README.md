# Captures d'ecran a faire — E1 (Coeur metier : `core-business`)

Enregistre toutes tes captures directement dans ce dossier (`screen/E1/`).

---

## Screen 1 : `01-tests-e1.png` — Tests unitaires & regles metier (RM-01, RM-02, RM-06, RM-07, RM-08)
1. Ouvre un terminal PowerShell dans `D:\ImmoGest`.
2. Lance :
   ```powershell
   mvn -pl core-business verify
   ```
3. Attends la fin (`BUILD SUCCESS`).
4. Fais un screen de la sortie du terminal montrant les tests passes (`RM01Test`, `RM02Test`, `RM06Test`, `RM07Test`, `RM08Test`, `PortfolioDelegationServiceTest`, `0` echec, `0` erreur).

---

## Screen 2 : `02-jacoco-e1.png` — Couverture JaCoCo >= 60 %
1. Apres avoir lance `mvn -pl core-business verify`, ouvre le fichier suivant dans ton navigateur :
   ```text
   D:\ImmoGest\core-business\target\site\jacoco\index.html
   ```
2. Fais un screen du tableau global montrant le pourcentage de couverture **>= 60 %**.

---

## Screen 3 : `03-pdf-genere.png` — Generation PDF (Bail / Etat des lieux F-14)
1. Demarre l'application web (`.\scripts\start-wildfly.ps1`).
2. Connecte-toi en tant que `GESTIONNAIRE` sur `http://localhost:8080/immogest/connexion`.
3. Ouvre un bail ou un etat des lieux et clique sur **Telecharger PDF** (ou genere un PDF depuis le detail d'un bail).
4. Ouvre le PDF telecharge et fais un screen de la page PDF generee.

---

## Screen 4 : `04-neon-core-db.png` — Base de donnees Neon (`immogest_core`)
1. Connecte-toi sur https://console.neon.tech et ouvre ton projet ImmoGest.
2. Selectionne la base **`immogest_core`** -> **Tables** (ou **SQL Editor**).
3. Affiche la table `bien` (avec les 100 biens seedes) ou `bail` / `journal_audit`.
4. Fais un screen montrant les tables et les donnees en base.

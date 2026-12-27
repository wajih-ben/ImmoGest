# Captures d'ecran a faire — E2 (Interface Web & Temps reel : `web-interface`)

Enregistre toutes tes captures directement dans ce dossier (`screen/E2/`).
Prerequis : lance `.\scripts\start-wildfly.ps1` dans `D:\ImmoGest` pour ouvrir le site sur `http://localhost:8080/immogest`.

---

## Screen 1 : `01-accueil-catalogue.png` — Accueil & Catalogue des biens (F-05)
1. Ouvre `http://localhost:8080/immogest/accueil` et fais un screen de la page d'accueil.
2. Clique sur **Biens disponibles** (`http://localhost:8080/immogest/biens`).
3. Choisis un filtre (ex. Ville = `Casablanca`) et clique sur **Rechercher**.
4. Fais un screen montrant la liste paginee des biens avec leurs photos.

---

## Screen 2 : `02-detail-bien-documents.png` — Detail d'un bien & Documents (F-01, F-04)
1. Connecte-toi en tant que `GESTIONNAIRE`.
2. Ouvre le detail d'un bien (`/gestion/biens/...` ou depuis `/biens`).
3. Ouvre la section **Documents** du bien (photos + diagnostics).
4. Fais un screen montrant la fiche du bien et ses documents.

---

## Screen 3 : `03-delegations-f35.png` — Delegations de portefeuille (F-35) & Forcage (RM-02)
1. Va sur `http://localhost:8080/immogest/gestion/delegations`.
2. Cree une delegation (ou affiche la liste des delegations actives).
3. Fais un screen de la page des delegations.
4. *(Bonus)* Va sur `http://localhost:8080/immogest/gestion/candidatures/forcage` et fais un screen (`03b-forcage-rm02.png`).

---

## Screen 4 : `04-tableau-de-bord.png` — Tableau de bord & Graphiques (F-30, F-31, F-32)
1. Connecte-toi en tant que `ADMIN` ou `GESTIONNAIRE`.
2. Va sur `http://localhost:8080/immogest/dashboard`.
3. Fais un screen complet montrant les indicateurs (taux d'occupation, baux actifs, graphiques par ville) et les boutons d'export PDF / Excel.

---

## Screen 5 : `05-messagerie-temps-reel.png` — Messagerie & Chat (F-28, F-29)
1. Va sur `http://localhost:8080/immogest/messages`.
2. Selectionne une residence (fil d'information) et un bail (chat locataire-gestionnaire), envoie un message test.
3. Fais un screen montrant le fil d'info et le chat en direct.

---

## Screen 6 : `06-tests-et-jacoco-e2.png` — Tests E2 & Couverture JaCoCo >= 60 %
1. Dans PowerShell (`D:\ImmoGest`), lance :
   ```powershell
   mvn -pl web-interface verify
   ```
2. Fais un screen du resultat terminal (`BUILD SUCCESS`, 0 echec).
3. Ouvre `D:\ImmoGest\web-interface\target\site\jacoco\index.html` dans ton navigateur et fais un screen (`06b-jacoco-e2.png`).

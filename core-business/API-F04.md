# F-04 — Documents d'un bien

`DocumentBienService.upload(bienId, input, originalName, declaredMime, category, expiration)` est le contrat EJB pour E2. L'appelant fournit le flux du fichier et ses métadonnées ; le service renvoie `DocumentBienDto` sans exposer `chemin_stockage`. L'appel est réservé au rôle serveur `GESTIONNAIRE` et à un bien actif du portefeuille direct du gestionnaire connecté. La délégation attend le contrat E4.

`listForProperty(bienId)` renvoie les métadonnées de tous les documents d'un bien du portefeuille direct, par date de création décroissante. Le DTO exclut le chemin privé de stockage. Les documents d'un bien archivé restent consultables par son gestionnaire.

Le service accepte les PDF, JPEG et PNG de 1 octet à 10 Mo. `DocumentStorage` vérifie la signature binaire, le MIME déclaré et l'extension, puis enregistre le fichier sous un nom UUID dans `UPLOAD_STORAGE_DIR` (par défaut `./data/uploads`). Configurer ce dossier hors de la racine web sur WildFly, avec des droits d'accès limités au serveur. `PHOTO` exige une image, `BAIL_SIGNE` un PDF, et `DIAGNOSTIC` une date d'expiration. Les métadonnées sont insérées dans la table SQL existante `document_bien` ; aucun contenu de fichier n'est inséré en base.

L'insertion JPA et le contrôle de portefeuille participent à la transaction JTA `REQUIRED`. Si l'insertion échoue ou si la transaction est annulée, le service tente de supprimer le fichier sauvegardé. Le système de fichiers ne participe pas à JTA : une panne du processus pendant cette fenêtre peut laisser un fichier orphelin, qui devra être nettoyé par une opération de maintenance.

E1 fournit le téléchargement privé via [`API-DOWNLOAD.md`](API-DOWNLOAD.md), avec contrôle du rôle et du portefeuille côté serveur. E2 doit encore raccorder le formulaire multipart, la liste des métadonnées et la réponse HTTP de téléchargement ; ne jamais publier directement `chemin_stockage`. Les pièces de candidature ne sont pas représentées par `document_bien` dans le SQL existant.

# Téléchargement privé des documents E1

`PrivateDocumentService` expose trois méthodes EJB : `propertyDocument(documentId)`, `leasePdf(leaseId)` et `inspectionPdf(inspectionId)`. Elles sont réservées au rôle serveur `GESTIONNAIRE` et vérifient le portefeuille direct avant de lire le fichier. `DownloadDto` contient un nom de fichier, un MIME autorisé et les octets ; aucun chemin de stockage n'est renvoyé. Les téléchargements par propriétaire ou locataire attendent les contrats d'identité et d'autorisation E4.

`DocumentStorage.read` refuse un chemin hors de `UPLOAD_STORAGE_DIR`, résout les chemins réels pour bloquer un lien symbolique sortant, vérifie que la cible est un fichier régulier et limite chaque lecture à 10 Mo. Pour `document_bien`, il compare aussi la taille au champ `taille_octets`. Les PDF de bail et d'état des lieux utilisent les chemins `chemin_pdf` existants.

E2 doit servir ces octets avec `Content-Type` issu du DTO, `Content-Disposition: attachment` avec un nom correctement encodé, et `X-Content-Type-Options: nosniff`. E2 ne doit jamais exposer `chemin_stockage` ou `chemin_pdf`, ni rendre le dossier d'upload statique. La méthode charge jusqu'à 10 Mo en mémoire ; le streaming peut être ajouté si les tailles changent.

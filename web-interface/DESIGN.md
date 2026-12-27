# Direction visuelle ImmoGest

Une interface architecturale : pierre claire, encre sombre, vert profond et terre cuite. Le logo IG reprend l’idée d’un bâtiment et les initiales du produit. Les photographies générées sont des illustrations éditoriales, jamais des photos de biens réels.

## Système

- Fond `#faf9f6`, surfaces blanches, texte `#252722`, accent `#963f2e`, marque `#123e39`.
- Instrument Sans pour les contrôles, Newsreader pour les titres éditoriaux, IBM Plex Mono pour les références. Polices locales.
- Espacements sur une grille de 4 px, contrôles de 44 à 48 px, focus clavier visible, tableaux avec nombres alignés et formatés selon la langue.
- Une entrée de page de 450 ms et des retours de survol courts. `prefers-reduced-motion` désactive les animations. Aucune dépendance d’animation nécessaire.
- Accueil en deux colonnes ; catalogue avec filtres latéraux sur ordinateur et au-dessus des résultats sur mobile ; connexion avec une seule zone de formulaire Clerk.
- Les traductions officielles `@clerk/localizations` sont compilées localement avec esbuild. Aucun CDN supplémentaire.

## Compilation

Dans `web-interface`, exécuter `npm ci`, puis `npm run build` pour générer les styles et les traductions Clerk. Le packaging Maven lance également cette compilation quand les dépendances Node sont installées.

Les sources des styles sont `src/main/tailwind/input.css` et `architectural.css`. Les ressources finales sont dans `src/main/webapp/assets/` ; les fichiers générés doivent être conservés pour les environnements sans Node.

## Visuels générés

- Logo : monogramme IG architectural inspiré de la référence fournie, toit et fenêtre, vert profond et terre cuite, mot-symbole ImmoGest sur fond transparent.
- Architecture : façade résidentielle contemporaine inspirée de Meknès, pierre claire, porte en bois sombre, olivier et lumière naturelle, sans texte ni personnes. Asset illustratif partagé entre accueil et connexion.

Direction et méthode basées sur **unslop**, par Damir Sokolovsky ([@heydamir](https://x.com/heydamir)), sous licence CC BY 4.0. Documentation : https://heydamir.design/unslop.

## Cadres et continuité visuelle

Sur ordinateur, les filtres du catalogue et leurs actions restent dans un cadre fixe. Les résultats défilent dans une région accessible au clavier ; les champs disposent de leur propre défilement si la hauteur manque. Les petits écrans conservent la lecture verticale habituelle.

La connexion utilise un visuel spécifique `architecture-auth.png` : un mur de pierre claire à gauche laisse une zone naturelle pour le logo transparent et les textes HTML, sans panneau ajouté. La porte se situe à droite de la photographie. Le formulaire Clerk reste réel et traduit.

La licence MIT des traductions Clerk distribuées est conservée dans `assets/licenses/clerk-localizations.txt`.

## Catalogue de biens

Une seule liste s’adapte aux différentes tailles d’écran. Les fiches présentent la ville en Newsreader, le quartier, un petit dessin architectural correspondant au type, la référence en monospace, la surface, les pièces et le loyer en terre cuite avec les charges. Les champs proviennent des résultats existants ; aucune photo de bien ni action fictive n’est ajoutée. Les noms des types connus sont traduits en français et en anglais. La grille passe à deux colonnes lorsque la région de résultats est suffisamment large, indépendamment de la largeur du navigateur. Les filtres fixes et la pagination sont conservés.

## Disposition compacte du catalogue

Le titre « Biens disponibles » se trouve dans la colonne de recherche de 300 px. La région des résultats commence directement sous la navigation, avec deux colonnes de fiches de taille modérée. Sur ordinateur, les contrôles sont ajustés pour afficher le formulaire complet sans défilement ; les écrans de faible hauteur regroupent la ville et le quartier sur une même ligne. Seule la région des résultats défile. Les erreurs de validation peuvent faire défiler le formulaire pour conserver l’accès à tous les messages.

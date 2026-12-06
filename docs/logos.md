# Logos des fournisseurs d'identité

Ce dossier contient les emplacements réservés aux logos officiels des
fournisseurs d'authentification utilisés par l'application mobile Coffre.

## Fichiers attendus

| Fichier | Fournisseur | Initiale de fallback |
|---------|-------------|----------------------|
| `google.svg` | Google | G |
| `github.svg` | GitHub | G |
| `microsoft.svg` | Microsoft | M |
| `facebook.svg` | Facebook / Meta | F |

> **Aucun fichier n'est un vrai logo.** Ce sont des emplacements (placeholder
> SVG contenant uniquement un commentaire). Tant que le vrai fichier officiel
> n'est pas déposé, le widget `ProviderLogo` affiche un cercle avec
> l'initiale du fournisseur (jamais de faux logo généré).

## Où télécharger chaque logo officiel

| Fournisseur | Page de marque officielle |
|-------------|---------------------------|
| Google | https://developers.google.com/identity/branding-guidelines |
| GitHub | https://github.com/logos |
| Microsoft | https://brand.microsoft.com/ (ou https://www.microsoft.com/fr-fr/legal/trademarks/brand-assets/) |
| Facebook / Meta | https://about.fb.com/ (ressources de marque Meta) |

> Téléchargez le fichier SVG depuis la page de marque de chaque fournisseur et
> placez-le à l'emplacement correspondant dans `mobile/assets/logos/`, en
> respectant le nom de fichier attendu. Toute modification de ce dossier passe
> par une pull request (contrat figé, voir `docs/api-contract.yaml`).

## Règles d'usage

- **Pas de déformation** : conservez toujours le ratio largeur/hauteur
  d'origine du logo. N'étirez ni ne compressez le visuel.
- **Marge minimale** : respectez l'espace de protection (clear space) défini
  par chaque fournisseur autour du logo. Aucun élément (texte, bordure, autre
  icône) ne doit empiéter sur cette zone.
- **Couleurs inchangées** : n'altérez pas les couleurs du logo officiel.
  Utilisez la version adaptée au fond (logo clair sur fond sombre, logo sombre
  sur fond clair).
- **Pas d'effets** : n'ajoutez ni ombrage, ni contour, ni dégradé, ni
  rotation au logo.
- **Taille minimale** : respectez la taille d'affichage minimale recommandée
  par chaque fournisseur pour que le logo reste lisible.
- **Variante claire/sombre** : pour GitHub, le widget applique la couleur du
  texte du thème (`AppColors.text`) via un filtre de couleur, ce qui donne une
  version adaptée au fond (foncée en thème clair, claire en thème sombre).

## Intégration

Le logo est affiché via `ProviderLogo` :

```dart
ProviderLogo(
  provider: AuthProvider.google,
  size: 24,
),
```

`ProviderLogo` tente de charger `mobile/assets/logos/<fournisseur>.svg`. Si le
fichier est absent ou invalide, un cercle avec l'initiale du fournisseur est
affiché à la place.

Les assets sont déclarés dans `mobile/pubspec.yaml` (section `flutter.assets`).
Le package `flutter_svg` est nécessaire pour le rendu SVG.

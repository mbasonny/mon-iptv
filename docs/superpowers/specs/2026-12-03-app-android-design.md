# Application Android « Mon IPTV » : conception

Date : 2026-12-03 · Statut : validé en conversation

## Intention

Une petite application Android à installer sur un téléphone ou une box Android TV, qui contient déjà
les playlists de mon-iptv (Cameroun, Afrique, novelas, sport…), sans lien à taper, avec un lecteur
de qualité « comme les applis IPTV ». Elle se partage : n'importe qui peut l'installer.

## Objectifs

- S'ouvre directement sur les regroupements (les 20 playlists de `config/playlists.yaml`).
- Lecteur plein écran fluide, zapping rapide, utilisable à la télécommande (D-pad) et au toucher.
- Recherche et filtres (pays, thème), favoris, chaînes récentes, stockés sur l'appareil.
- Listes chargées depuis GitHub Pages : l'appli se met à jour seule chaque jour, sans réinstallation ;
  copie locale pour une ouverture instantanée et un fonctionnement si le réseau est lent.
- Écran « Chaînes payantes » : pour chaque offre (CANAL+ Afrique, beIN, DStv, StarTimes),
  bouton **S'abonner** (page de paiement officielle du fournisseur, avec Orange Money / MTN MoMo
  quand le fournisseur les propose) et bouton **Regarder** (ouvre l'appli officielle si elle est
  installée, sinon sa page Play Store). La liste vient de `config/abonnements.yaml` publié en JSON.

## Non-objectifs

- Aucun paiement dans l'appli, aucune revente, aucune chaîne payante dans le lecteur :
  la personne paie chez le fournisseur et regarde dans l'appli officielle.
- Pas de guide des programmes (EPG) dans la première version.
- Pas de publication sur le Play Store.

## Anti-objectifs

- Une appli qui ne se pilote pas entièrement à la télécommande sur une box.
- Une appli qui bloque plusieurs secondes au démarrage pour télécharger 3 Mo de playlist.

## Approches considérées

| Approche | Pour | Contre |
|---|---|---|
| **Kotlin natif + Media3 ExoPlayer + Jetpack Compose** (retenue) | Meilleur lecteur HLS d'Android (celui des applis IPTV), en-têtes User-Agent/Referer, zapping rapide, focus D-pad maîtrisé, SDK déjà installé | Plus de code qu'une WebView |
| WebView qui affiche la page web | Très rapide à faire | Lecteur faible, navigation télécommande mauvaise, pas d'ExoPlayer |
| Flutter | Une base pour plus tard iOS | SDK absent, lecteur via plugin moins mature pour IPTV/TV |

## Conception

- Code dans `android/` du dépôt mon-iptv ; un seul APK (téléphone + TV, `LEANBACK_LAUNCHER` + bannière).
- Données : `https://mbasonny.github.io/mon-iptv/` → `index` des playlists et `abonnements.json`
  produits par le générateur Python ; chaque playlist `.m3u` analysée par un parseur M3U maison
  (attributs `tvg-*`, `group-title`, `http-user-agent`, `http-referrer`, `#EXTVLCOPT`).
- Cache disque par playlist (OkHttp + fichiers), rafraîchi en arrière-plan.
- Écrans : Accueil (tuiles des regroupements + Favoris + Récents + Chaînes payantes) →
  Chaînes (grille, recherche, filtres) → Lecteur (plein écran, haut/bas = chaîne suivante/précédente,
  OK = infos, retour = liste) ; Abonnements.
- Lecteur : ExoPlayer HLS, tampon réglé pour la stabilité, nouvel essai automatique en cas d'erreur
  réseau, message clair si le flux est hors ligne.
- Diffusion : APK signé publié dans GitHub Releases par un workflow ; bouton « Télécharger l'appli »
  + QR code sur la page ; installation sur box via l'appli gratuite **Downloader**.

## Laissé au constructeur

Structure des paquets, bibliothèque d'images (Coil), stockage des favoris (DataStore),
icône et bannière, réglages précis du tampon.

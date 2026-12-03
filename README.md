# Mon IPTV

**Chaînes de télé gratuites et légales du monde entier, vérifiées automatiquement chaque jour.**
Un lien à coller dans une application IPTV (télé, téléphone, ordinateur), et les chaînes se chargent.

👉 **Page à partager : https://mbasonny.github.io/mon-iptv/**
(liens à copier, QR codes, recherche de chaînes avec filtres, aperçu vidéo)

[![Mise à jour des playlists](https://github.com/mbasonny/mon-iptv/actions/workflows/update.yml/badge.svg)](https://github.com/mbasonny/mon-iptv/actions/workflows/update.yml)

---

## Le lien à mettre dans la télé

```
https://mbasonny.github.io/mon-iptv/tout.m3u
```

C'est la playlist complète, classée par région (plus de 10 000 chaînes).
Pour un chargement plus rapide, prends plutôt une playlist ciblée ci-dessous.

### Par région

| Playlist | Lien | Rangée par |
|---|---|---|
| Afrique | `https://mbasonny.github.io/mon-iptv/afrique.m3u` | pays |
| 🇨🇲 **Cameroun** | `https://mbasonny.github.io/mon-iptv/cameroun.m3u` | thème |
| Afrique francophone | `https://mbasonny.github.io/mon-iptv/afrique-francophone.m3u` | pays |
| Europe | `https://mbasonny.github.io/mon-iptv/europe.m3u` | pays |
| Amériques | `https://mbasonny.github.io/mon-iptv/ameriques.m3u` | pays |
| Moyen-Orient, Asie, Océanie | `https://mbasonny.github.io/mon-iptv/moyen-orient-asie.m3u` | pays |

### Par langue

| Playlist | Lien |
|---|---|
| En français | `https://mbasonny.github.io/mon-iptv/francophone.m3u` |
| En anglais | `https://mbasonny.github.io/mon-iptv/anglophone.m3u` |

### Par thème

| Playlist | Lien |
|---|---|
| **Novelas** | `https://mbasonny.github.io/mon-iptv/novelas.m3u` |
| Sport | `https://mbasonny.github.io/mon-iptv/sport.m3u` |
| Info | `https://mbasonny.github.io/mon-iptv/info.m3u` |
| Films et séries | `https://mbasonny.github.io/mon-iptv/films-series.m3u` |
| Jeunesse | `https://mbasonny.github.io/mon-iptv/jeunesse.m3u` |
| Musique | `https://mbasonny.github.io/mon-iptv/musique.m3u` |
| Documentaires et découverte | `https://mbasonny.github.io/mon-iptv/documentaires.m3u` |
| Divertissement | `https://mbasonny.github.io/mon-iptv/divertissement.m3u` |
| Religion | `https://mbasonny.github.io/mon-iptv/religion.m3u` |
| HD seulement (720p et plus) | `https://mbasonny.github.io/mon-iptv/hd.m3u` |

Le nombre de chaînes de chaque playlist est affiché sur la [page](https://mbasonny.github.io/mon-iptv/) et dans [`playlists/stats.json`](playlists/stats.json).

> **Liens de secours** (si GitHub Pages est indisponible) : les mêmes fichiers existent dans le dépôt,
> par exemple `https://raw.githubusercontent.com/mbasonny/mon-iptv/main/playlists/cameroun.m3u`.
> Les anciens liens `playlist_afrique.m3u` et `playlist_bouquet.m3u` continuent de fonctionner.

---

## Application Android AutereTv (téléphone et box Android TV)

Application **gratuite, open source et sans publicité**, développée par **Sonny Mba** (mbasonny@gmail.com).
Quatre onglets :

- **Accueil** : présentation et accès direct à la TV.
- **TV** : les chaînes de la catégorie choisie, groupées par thème, avec recherche, favoris et récents.
  Lecteur avec chaîne précédente / suivante, pause, muet, format d'image, plein écran et favori.
- **Réglages** : choisir sa catégorie (Tout, Afrique, Cameroun, Europe, Francophone…), utiliser
  sa propre liste IPTV par lien M3U, abonnements officiels (chaînes payantes), et **Réinitialiser**.
  Les choix restent enregistrés jusqu'à la réinitialisation.
- **À propos** : contact, code source, et dons (Interac ou PayPal) pour soutenir le projet.

**Lien de téléchargement (toujours la dernière version) :**

```
https://github.com/mbasonny/mon-iptv/releases/latest/download/mon-iptv.apk
```

| Appareil | Installation |
|---|---|
| Téléphone Android | Ouvre le lien, télécharge, puis autorise « Installer des applis inconnues » quand Android le demande. |
| Box Android TV, Google TV, Fire TV | Installe l'appli gratuite **Downloader** (Play Store / Amazon), tape le lien ci-dessus, installe. Autorise Downloader dans *Paramètres → Sécurité → Sources inconnues* si demandé. |

L'appli lit ses listes sur GitHub Pages : elle suit les mises à jour quotidiennes sans réinstallation,
et garde une copie sur l'appareil pour s'ouvrir instantanément, même hors ligne.

Télécommande : flèches pour naviguer, OK pour ouvrir, **haut/bas pendant la lecture pour zapper**
(quand les commandes sont masquées), OK pour afficher les commandes, touche **Menu** (ou appui long au toucher) pour ajouter aux favoris.

Code : [`android/`](android/) (Kotlin, Jetpack Compose, Media3 ExoPlayer). Nouvelle version :
`git tag app-v2.0.1 && git push origin app-v2.0.1` (le workflow *Application Android* teste, signe et publie l'APK).

---

## Installer en 1 minute

| Appareil | Application conseillée | Où coller le lien |
|---|---|---|
| Android TV, Google TV, Fire TV Stick, box Android | **TiviMate**, **OTT Navigator** | Ajouter une playlist → Lien M3U |
| Samsung, LG | **IPTV Smarters**, **Smart IPTV**, **SS IPTV** | M3U URL / Load your playlist |
| Téléphone Android | **OTT Navigator**, **IPTV Smarters** | Ajouter une playlist → URL |
| iPhone, iPad, Apple TV | **IPTVX**, **GSE Smart IPTV** | Add playlist → URL |
| Ordinateur | **VLC** | Média → Ouvrir un flux réseau |
| Kodi | extension **PVR IPTV Simple Client** | Emplacement : URL distante |

Astuce télé : ouvre la page sur ton téléphone, affiche le **QR code** d'une playlist, et utilise
l'option « scanner / envoyer depuis le téléphone » de ton application, ou envoie-toi le lien.

### Pour une lecture fluide et stable

1. **Prends une playlist ciblée** (Cameroun, Afrique, Novelas…) : moins de chaînes, chargement plus rapide.
2. **Mise à jour automatique de la playlist : une fois par jour**. Les liens changent, la playlist suit.
3. **Tampon (buffer) : moyen ou grand** dans les réglages du lecteur.
4. **Décodeur matériel (HW)** si l'image saccade ; logiciel (SW) si l'écran reste noir.
5. **Guide des programmes (EPG)** : déjà déclaré dans les playlists qui en ont un, rien à configurer.

---

## Comment c'est construit

Chaque jour à 4 h 17 (UTC), GitHub Actions lance [`iptvbuild`](iptvbuild/) :

```mermaid
flowchart LR
  A[iptv-org<br/>~19 000 flux] --> C[Fusion<br/>dédoublonnage]
  B[Free-TV/IPTV<br/>~2 000 flux] --> C
  C --> D[Exclusions<br/>payant, adulte,<br/>liste noire]
  D --> E[Vérification<br/>de chaque flux]
  E --> F[Meilleur flux<br/>par chaîne]
  F --> G[20 playlists M3U<br/>+ page web]
  G --> H[GitHub Pages]
```

- **Vérification réelle des flux** : chaque lien est ouvert ; pour un flux HLS, la playlist et une
  variante vidéo sont lues (un flux qui répond mais ne contient pas d'image est écarté). Deuxième
  essai, plus patient, pour les échecs passagers.
- **Le flux le plus rapide gagne** : quand une chaîne a plusieurs liens, on garde celui qui marche,
  qui répond le plus vite, en 720p/1080p de préférence, en HTTPS, diffusé 24 h sur 24.
- **Stabilité** : une chaîne qui marchait il y a moins de 3 jours reste dans la liste pendant une
  panne passagère, pour ne pas disparaître de la télé d'un jour à l'autre
  ([`playlists/historique.json`](playlists/historique.json)).
- **Chaînes bloquées hors de leur pays** : le serveur de vérification est aux États-Unis. Une chaîne
  qui refuse les connexions américaines (code 403) peut très bien marcher en Afrique ou en Europe :
  elle est gardée dans les playlists Afrique, Afrique francophone et Cameroun, avec un point orange sur la page.
- **Compatibilité** : `User-Agent` et `Referer` nécessaires à certaines chaînes sont transmis
  (`http-user-agent`, `http-referrer`, `#EXTVLCOPT`), logos (`tvg-logo`) et identifiants EPG (`tvg-id`) inclus.
- **Sécurité** : si moins de 200 chaînes sortent (panne d'une source), la publication est annulée et
  la veille reste en ligne.

### Sources (gratuites et publiques)

| Source | Contenu |
|---|---|
| [iptv-org/iptv](https://github.com/iptv-org/iptv) + [API](https://github.com/iptv-org/api) | La plus grande base communautaire de chaînes diffusées publiquement : pays, langues, catégories, logos, et une liste noire juridique (chaînes retirées à la demande des ayants droit). |
| [Free-TV/IPTV](https://github.com/Free-TV/IPTV) | Chaînes gratuites en clair, sélectionnées à la main (chaînes publiques européennes surtout). |
| [epgshare01](https://epgshare01.online/) | Guides des programmes (EPG). |
| [umpirsky/country-list](https://github.com/umpirsky/country-list) | Noms des pays en français. |

Autres sources examinées et non retenues : les listes `i.mjh.nz` (Pluto, Samsung TV Plus…) ne
publient plus de M3U ; les chaînes Pluto TV, Samsung TV Plus, Plex et Rakuten gratuites présentes
dans iptv-org sont déjà incluses.

---

## Chaînes payantes : Canal+ Afrique, Novelas TV, beIN…

Ces chaînes **ne sont pas dans les playlists** et ne le seront pas : elles ne sont pas diffusées
gratuitement, et les « listes M3U Canal+ » qu'on trouve en ligne sont des rediffusions pirates
(coupures fréquentes, et illégales).

**Payer un abonnement ne donne pas de lien M3U** : Canal+, beIN, DStv ou StarTimes ne fournissent
pas de lien à coller dans une application IPTV. Quand tu t'abonnes, les chaînes s'ouvrent dans
**leur application officielle**, sur la même télé ou le même téléphone :

| Abonnement | Contient | Application |
|---|---|---|
| [CANAL+ Afrique](https://www.canalplus-afrique.com/) | A+, Novelas TV, Nollywood TV, CANAL+ Sport, chaînes camerounaises du bouquet | **myCANAL** (Android TV, téléphone, web) |
| [beIN SPORTS CONNECT](https://connect.beinsports.com/) | beIN SPORTS | **beIN CONNECT** |
| [DStv Stream](https://www.dstv.com/) | SuperSport, Africa Magic | **DStv** |
| [StarTimes ON](https://www.startimestv.com/) | chaînes africaines, novelas doublées, sport | **StarTimes ON** |

C'est la même section que « Abonnements officiels » sur la [page](https://mbasonny.github.io/mon-iptv/#abonnements).
Alternatives gratuites déjà dans les playlists : novelas de Pluto TV, Tlnovelas, Frequence Novelas,
Novela Channel… (voir `novelas.m3u`).

---

## Personnaliser

Tout se règle dans [`config/`](config/), sans toucher au code :

- [`playlists.yaml`](config/playlists.yaml) : ajouter une playlist. Filtres : `regions`, `countries`,
  `languages`, `categories`, `name_regex`, `min_quality`, `keep_geo`, et `group_by` pour les dossiers.
  Exemple, une playlist Sénégal + Côte d'Ivoire :
  ```yaml
  - file: senegal-cote-divoire.m3u
    title: Sénégal et Côte d'Ivoire
    countries: [SN, CI]
    group_by: country
    keep_geo: true
  ```
- [`regions.yaml`](config/regions.yaml) : régions, libellés des thèmes et des langues.
- [`exclusions.yaml`](config/exclusions.yaml) : chaînes et bouquets payants exclus, domaines bloqués.
- [`abonnements.yaml`](config/abonnements.yaml) : la section des abonnements officiels.

Pousse la modification sur `main` : le workflow reconstruit tout automatiquement.
Pour lancer une mise à jour à la main : onglet **Actions** → *Mise à jour des playlists* → **Run workflow**.

## Lancer en local

```bash
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt
pytest -q                                          # tests hors ligne
python -m iptvbuild.build --out site_dist          # complet, 5 à 15 min
python -m iptvbuild.build --out site_dist --no-check   # rapide, sans vérification
python -m http.server -d site_dist 8000            # puis http://localhost:8000
```

## Stack technique

| Élément | Choix |
|---|---|
| Générateur | Python 3.12, `aiohttp` (vérification asynchrone de ~20 000 flux, 100 en parallèle), `PyYAML`, `segno` (QR codes SVG) |
| Page | HTML/CSS/JS sans framework, une seule page, responsive, mode sombre, `hls.js` chargé à la demande pour l'aperçu |
| Automatisation | GitHub Actions (cron quotidien, tests, build, commit des playlists) |
| Hébergement | GitHub Pages (CDN, HTTPS) + copie des fichiers dans le dépôt |
| Tests | `pytest` (filtres, exclusions, choix du meilleur flux, format M3U, HLS, période de grâce) ; JUnit côté Android |
| Application | Kotlin 2.0, Jetpack Compose, Media3 ExoPlayer (HLS, en-têtes), OkHttp, DataStore, Coil ; minSdk 23 ; un APK téléphone + TV |

## Auteur et licence

Développé par **Sonny Mba** · mbasonny@gmail.com.
Code sous [licence MIT](LICENSE) : libre de l'utiliser, le copier et le modifier. Gratuit, sans publicité.

## Mentions légales

Ce dépôt **n'héberge aucune vidéo** : il contient des liens vers des flux que les chaînes diffusent
elles-mêmes publiquement, repris de projets communautaires publics. Aucun contenu payant n'y est
ajouté. Si tu es ayant droit et qu'une chaîne ne devrait pas apparaître, ouvre une
[issue](https://github.com/mbasonny/mon-iptv/issues) : elle sera retirée via `config/exclusions.yaml`.

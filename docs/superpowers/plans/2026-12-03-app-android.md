# Application Android « Mon IPTV » Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un APK unique (téléphone + Android TV) qui ouvre directement les playlists de mon-iptv, les lit avec ExoPlayer, et renvoie vers les plateformes officielles pour les chaînes payantes.

**Architecture:** Le générateur Python publie deux JSON en plus des `.m3u` (`app/index.json`, `app/abonnements.json`). L'appli Kotlin/Compose lit ces JSON et les `.m3u` depuis GitHub Pages, garde une copie sur disque (affichage immédiat, rafraîchissement en arrière-plan), et lit les flux avec Media3 ExoPlayer. Logique pure (parseur, filtres, zapping, choix d'intent) séparée de l'UI et testée en JVM.

**Tech Stack:** Kotlin 2.0.21, AGP 8.7.3, Gradle 8.11.1 (wrapper), compileSdk/targetSdk 35, minSdk 23, Jetpack Compose (BOM 2024.12.01, Material3), `androidx.tv:tv-material` 1.0.0, Media3 1.5.1 (exoplayer, exoplayer-hls, datasource-okhttp, ui), OkHttp 4.12.0, kotlinx-serialization-json 1.7.3, Coil 2.7.0, DataStore Preferences 1.1.1, JUnit 4.13.2, OkHttp MockWebServer 4.12.0, kotlinx-coroutines-test 1.9.0.

**Spec:** `docs/superpowers/specs/2026-12-03-app-android-design.md`

## Global Constraints

- Paquet : `io.github.mbasonny.moniptv` ; nom affiché : « Mon IPTV ».
- URL de base : `https://mbasonny.github.io/mon-iptv/` (constante unique `BASE_URL` dans `Config.kt`).
- Un seul APK : `android.software.leanback` et `android.hardware.touchscreen` déclarés `required="false"` ; activité principale avec `LAUNCHER` **et** `LEANBACK_LAUNCHER` ; `android:banner` 320×180.
- Tout est utilisable au D-pad : chaque élément cliquable reçoit le focus, focus visible (contour 3 dp couleur accent `#FFB020`).
- Aucun paiement dans l'appli, aucune chaîne payante dans le lecteur.
- Aucun secret dans le dépôt : keystore et mots de passe uniquement dans les secrets GitHub (`KEYSTORE_B64`, `KEYSTORE_PASSWORD`).
- Textes de l'interface en français.
- APK publié sous le nom fixe `mon-iptv.apk` dans GitHub Releases (lien stable `https://github.com/mbasonny/mon-iptv/releases/latest/download/mon-iptv.apk`).

## Review Focus

- Pas de réseau au démarrage (box qui démarre avant le Wi-Fi) : l'appli affiche la dernière copie sur disque et un bandeau « Hors ligne », jamais un écran vide ni un plantage. → test `PlaylistRepositoryTest.serves_cache_when_offline` (Task 3).
- Flux mort ou bloqué dans le pays : le lecteur montre « Chaîne indisponible pour le moment » et haut/bas zappe toujours ; pas de boucle infinie d'essais (2 nouvelles tentatives max). → test `ZapperTest.retry_budget_is_two` (Task 6).
- Grosse playlist (`tout.m3u`, ~10 600 chaînes, 2,8 Mo) : analyse hors du thread UI, en moins d'1 s sur JVM. → test `M3uParserTest.parses_10k_entries_fast` (Task 2).
- Ligne M3U incomplète (`#EXTINF` sans URL, attributs entre guillemets contenant des virgules, fins de ligne `\r\n`) : entrée ignorée ou bien lue, jamais d'exception. → tests `M3uParserTest.commas_in_quoted_attrs`, `skips_extinf_without_url`, `handles_crlf` (Task 2).
- Appli officielle absente (myCANAL non installé) : « Regarder » ouvre le Play Store ; sans Play Store (certaines box), ouvre la page web. → test `SubscriptionIntentsTest.falls_back_to_web` (Task 7).

---

## File Structure

```
iptvbuild/build.py                  + écriture de app/index.json et app/abonnements.json
config/abonnements.yaml             + champs app_name, app_package, (pay_url)
site/index.html                     + bloc « Télécharger l'appli » (bouton + QR)
tests/test_build.py                 + test des JSON de l'appli
android/
  settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/wrapper/*, gradlew
  app/build.gradle.kts
  app/src/main/AndroidManifest.xml
  app/src/main/res/{mipmap-*,drawable/banner.png,values/strings.xml,values/themes.xml}
  app/src/main/java/io/github/mbasonny/moniptv/
    Config.kt                      BASE_URL, timeouts
    data/Models.kt                 Channel, PlaylistInfo, Subscription
    data/M3uParser.kt              texte M3U -> List<Channel>
    data/PlaylistRepository.kt     réseau + cache disque
    data/UserPrefs.kt              favoris + récents (DataStore)
    domain/ChannelFilter.kt        recherche + filtres pays/thème
    domain/Zapper.kt               chaîne suivante/précédente + budget d'essais
    domain/SubscriptionIntents.kt  choix appli / Play Store / web
    ui/MainActivity.kt             navigation entre écrans
    ui/HomeScreen.kt, ui/ChannelsScreen.kt, ui/SubscriptionsScreen.kt, ui/Focus.kt
    player/PlayerActivity.kt       ExoPlayer plein écran + touches
  app/src/test/java/io/github/mbasonny/moniptv/   tests JVM
.github/workflows/android.yml       build + signature + Release sur tag app-v*
```

---

### Task 1: Données de l'appli publiées par le générateur

**Files:**
- Modify: `iptvbuild/build.py` (fonction `write_site`), `config/abonnements.yaml`, `site/index.html`
- Test: `tests/test_build.py`

**Interfaces:**
- Produces: `site_dist/app/index.json` = `{"updated": str, "playlists": [{"file", "title", "description", "count", "url"}]}` (sans les `legacy`) ; `site_dist/app/abonnements.json` = liste de `{"name", "includes", "where", "how", "url", "app_name", "app_package"}` (`app_package` peut être `null`).

- [ ] **Step 1: Write the failing test** `test_app_json_written(tmp_path)` : appelle `build.write_app_json(tmp_path, pls, stats, subs)` avec 2 playlists dont une `legacy` ; assert `index.json` contient 1 playlist, clés exactes ci-dessus, et `abonnements.json` garde `app_package` à `None` quand absent du YAML.
- [ ] **Step 2: Run** `./.venv/bin/pytest -q tests/test_build.py::test_app_json_written` → FAIL (`write_app_json` absent).
- [ ] **Step 3: Implement** `write_app_json(out: Path, pls: list[dict], stats: dict, subs: list[dict]) -> None`, appelée depuis `write_site`. Dans `abonnements.yaml`, ajouter `app_name` (myCANAL, beIN CONNECT, DStv, StarTimes ON, Pluto TV) et `app_package` uniquement pour les identifiants vérifiés sur la fiche Play Store (laisser absent sinon). Dans `site/index.html`, section « L'application Android » avec bouton vers le lien stable de l'APK, QR code (généré par `qr_svg` et passé dans `DATA.app_qr`), et 3 lignes d'installation via **Downloader**.
- [ ] **Step 4: Run** `./.venv/bin/pytest -q` → tout PASS ; `--no-check` produit `site_dist/app/*.json`.
- [ ] **Step 5: Commit** `feat(app): index et abonnements JSON pour l'appli Android`

### Task 2: Projet Android + modèles + parseur M3U

**Files:**
- Create: arborescence `android/` (Gradle, manifest, ressources), `data/Models.kt`, `data/M3uParser.kt`, `Config.kt`
- Test: `android/app/src/test/java/io/github/mbasonny/moniptv/M3uParserTest.kt`

**Interfaces:**
- Produces:
  - `data class Channel(val name: String, val url: String, val logo: String?, val group: String, val tvgId: String?, val country: String?, val userAgent: String?, val referrer: String?)` ; `val id: String get() = url`
  - `data class PlaylistInfo(val file: String, val title: String, val description: String, val count: Int, val url: String)` (`@Serializable`)
  - `data class Subscription(val name: String, val includes: String, val where: String, val how: String, val url: String, val appName: String?, val appPackage: String?)` (`@Serializable`, `@SerialName("app_name")` etc.)
  - `object M3uParser { fun parse(text: String): List<Channel> }`

- [ ] **Step 1: Scaffold** le projet (contraintes globales : paquet, minSdk 23, leanback/touchscreen non requis, deux catégories launcher, bannière, thème sombre). Wrapper Gradle 8.11.1 ; `local.properties` avec `sdk.dir=/home/sonny/Android/Sdk` (ignoré par git).
- [ ] **Step 2: Write the failing tests** dans `M3uParserTest` :
  - `parses_attributes` : une entrée avec `tvg-id="CRTV.cm"`, `tvg-logo`, `tvg-country="CM"`, `group-title="Info"`, nom `CRTV News (1080p)` → champs égaux.
  - `reads_headers_from_attrs_and_extvlcopt` : `http-referrer` en attribut, `#EXTVLCOPT:http-user-agent=UA/1` → `referrer` et `userAgent` remplis.
  - `commas_in_quoted_attrs` : `group-title="Films, séries"` → `group == "Films, séries"`, nom correct.
  - `skips_extinf_without_url`, `handles_crlf`, `missing_group_is_autres` (`group == "Autres"`).
  - `parses_10k_entries_fast` : 10 000 entrées générées → taille 10 000, durée < 1000 ms.
- [ ] **Step 3: Run** `cd android && ./gradlew :app:testDebugUnitTest` → FAIL.
- [ ] **Step 4: Implement** `M3uParser.parse` : une passe ligne par ligne ; attributs par regex `([\w-]+)="([^"]*)"` ; nom = texte après la première virgule **hors guillemets**.
- [ ] **Step 5: Run** tests → PASS ; `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `feat(android): projet, modèles et parseur M3U`

### Task 3: Dépôt de données (réseau + cache disque)

**Files:**
- Create: `data/PlaylistRepository.kt`
- Test: `PlaylistRepositoryTest.kt` (MockWebServer, dossier temporaire)

**Interfaces:**
- Consumes: `M3uParser.parse`, `PlaylistInfo`, `Subscription`.
- Produces: `class PlaylistRepository(client: OkHttpClient, cacheDir: File, baseUrl: String)` avec
  - `fun cachedIndex(): List<PlaylistInfo>?`, `suspend fun refreshIndex(): Result<List<PlaylistInfo>>`
  - `fun cachedChannels(file: String): List<Channel>?`, `suspend fun refreshChannels(file: String): Result<List<Channel>>`
  - `fun cachedSubscriptions(): List<Subscription>?`, `suspend fun refreshSubscriptions(): Result<List<Subscription>>`
  - `refresh*` écrit le fichier dans `cacheDir` puis renvoie le contenu ; en cas d'échec, `Result.failure` et le cache reste intact.

- [ ] **Step 1: Write the failing tests** : `downloads_and_caches_index` ; `serves_cache_when_offline` (serveur arrêté après un premier succès → `cachedIndex()` non nul, `refreshIndex()` en échec) ; `failed_refresh_keeps_old_cache` (réponse 500) ; `channels_parsed_from_m3u`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** (écriture atomique : fichier `.tmp` puis renommage ; timeouts de `Config`). **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(android): dépôt des playlists avec cache disque`

### Task 4: Favoris, récents, filtres

**Files:**
- Create: `data/UserPrefs.kt`, `domain/ChannelFilter.kt`
- Test: `ChannelFilterTest.kt`, `UserPrefsTest.kt` (DataStore sur fichier temporaire)

**Interfaces:**
- Produces:
  - `class UserPrefs(store: DataStore<Preferences>)` : `val favorites: Flow<List<Channel>>`, `suspend fun toggleFavorite(c: Channel)`, `val recents: Flow<List<Channel>>`, `suspend fun addRecent(c: Channel)` (20 max, plus récent d'abord, sans doublon) — chaînes sérialisées en JSON.
  - `object ChannelFilter { fun apply(list: List<Channel>, query: String, group: String?): List<Channel>; fun groups(list: List<Channel>): List<String> }` — recherche sans accents ni casse sur `name`, `group` exact.

- [ ] **Step 1: Write the failing tests** : `search_ignores_accents_and_case` (« tele » trouve « Télé Sud ») ; `group_filter_exact` ; `groups_sorted_unique` ; `recents_capped_at_20_no_duplicates` ; `toggle_favorite_twice_removes`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(android): favoris, récents et filtres`

### Task 5: Écrans Accueil et Chaînes (téléphone + télécommande)

**Files:**
- Create: `ui/MainActivity.kt`, `ui/HomeScreen.kt`, `ui/ChannelsScreen.kt`, `ui/Focus.kt`
- Test: `ui/` compilé par `assembleDebug` ; vérification manuelle sur émulateur TV et téléphone (Step 4).

**Interfaces:**
- Consumes: `PlaylistRepository`, `UserPrefs`, `ChannelFilter`.
- Produces: `PlayerActivity.start(context: Context, playlistFile: String?, channels: List<Channel>, index: Int)` appelé au clic (la liste passe par un singleton en mémoire `PlayQueue`, pas par l'Intent).

- [ ] **Step 1: Accueil** : tuiles des playlists (titre + nombre), puis rangées « Favoris », « Récents », tuile « Chaînes payantes ». Affiche le cache tout de suite, rafraîchit en fond, bandeau « Hors ligne » si `refreshIndex()` échoue.
- [ ] **Step 2: Chaînes** : barre de recherche, rangée de puces des groupes (`ChannelFilter.groups`), grille adaptative (logo Coil + nom). Appui long / touche Menu = favori. `Modifier.focusBorder()` dans `Focus.kt` pour le contour de focus.
- [ ] **Step 3: Build** `./gradlew :app:assembleDebug` → SUCCESS.
- [ ] **Step 4: Vérifier** sur émulateur Android TV (image système `android-35;google_atv;x86_64` si disponible, sinon téléphone) : tout l'accueil et la grille se parcourent aux flèches, OK ouvre, Retour revient. Captures dans le scratchpad.
- [ ] **Step 5: Commit** `feat(android): écrans accueil et chaînes`

### Task 6: Lecteur ExoPlayer et zapping

**Files:**
- Create: `player/PlayerActivity.kt`, `domain/Zapper.kt`
- Test: `ZapperTest.kt`

**Interfaces:**
- Produces: `class Zapper(size: Int, start: Int) { val index: Int; fun next(): Int; fun previous(): Int; fun onError(): Boolean /* true = réessayer */; fun onPlaying() }` — bouclage aux extrémités ; 2 nouvelles tentatives max par chaîne, remises à zéro au changement de chaîne ou à la lecture.

- [ ] **Step 1: Write the failing tests** : `next_wraps_around`, `previous_wraps_around`, `retry_budget_is_two`, `budget_resets_on_zap`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** `Zapper`, puis `PlayerActivity` : `OkHttpDataSource.Factory` avec `User-Agent`/`Referer` de la chaîne, `HlsMediaSource` pour `.m3u8` sinon `ProgressiveMediaSource` ; `DefaultLoadControl` tampon 15 s min / 50 s max / 2,5 s pour démarrer ; plein écran immersif, écran allumé ; touches `DPAD_UP`/`CHANNEL_UP` = suivante, `DPAD_DOWN`/`CHANNEL_DOWN` = précédente, `DPAD_CENTER` = bandeau infos 3 s ; balayage vertical au toucher = zapping ; erreur → `onError()` ? `prepare()` après 2 s : message « Chaîne indisponible pour le moment » ; `UserPrefs.addRecent` à la lecture.
- [ ] **Step 4: Run** tests → PASS ; vérifier sur émulateur avec `cameroun.m3u` : lecture, zapping, chaîne morte affiche le message.
- [ ] **Step 5: Commit** `feat(android): lecteur plein écran et zapping`

### Task 7: Écran « Chaînes payantes »

**Files:**
- Create: `ui/SubscriptionsScreen.kt`, `domain/SubscriptionIntents.kt`
- Test: `SubscriptionIntentsTest.kt`

**Interfaces:**
- Produces: `sealed interface Target { data class LaunchApp(val pkg: String); data class Store(val uri: String); data class Web(val url: String) }` et `object SubscriptionIntents { fun watch(s: Subscription, isInstalled: (String) -> Boolean, hasStore: Boolean): Target; fun subscribe(s: Subscription): Target.Web }`.
  - `watch` : paquet connu et installé → `LaunchApp` ; sinon Play Store présent → `Store("market://details?id=$pkg")` ou, sans paquet, `Store("market://search?q=${appName}")` ; sinon `Web(s.url)`.

- [ ] **Step 1: Write the failing tests** : `launches_installed_app`, `opens_store_when_missing`, `searches_store_without_package`, `falls_back_to_web`, `subscribe_opens_official_page`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** + écran : cartes (nom, contenu, pays, « Le paiement se fait sur la plateforme du fournisseur »), boutons **S'abonner** et **Regarder** focusables. `<queries>` dans le manifest pour les paquets listés (Android 11+).
- [ ] **Step 4: Run** tests → PASS ; build OK.
- [ ] **Step 5: Commit** `feat(android): chaînes payantes vers les plateformes officielles`

### Task 8: Signature, publication et documentation

**Files:**
- Create: `.github/workflows/android.yml`
- Modify: `android/app/build.gradle.kts` (signingConfig depuis variables d'environnement), `README.md`, `.gitignore` (`*.jks`, `local.properties`, `android/build`, `android/app/build`, `.gradle`)

- [ ] **Step 1:** Générer `mon-iptv-release.jks` **hors du dépôt** (`~/.android-keys/`) ; `gh secret set KEYSTORE_B64` et `KEYSTORE_PASSWORD`. Dire à l'utilisateur où est la clé et qu'il doit la sauvegarder (sans elle, plus de mise à jour possible).
- [ ] **Step 2:** Workflow : sur tag `app-v*` et `workflow_dispatch`, JDK 21, `./gradlew :app:testDebugUnitTest :app:assembleRelease`, renommer en `mon-iptv.apk`, `gh release create` avec l'APK.
- [ ] **Step 3: Vérifier** : `./gradlew :app:assembleRelease` en local avec les variables → `apksigner verify` OK ; `aapt2 dump badging` montre `leanback-launchable-activity` et `launchable-activity`.
- [ ] **Step 4:** README : section « Application Android » (lien stable, Downloader sur box, « Sources inconnues »). Tag `app-v1.0.0`, push, run vert, lien de téléchargement répond 200.
- [ ] **Step 5: Commit** `ci(android): APK signé publié dans les Releases`

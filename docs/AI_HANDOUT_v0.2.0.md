# RetroPortal Android — AI Handout, Stand `v0.2.0` + Bugfixes (nicht veröffentlicht)

**Erstellt:** 2026-12-21
**Version im Code:** `0.2.0` (`versionCode 2`, `app/build.gradle.kts`); die Bugfixes unten sind **noch nicht** als neue Version markiert
**Letzte Code-Commits:** `74a9e63` („Fix game launching, screen capture, overlay controls and focus on handhelds“) `b71819d` („Fix focus restore, stable list keys, RetroArch SAF paths and overlay feedback“) und `c7dfb2f` („Redesign control center and in-game overlay to match the themes“), alle auf `main`
**Lokaler Projektordner:** `/home/jack/Documents/RetroPortal Android` (GitHub `hagvalfar/RetroPortal-Android`)
**Sprache/Technik:** Kotlin + Jetpack Compose (Material 3, Compose-BOM 2024.12.01, AGP 8.7.3, Kotlin 2.0.21), minSdk 26, targetSdk 35. Ausnahme: das In-Game-Overlay (`overlay/InGameOverlayService.kt`) ist mit klassischen Android-Views gebaut.

---

## 0. Hier weitermachen

**Regeln:**
- Nur lokal committen; Push, Tag und Release nur mit Freigabe des Nutzers.
- Antworten an den Nutzer auf Deutsch.
- Keine persönlichen Daten an externe Dienste.
- `keystore.properties` und `*.keystore` nie committen (beide in `.gitignore`).

**Letzte Anweisung des Nutzers:** „ja committe, in main mergen und Handout aktualisieren“. Ergebnis: Branch `feat/cc-overlay-redesign` (Commit `c7dfb2f` plus dieses Handout) per Fast-Forward in `main` gemergt und gelöscht. Nichts gepusht.

**Vorschlag für den nächsten Schritt:** Rückmeldung des Nutzers zum Redesign (2c) und die Gerätetests aus Abschnitt 3 abwarten, dann die Rest-Bugs aus 4.1 (Backup-Ausschluss, WLAN-SSID), danach Performance (4.2) oder Architektur (4.3).

---

## 1. Gerät und Build-Umgebung

### Anbernic RG477M
- Android 14, Dimensity 8300 (mt6897), 4:3-Display (Screenshot 1280×960).
- Per USB-adb erreichbar, Seriennummer `RG477M02684629`.
- **Oft hängt ein zweites Android-Gerät am PC** (`7007407c0105087215a`), deshalb adb immer mit `-s RG477M02684629` aufrufen.
- Controller-Gerät: `retrogame_joypad`.
- RetroArch: `com.retroarch.aarch64`, Config unter `/storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg`. adb (Nutzer `shell`) darf die Datei auflisten, aber nicht lesen.

**Installiert ist der Debug-Build von `c7dfb2f`.**
- Die App auf dem Gerät war schon vorher mit dem Debug-Schlüssel dieses PCs signiert.
- Das Release-APK (Release-Keystore) lässt sich deshalb nicht drüber installieren: `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.
- Umstieg auf Release nur mit Deinstallation, dabei gehen Einstellungen, Favoriten, Collections und der ROM-Cache verloren. Nur nach Rückfrage beim Nutzer.

### Build
- Benötigt wird ein **vollständiges JDK 17**.
- Auf dem System gibt es nur JDK 25 (zu neu für Gradle 8.10.2: Fehler „25.0.5.1“) und ein JDK 21 ohne `javac`.
- In der Sitzung wurde ein Temurin JDK 17 nur in den Scratchpad geladen. Für dauerhaftes Bauen sollte der Nutzer `openjdk-17-jdk` installieren.
- Befehl: `JAVA_HOME=<jdk17> ./gradlew assembleDebug assembleRelease`.
- **Release-Signierung:** `app/build.gradle.kts` liest `keystore.properties` im Projekt-Root (git-ignoriert; Schlüssel `storeFile`, `storePassword`, `keyAlias`, `keyPassword`) oder die Umgebungsvariablen `RETROPORTAL_KEYSTORE`, `RETROPORTAL_STORE_PASSWORD`, `RETROPORTAL_KEY_ALIAS`, `RETROPORTAL_KEY_PASSWORD`.
  - Ohne diese Angaben signiert der Release-Build mit dem Debug-Schlüssel.
  - Lokal ist `keystore.properties` angelegt. Geprüft: Das Release-APK trägt das Zertifikat `CN=RetroPortal, OU=PortalOS`, SHA-256 `70:AA:ED:8C:…:BA:8D`.
  - **Das alte Passwort steht noch in der Git-Historie** (Commit `a6218a7`, auf GitHub öffentlich). Den Keystore nicht wechseln, sonst brechen Updates bestehender Installationen.
- **CI** (`.github/workflows/build.yml`) baut nur Debug, ist von der Signier-Änderung also nicht betroffen.

---

## 2. Erledigt in dieser Sitzung (`74a9e63`)

| Thema | Was | Gerätetest |
|---|---|---|
| ROM-Start (geräteweiter Scan) | `file://`-URIs gehen als `content://` über einen FileProvider an Standalone-Emulatoren (`res/xml/rom_file_paths.xml`, Authority `${applicationId}.fileprovider`). RetroArch bekommt im Extra `ROM` einen Pfad statt `file:///…`. | ✅ Play startet ein Spiel |
| RetroArch-Controller | Start mit dem Extra `CONFIGFILE` = RetroArchs eigene `retroarch.cfg`. Vorher lud RetroArch eine leere Config ohne Controller-Belegung. | ✅ Controller geht |
| Screenshot/Aufnahme Android 14 | `ScreenCaptureHelper` neu: Einwilligung nur einmal verwendbar, Callback vor `createVirtualDisplay`, **ein** VirtualDisplay pro Projection mit umgeschalteter Surface (ImageReader ↔ MediaRecorder). PNG wird im Hintergrund gespeichert. | ✅ Screenshot geht; Aufnahme vom Nutzer nicht ausdrücklich bestätigt |
| Freigabe direkt im Overlay | Neue `overlay/CaptureConsentActivity` (unsichtbar, eigene leere `taskAffinity`, damit man danach im Spiel bleibt). SHOT/REC öffnen bei fehlender Freigabe den System-Dialog; danach löst `ACTION_CAPTURE_GRANTED` im Service die Aufnahme aus. Der Screenshot aus dem Control Center läuft über `InGameOverlayService.screenshot()`, weil Android einen mediaProjection-FGS verlangt. Ist das Overlay aus, beendet sich der Service nach dem Screenshot wieder (auf Android 14 kommt dann jedes Mal der Dialog). | ✅ |
| Overlay mit Controller | Buttons fokussierbar, 3-dp-Fokusrahmen in Theme-Textfarbe plus Zoom, A löst aus, B/Back schließt, Nintendo-Tausch (`swap_buttons`) beachtet. Edge-Handle und HUD nur, wenn `overlay_enabled`. | ✅ per Hotkey |
| Overlay-Fokus in Compose | `Modifier.overlayFocusTrap(requester)` in `PortalRetroScreen.kt`: setzt den Startfokus (Detail → Play, Control Center → WLAN-Kachel, Suche → Textfeld) und hält den D-Pad-Fokus im Overlay (`focusProperties { exit = Cancel }` + `focusGroup`). Der globale Fokus-Reset pausiert, solange ein Overlay offen ist. | ✅ |
| A wirkte nicht auf „Play“ | Ursache: doppelte Fokus-Ziele `.focusable().clickable()`; `requestFocus` traf das äußere, A kommt nur beim inneren `clickable` an. In `FocusableChip`, `QsWideTile` und `QsLabelTile` das `.focusable()` entfernt. Der Fokusrahmen auf Akzent-Chips nutzt jetzt die Textfarbe (vorher unsichtbar). | ✅ |
| Overlays übereinander | START/SELECT schließen das Detail-Fenster, R2 schließt Control Center und Suche. | ✅ |
| Setup-Wizard | Der Root-Key-Handler ignoriert Tasten während des Onboardings; B/Back geht einen Schritt zurück (mit Nintendo-Tausch); auf Schritt 0 passiert nichts mehr. | ✅ |
| Root-Check | Nur einmal pro App-Start, auf IO, Ergebnis gecacht (`Rg477mHardware.isDeviceRooted`). Keine „Root detected“-Meldung mehr bei jedem `onResume`. | – |
| Signier-Passwort | aus `build.gradle.kts` nach `keystore.properties` verschoben | ✅ Release-Build signiert korrekt |

**Hinweise für den Nutzer, die keine Code-Fehler sind:**
- **RetroArch:** Touch-Overlay an und A/B vertauscht kommen aus seiner `retroarch.cfg`. Er soll in RetroArch umstellen:
  - On-Screen Overlay → Display Overlay aus, oder „Hide Overlay When Controller is Connected“;
  - Input → RetroPad Binds → Port 1 Controls neu belegen;
  - danach Configuration File → Save Current Configuration.
  - Ob er das gemacht hat, ist offen.
- **Hotkey L3+R3:** braucht die Bedienungshilfe „Portal Retro In-Game Hotkey“. Der Nutzer hat sie aktiviert und den Hotkey erfolgreich getestet.
- Vom Nutzer außerdem bestätigt: Aufnahme (REC → STOP), Standalone-Emulator aus dem geräteweiten Scan.

## 2b. Erledigt in Runde 2 (`b71819d`, Bugs aus 4.1)

| Bug (4.1) | Was | Gerätetest |
|---|---|---|
| 1 Theme-Overrides | Alle Tabs, Overlays und der Wizard bekommen `effPalette` statt `palette`. | nur Build |
| 2 Fokus-Verlust | `Modifier.restorableFocus()` an allen Kacheln merkt sich die zuletzt fokussierte Kachel (`LocalLastFocusedTile`). Beim Öffnen eines Overlays wird sie in `FocusMemo.restoreTarget` gesichert (Compose fokussiert beim Schließen sonst automatisch die erste Kachel und überschreibt den Merker). Nach dem Schließen ohne Navigationswechsel wird sie wieder fokussiert, sonst wie bisher das erste Element. | ✅ Home und 3DS-Raster, A geht danach |
| 3 doppelte Fokus-Ziele | Alle 15 restlichen `.focusable()` vor `.clickable` entfernt. Nebenwirkung: Im Touch-Modus ist anfangs nichts markiert; der erste D-Pad-Druck markiert das erste Element. | ✅ |
| 4 Lazy-Keys | Keys ohne Index; doppelte ROMs werden in `RomScanner.scanRoot` und `RomCache` per `distinctBy { it.uri }` entfernt (sonst Absturz durch doppelte Keys). | ✅ rendert |
| 5 Tab-Wechsel | gemeinsame Lambda `navigateToTab(tab)` für Header-Klick und L1/R1 | ✅ |
| 6 `key()` in `forEach` | Collection-Pills und beide Theme-Raster | nur Build |
| 7 RetroArch + SAF | `retroArchRomArg` rechnet `com.android.externalstorage.documents`-URIs per `DocumentsContract.getDocumentId` in Pfade um („primary:“ → interner Speicher, sonst `/storage/<Volume>/…`). | offen |
| 8 UDP Save/Load | `RetroArchUdp.sendWhenRunning` fragt erst `GET_STATUS` (500 ms Timeout). Ergebnis `SENT` / `NO_CONTENT` („no game running“) / `UNREACHABLE` (Hinweis auf Settings → Network → Network Commands). | offen |
| 9 Scaling | Im Framework (`/system_ext/framework/mediatek-framework.jar`) kommen für `switch_resolution_by_mode` nur „Default“ und „Performance“ vor. `SCALING_MODES` entsprechend; Button heißt „RESOLUTION“. Ein alter Wert (Fit 4:3/Stretch) springt beim nächsten Druck auf Default. | offen |
| 10 Overlay | `MainActivity.refreshOverlayTheme()` startet den Service bei Theme-, Store-Theme- und Radius-Wechsel neu an (Handle/HUD übernehmen das Theme sofort). HUD-Palette wird gecacht statt jede Sekunde gelesen; `String.format(Locale.US, …)`. | offen |
| 11 RA-Key (Feld) | beide Eingabefelder mit `PasswordVisualTransformation` | offen |
| 12 Lautstärke | Control Center fragt die Lautstärke alle 400 ms ab, folgt also den Hardware-Tasten. | offen |

Die Debug-Logs `RPFOCUS` sind wieder entfernt.

**Zwischenfall beim Testen:** Ein A-Druck per adb hat die auf Home angepinnte App ARMSX2 (`come.nanodata.armsx2`) gestartet; sie wurde per `am force-stop` beendet. Seitdem vor jedem A-Druck einen Screenshot prüfen.

---

## 2c. Erledigt in Runde 3 (`c7dfb2f`, Redesign aus 4.4)

**Control Center** – neue Datei `ui/screens/ControlCenter.kt` (das alte `QuickSettingsOverlay`, `QsWideTile`, `QsLabelTile` und `QsPillSlider` sind aus `PortalRetroScreen.kt` entfernt; `HintPill`, `StatusIndicators` und `overlayFocusTrap` sind dafür `internal`):
- Zwei Spalten ab 600 dp Breite (links Kacheln in Gruppen Connect `accents[3]` / Device `accents[2]` / Portal `accents[1]`, rechts Helligkeit/Lautstärke, Musik `accents[0]`, Live-Werte), darunter eine scrollbare Spalte.
- Gemeinsame Design-Bausteine in derselben Datei: `PixelStepShape` (gestufte Ecken), `PortalThemePalette.cardShape()`, `onColor(bg)` und `focusRingOn(bg)` (Kontrast nach WCAG statt festem `onAccent`), `Modifier.scanlineOverlay()`.
- Header mit `Build.MODEL`, Theme-Name, Uhr/Akku/WLAN; Fußzeile mit Tastenhinweisen (A/B-Tausch beachtet).
- `CcSlider`: eigener Regler, D-Pad links/rechts rastet auf 10-%-Schritte; am Ende der Skala wird die Taste nicht verbraucht, der Fokus wandert weiter. Pixel-Themes: 10 Blöcke.
- Musik-Karte mit Tracktitel (`BgmPlayer.currentTrackTitle`, als Lambda `bgmTrackTitle` durchgereicht) und Play/Pause/Weiter. „Sys“ ist jetzt die Kachel „Android Settings“.
- Live-Werte (Lautstärke, Track, Temperatur, RAM, Hz) werden alle 400 ms bzw. 2 s abgefragt, Sensoren auf IO.
- Neue Icons: `ic_ui_play`, `ic_ui_pause`, `ic_ui_next`, `ic_ui_settings`.

**In-Game-Overlay** (`InGameOverlayService.kt`, weiterhin Views – bewusst **nicht** auf Compose umgestellt, weil die Controller-Bedienung dort frisch repariert und getestet war):
- `CardDrawable` (abgerundet oder gestufte Pixel-Ecken, je Ecke wählbar, optionaler Akzentbalken oben), `ScanlineDrawable` als Foreground, Schrift Pixelify Sans über `ResourcesCompat.getFont` bei Pixel-Themes.
- Kachelraster mit 2 Spalten (`OvTile`, `makeTile`, `tileGrid`), Gruppen System / RetroArch / Capture; Header mit Uhr und Live-Werten (`panelTick`, jede Sekunde).
- Einschieben von rechts (200 ms) und Scrim bis Alpha 150; `clipChildren = false`, damit der Fokusrahmen nicht abgeschnitten wird.
- HUD farbcodiert (Temperatur ≥ 40 °C `accents[1]`, ≥ 45 °C `accents[0]`, RAM ≥ 85 % `accents[0]`). Die HUD-Kachel schaltet aus → oben links → oben rechts → unten links → unten rechts → aus; Pref `overlay_hud_corner`.
- Edge-Handle blendet nach 4 s auf 30 % aus (`wakeHandle()`, bei Berührung und nach dem Schließen wieder voll).

**Gerätetest:** Control Center und Overlay im Theme Portal und Pixel 16 per Screenshot geprüft; D-Pad-Navigation, Regler-Schritt (67 → 70 %), Overlay-Öffnen über die Kachel, HUD-Ecken. Keine Abstürze. Für den Test wurde das Theme kurz per `run-as … sed` auf `pixel` gestellt und wieder auf `portal` zurückgesetzt, die Helligkeit auf 171 (≈ 67 %) zurückgesetzt.

## 3. Bitte noch auf dem Gerät testen
Die Tests aus Runde 1 (Aufnahme, Hotkey, Wizard, Standalone-Emulator) sind bestätigt. Offen aus Runde 2:
- Save/Load im Overlay mit eingeschalteten Network Commands in RetroArch, einmal mit und einmal ohne laufendes Spiel (Meldung prüfen).
- Spiel aus einem per SAF gewählten Ordner über RetroArch starten.
- Theme oder Ecken wechseln, während das Overlay läuft: Edge-Handle und HUD übernehmen die Farben sofort.
- Ecken/Scanlines in Games, Settings, Detail und Suche sichtbar.
- RESOLUTION-Button im Overlay: wechselt zwischen Default und Performance.
- RA-Key-Feld maskiert; Lautstärke im Control Center folgt den Hardware-Tasten.

Aus Runde 3 (Redesign):
- Gesamteindruck von Control Center und Overlay, auch in hellen Themes (Lesbarkeit der Kacheltexte).
- Edge-Handle blendet im Spiel nach 4 s aus und wird bei Berührung wieder voll sichtbar.
- Musik: Play/Pause/Weiter, Tracktitel wechselt.
- Overlay im laufenden Spiel per Hotkey: Startfokus auf HUD, D-Pad, A, B.

---

## 4. Offen

### 4.1 Bugs
**Noch offen:**
- **RA-API-Key in Backups:** `allowBackup="true"` sichert die SharedPreferences mit dem Key. Lösung: `dataExtractionRules`/`fullBackupContent`, die die Prefs-Datei ausschließen (dann fehlen allerdings alle Einstellungen im Backup) oder den Key in eine eigene, ausgeschlossene Prefs-Datei verschieben.
- **WLAN-SSID** braucht die Standort-Berechtigung und zeigt daher meist nur „On“.
- Unter Android 14 kommt nach jedem Neustart des Overlay-Service erneut der Dialog zur Bildschirmaufnahme (Systemverhalten, nicht behebbar).

**Erledigt in `b71819d` (siehe 2b), ursprüngliche Liste zur Referenz:**
1. **Theme-Overrides (Ecken, Scanlines) gelten nur teilweise.** `effPalette` geht nur an Home, Header und Control Center. Games, Collections, Apps, Settings, Suche, Detail und Wizard bekommen die rohe `palette` (`PortalRetroScreen.kt`, Aufrufe um Zeile 531–840). Lösung: `effPalette` überall übergeben, besser `LocalPortalPalette` als CompositionLocal.
2. **Fokus geht nach jeder Navigation verloren.** Der `LaunchedEffect` um Zeile 243 setzt den Fokus auf das erste Element, auch nach dem Schließen des Detail-Fensters. In langen Listen landet man wieder oben. Lösung: `focusRestorer()` und hochgezogener `LazyGridState`; den Startfokus nur beim ersten Betreten setzen.
3. **Restliche `.focusable().clickable()`-Paare** (ca. 15, z. B. `SystemTileCard`, `SettingsTileCard`, `GameTileCard`, `AppTileCard`, Collection-Pills). Gleiches Risiko wie beim Play-Bug, sobald man dort Fokus per Code setzt. Lösung: gemeinsamer `Modifier.portalFocusTile()`.
4. **Lazy-Keys enthalten den Index** (`"${g.key}#$idx"`, ca. 7 Stellen). Beim Umsortieren gehen Fokus und Item-State verloren.
5. **Tab-Wechsel doppelt implementiert:** Klick auf den Header-Tab setzt `showAndroidGames`, `detailGame` und die Overlays nicht zurück, L1/R1 schon. Ein gemeinsames `navigateTo(tab)` würde das beheben.
6. **`remember` in `forEach` ohne `key()`** (Collection-Pills ~1749, Theme-Raster).
7. **RetroArch mit SAF-Ordner:** `content://`-URIs aus dem SAF-Scan kann RetroArch nicht laden. Funktioniert nur mit dem geräteweiten Scan.
8. **RetroArch-UDP Save/Load** meldet immer „sent“, weil UDP keine Antwort liefert. Besser `GET_STATUS` mit Antwort und Timeout.
9. **Scaling-Werte prüfen:** `SCALING_MODES` = Default/Fit 4:3/Stretch, laut Kommentar erwartet `switch_resolution_by_mode` aber Default/Performance/Native (`Rg477mHardware.kt`). Auf dem Gerät gegenprüfen.
10. **Overlay:**
    - Edge-Handle und HUD übernehmen einen Theme-Wechsel erst nach Neustart des Service.
    - Das HUD liest jede Sekunde die SharedPreferences.
    - `String.format` ohne Locale.
11. **RA-API-Key** steht im Klartext im Eingabefeld (keine `PasswordVisualTransformation`, ca. Zeile 2551 und 3745) und landet über `allowBackup="true"` in Backups.
12. **Sonstiges:**
    - Die WLAN-SSID braucht die Standort-Berechtigung und zeigt daher meist nur „On“.
    - Die Lautstärke im Control Center aktualisiert sich nicht live.
    - Unter Android 14 kommt nach jedem Neustart des Overlay-Service erneut der Dialog zur Bildschirmaufnahme (Systemverhalten).

### 4.2 Performance
- **`setContent` liest alle ~60 States auf oberster Ebene.** Jede Änderung baut `PortalRetroScreen` (≈115 Parameter) komplett neu auf: alle 5 s durch den Gerätestatus und bei jedem Fortschritts-Tick des Cover-Scrapers.
- **Cover:** `BitmapFactory.decodeFile` in voller Auflösung, ohne Cache, bei jedem Scrollen erneut (`GameTileCard`, `RetroListRow`, `GameDetailOverlay`). Lösung: Coil oder `inSampleSize` plus `LruCache`.
- **Main-Thread:**
  - `RomScanner.discoverStorageRoots()` in der Composition (`MainActivity`, `storageRootsCount`);
  - `refreshEmulators()` (PackageManager) in `onResume`;
  - BGM-Ordner bei `CUSTOM`;
  - `hasAnbernicHardware` in der Composition;
  - Suche ohne Debounce, dabei wird der Index bei jedem Tastendruck neu aufgebaut.
- **SAF-Scan** mit `DocumentFile.listFiles()` ist sehr langsam. `DocumentsContract`-Abfragen mit Projection sind deutlich schneller.

### 4.3 Architektur
- `PortalViewModel` mit `UiState` und `onEvent()` statt ~115 Parametern und ~60 `mutableStateOf` in `MainActivity`.
- `PortalRetroScreen.kt` (≈4.400 Zeilen) aufteilen: je ein Tab pro Datei, `SystemTab` (≈950 Zeilen) in Sektionen, Overlays nach `overlays/`, Bausteine nach `components/` (`PortalTile`, `PortalTextField`, `PortalShapes`).
- Strings nach `strings.xml` mit deutscher Übersetzung; momentan ist alles fest Englisch, und `nameDe` der Paletten wird nicht genutzt.
- Version aus `BuildConfig.VERSION_NAME` statt fest „0.2.0“ (2 Stellen); das ungenutzte `HeaderPill` entfernen.

### 4.4 Design: Control Center und Overlay
Umgesetzt in `c7dfb2f` (siehe 2c). Offen bzw. mögliche nächste Schritte:
- Overlay doch noch auf Compose umstellen (`ComposeView` im Service mit Lifecycle- und SavedStateRegistry-Owner), damit es die Bausteine aus `ControlCenter.kt` direkt teilt. Nur mit sorgfältigem Test der Controller-Bedienung.
- Exit-Animation (momentan schließen beide Panels sofort; beim Overlay bewusst, damit Screenshots das Panel nicht mehr erfassen).
- Die Bausteine (`cardShape`, `onColor`, `scanlineOverlay`) auch in den Tabs nutzen, z. B. gestufte Ecken bei Pixel-Themes überall.

### 4.5 Vor einem Release
- `versionCode`/`versionName` erhöhen (z. B. 3 / `0.2.1`), README-Features und Version anpassen.
- Release-APK bauen und mit `keytool -printcert -jarfile` prüfen.
- Push, Tag und GitHub-Release nur nach Freigabe des Nutzers.

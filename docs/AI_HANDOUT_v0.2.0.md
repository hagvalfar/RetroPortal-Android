# RetroPortal Android — AI Handout, Stand `v0.2.0` + Bugfixes (nicht veröffentlicht)

**Erstellt:** 2026-12-21
**Version im Code:** `0.2.0` (`versionCode 2`, `app/build.gradle.kts`); die Bugfixes unten sind **noch nicht** als neue Version markiert
**Letzter Commit:** `74a9e63` auf `main` („Fix game launching, screen capture, overlay controls and focus on handhelds“)
**Lokaler Projektordner:** `/home/jack/Documents/RetroPortal Android` (GitHub `hagvalfar/RetroPortal-Android`)
**Sprache/Technik:** Kotlin + Jetpack Compose (Material 3, Compose-BOM 2024.12.01, AGP 8.7.3, Kotlin 2.0.21), minSdk 26, targetSdk 35. Ausnahme: das In-Game-Overlay (`overlay/InGameOverlayService.kt`) ist mit klassischen Android-Views gebaut.

---

## 0. Hier weitermachen

**Regeln:**
- Nur lokal committen; Push, Tag und Release nur mit Freigabe des Nutzers.
- Antworten an den Nutzer auf Deutsch.
- Keine persönlichen Daten an externe Dienste.
- `keystore.properties` und `*.keystore` nie committen (beide in `.gitignore`).

**Letzte Anweisung des Nutzers:** „nur in main mergen, alles nur lokal, und schreib ein Handout, was ist dann noch offen?“ Ergebnis: Branch `fix/handheld-bugfixes` per Fast-Forward in `main` gemergt und gelöscht. Nichts gepusht.

**Vorschlag für den nächsten Schritt:** zuerst die offenen Bugs aus Abschnitt 4.1 (vor allem Theme-Overrides und Fokus-Wiederherstellung), danach das Redesign von Control Center und Overlay (4.4). Der Nutzer hatte für das Redesign eine visuelle Vorschau in 2–3 Themes angeboten bekommen; darauf hat er noch nicht geantwortet.

---

## 1. Gerät und Build-Umgebung

### Anbernic RG477M
- Android 14, Dimensity 8300 (mt6897), 4:3-Display (Screenshot 1280×960).
- Per USB-adb erreichbar, Seriennummer `RG477M02684629`.
- **Oft hängt ein zweites Android-Gerät am PC** (`7007407c0105087215a`), deshalb adb immer mit `-s RG477M02684629` aufrufen.
- Controller-Gerät: `retrogame_joypad`.
- RetroArch: `com.retroarch.aarch64`, Config unter `/storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg`. adb (Nutzer `shell`) darf die Datei auflisten, aber nicht lesen.

**Installiert ist der Debug-Build von `74a9e63`.**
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
| Overlay mit Controller | Buttons fokussierbar, 3-dp-Fokusrahmen in Theme-Textfarbe plus Zoom, A löst aus, B/Back schließt, Nintendo-Tausch (`swap_buttons`) beachtet. Edge-Handle und HUD nur, wenn `overlay_enabled`. | offen |
| Overlay-Fokus in Compose | `Modifier.overlayFocusTrap(requester)` in `PortalRetroScreen.kt`: setzt den Startfokus (Detail → Play, Control Center → WLAN-Kachel, Suche → Textfeld) und hält den D-Pad-Fokus im Overlay (`focusProperties { exit = Cancel }` + `focusGroup`). Der globale Fokus-Reset pausiert, solange ein Overlay offen ist. | ✅ |
| A wirkte nicht auf „Play“ | Ursache: doppelte Fokus-Ziele `.focusable().clickable()`; `requestFocus` traf das äußere, A kommt nur beim inneren `clickable` an. In `FocusableChip`, `QsWideTile` und `QsLabelTile` das `.focusable()` entfernt. Der Fokusrahmen auf Akzent-Chips nutzt jetzt die Textfarbe (vorher unsichtbar). | ✅ |
| Overlays übereinander | START/SELECT schließen das Detail-Fenster, R2 schließt Control Center und Suche. | ✅ |
| Setup-Wizard | Der Root-Key-Handler ignoriert Tasten während des Onboardings; B/Back geht einen Schritt zurück (mit Nintendo-Tausch); auf Schritt 0 passiert nichts mehr. | offen |
| Root-Check | Nur einmal pro App-Start, auf IO, Ergebnis gecacht (`Rg477mHardware.isDeviceRooted`). Keine „Root detected“-Meldung mehr bei jedem `onResume`. | – |
| Signier-Passwort | aus `build.gradle.kts` nach `keystore.properties` verschoben | ✅ Release-Build signiert korrekt |

**Hinweise für den Nutzer, die keine Code-Fehler sind:**
- **RetroArch:** Touch-Overlay an und A/B vertauscht kommen aus seiner `retroarch.cfg`. Er soll in RetroArch umstellen:
  - On-Screen Overlay → Display Overlay aus, oder „Hide Overlay When Controller is Connected“;
  - Input → RetroPad Binds → Port 1 Controls neu belegen;
  - danach Configuration File → Save Current Configuration.
  - Ob er das gemacht hat, ist offen.
- **Hotkey L3+R3:** Die Bedienungshilfe „Portal Retro In-Game Hotkey“ war auf dem Gerät **nicht aktiviert** (`enabled_accessibility_services` = null). Ohne sie öffnet nur der Wisch-Griff am rechten Rand das Overlay.

---

## 3. Bitte noch auf dem Gerät testen
- Aufnahme im Overlay: REC → STOP. Die Datei muss unter `Movies/RetroPortal/` liegen.
- Zwei Screenshots nacheinander, danach eine Aufnahme (prüft das wiederverwendete VirtualDisplay).
- Overlay per Hotkey öffnen (erst die Bedienungshilfe aktivieren): Startfokus, D-Pad, A, B.
- Spiel mit einem Standalone-Emulator aus dem geräteweiten Scan (PPSSPP, DuckStation, Dolphin …): Wird die ROM über `content://` geladen?
- Setup-Wizard (Settings → System Info → erneut starten): B geht zurück, auf Schritt 0 passiert nichts.

---

## 4. Offen

### 4.1 Bugs (Priorität hoch)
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

### 4.4 Design: Control Center und Overlay (Wunsch des Nutzers, noch nicht begonnen)
**Control Center** (`QuickSettingsOverlay`, ca. Zeile 3880 ff.):
- Im Querformat zwei Spalten: links die Kachel-Gruppen, rechts Slider, Musik-Player und Geräte-Info.
  - Momentan ist es eine Spalte von ~470 dp ohne Scroll, auf 16:9-Handys wird sie abgeschnitten.
- Gruppen auf die 4 Akzentfarben verteilen statt überall `accents[3]`.
  - Die Textfarbe auf Akzent per Luminanz berechnen; ein festes `onAccent` reicht nicht: bei „Mega Black“ wäre `accents[2]` `#B8B8B8` mit weißem Text kaum lesbar.
- Header mit Uhr, Akku, WLAN und Gerätename; Button-Hinweise (Ⓑ Schließen) statt „Close“.
- Pixel-Themes mit gestuften Pixel-Rahmen, Scanlines auch über dem Panel.
- Animation: von oben einschieben, Scrim einblenden.
- Slider: sichtbarer Fokusrahmen, D-Pad in 10-%-Schritten.
- Musik-Player mit Tracktitel und ⏯/⏭ statt „Off/Sys“; einheitliche Schreibweise.

**In-Game-Overlay:**
- Am besten auf Compose umstellen (`ComposeView` im Service mit Lifecycle- und SavedStateRegistry-Owner). Dann teilt es die Bausteine und die Schrift PixelifySans mit dem Control Center; momentan bekommen Pixel-Themes nur `MONOSPACE`.
- Header mit Live-Werten (Hz, RAM, Temperatur, Akku, Uhr) statt „Theme: X“.
- Raster mit 2 Spalten, Einschieben von rechts, Scrim und Scanlines aus der Palette.
- HUD farbcodiert (z. B. Temperatur > 45 °C in `accents[0]`), Ecke wählbar.
- Edge-Handle nach einigen Sekunden auf ~25 % Deckkraft ausblenden.

### 4.5 Vor einem Release
- `versionCode`/`versionName` erhöhen (z. B. 3 / `0.2.1`), README-Features und Version anpassen.
- Release-APK bauen und mit `keytool -printcert -jarfile` prüfen.
- Push, Tag und GitHub-Release nur nach Freigabe des Nutzers.

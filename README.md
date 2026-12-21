<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_portal_logo.png" alt="RetroPortal Logo" width="140" />
</p>

<h1 align="center">RetroPortal Android</h1>

<p align="center">
  <strong>Visuals-first retro gaming Android <code>HOME</code> launcher &amp; emulation frontend in the style of PortalOS / PortalRetro.</strong>
</p>

<p align="center">
  <a href="https://github.com/hagvalfar/RetroPortal-Android/releases/latest"><img src="https://img.shields.io/github/v/release/hagvalfar/RetroPortal-Android?label=latest&color=4895EF" alt="Latest Release"/></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-38B764" alt="Android 8.0+"/>
  <a href="https://ko-fi.com/A3T32CK6UE"><img src="https://img.shields.io/badge/Support-Ko--fi-FF5E5B?logo=kofi" alt="Support on Ko-fi"/></a>
</p>

---

## Features (v0.2.0)

- **Universal Android `HOME` Launcher** — Works on any **Android 8.0+** (`minSdk 26`) handheld, tablet, or phone in landscape (optimized for **4:3** and **16:9+** screens). Can be used as your default Home screen or launched as a normal app.
- **Visuals-First Retro UI & Navigation**
  - **Home Hub** with 3 switchable layouts (*Dashboard*, *Compact Grid*, *Hero Focus*) and individually toggleable widgets (*Hero Summary*, *RetroAchievements Card*, *Rescan Card*, *Pinned Row*, *Continue Playing*, *Collections Strip*, *Quick Systems*, *Bottom Hint Bar*, *Customize Button*).
  - **Systems**, **Collections**, **Android Games** folder (auto-detected via `CATEGORY_GAME`), **Apps**, and **Settings** tabs.
  - **Global Search** (`SELECT`), **Random Game** (`R2`), **Game Detail Quick-Sheet** (*Play / Favorite / Pin to Home / Collections / Play Count*), and a **6-step Guided Setup Wizard** (relaunchable anytime from *Settings → System Info*).
  - Reliable **controller / D-Pad focus routing** with unified `3dp` focus frames and Activity-level global shortcuts (`L1`/`R1` toggleable tab switching, `START`, `SELECT`, `R2`, `B`).
- **25 Audited Themes + Built-in Theme Store**
  - 17 built-in palettes (including real bundled `PixelifySans` in *Pixel 16*, *Portal Clean*, *Sky Breeze*, CRT, LCD, and OLED styles) + **8 installable Theme Store packs** (*Ember Lounge*, *Synthwave 84*, *Midnight OLED*, *Matcha Cozy*, *Paper E-Ink*, *Frost Glass*, *Famicom Gold*, *Cyber Mint*).
  - Global **Corner Radius** & **CRT Scanlines** overrides, plus Play Store **Custom Icon Packs** (Nova, Lawnchair, ADW, GO, Apex).
- **Theme-Adaptive Control Center & In-Game Overlay**
  - **23 crisp theme-tinted VectorDrawable icons** across both the Control Center (`START` or tap the clock/battery pill) and the floating In-Game Overlay.
  - Right-edge **touch swipe handle**, configurable global in-game hotkey (`L3+R3` / `F10` / `SELECT+START`), live HUD (`Hz / RAM% / Temp°C`), **RetroArch UDP Save/Load State**, **PNG Screenshots** (`Pictures/RetroPortal/`), and **MP4 Screen Recording** (`Movies/RetroPortal/`).
  - Automatic **Anbernic hardware controls** (*Power / Fan / Scaling* via `WRITE_SETTINGS`) on supported Anbernic Android handhelds, plus root-gated RGB LED controls.
- **ROM Library & Emulators**
  - **Device-wide recursive ROM scanner** (internal storage + microSD, 3 levels deep) or manual **SAF** folder selection with persistent JSON cache (`rom_cache.json`).
  - Multilingual **`libretro-thumbnails` Cover Scraper**, **Auto-Hide Empty Systems**, and manual Hide / 1-tap *Show Hidden*.
  - Per-system emulator picker: **ARMSX2** (PS2), **Dolphin** (GC/Wii), **Azahar / Lime3DS / Citra** (3DS), **M64Plus FZ** (N64), **Yaba Sanshiro 2** (Saturn), **Vita3K**, **PPSSPP**, **DuckStation**, **Flycast**, **DraStic / melonDS**, **RetroArch**, plus standalone **EasyRPG**, **JoiPlay**, **GameNative**, and **DroidDeck**.
- **Extras**
  - **RetroAchievements** Web API integration (score, softcore score, rank, motto).
  - **Custom Collections** with default & user-created lists.
  - **100 bundled PortalOS BGM tracks** across multiple styles + custom `/BGM/` folder + launch jingle.
  - **Nintendo A/B & X/Y button swap** and haptic feedback toggle.

---

## Installation

1. Download **`RetroPortal-v0.2.0-release.apk`** from the [Releases page](https://github.com/hagvalfar/RetroPortal-Android/releases/latest) (recommended — signed, R8-minified, smaller).
2. Sideload the APK on your Android 8.0+ device.
3. Follow the built-in **6-step Setup Wizard** (optional: set **RetroPortal** as your *Default Home App* in Android Settings).

> *Note:* To use the **In-Game Overlay**, **Screenshot / Video Recording**, or **In-Game Hotkey**, grant the requested permissions once under **Settings → Overlay & HUD**.

---

## Building from Source

Requires **JDK 17** and **Android SDK 35** (or Android Studio):

```bash
./gradlew assembleDebug
# or for release (falls back to debug signing if no release keystore is present)
./gradlew assembleRelease
```

---

## Support

If you enjoy RetroPortal Android or PortalOS, you can support development on [Ko-fi](https://ko-fi.com/A3T32CK6UE).

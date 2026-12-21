# RetroPortal Android

Native **Kotlin + Jetpack Compose** Android `HOME` launcher and retro gaming frontend in the style of **PortalOS / PortalRetro**.

## Features (v0.1.0 Foundation)
- Real Android `HOME` launcher (works as default home screen or regular app)
- Landscape-first **PortalRetro** tabbed UI: **Recent**, **Games**, **Apps**, **System**
- Controller / D-Pad focus navigation (`L1`/`R1` tab switch, `A` confirm, `B` back) + touch support
- **Recursive ROM Scanner** via Storage Access Framework (SAF) — searches up to **3 sub-folder levels deep** (e.g. `Roms/GBA/Pokemon/...`) while skipping `Imgs`/`images`/`media`/`boxart`/`covers`/dotfiles
- Emulator launching for **RetroArch**, **PPSSPP**, **DraStic**, **melonDS**, **DuckStation**, and **Flycast** (standalone preferred, RetroArch fallback)
- Built-in theme palettes (*Portal Midnight*, *Pocket Olive*, *Outrun 84*)

## Building
Requires **JDK 17** and **Android SDK 35** (or Android Studio):

```bash
gradle assembleDebug
```

(Or push to GitHub — `.github/workflows/build.yml` builds the debug APK automatically.)

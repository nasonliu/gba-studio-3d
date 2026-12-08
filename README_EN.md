# GBA Studio 3D (v1.8.0 HD-2D Lights, Adaptive Haptics & Gyro)

[简体中文](README.md) | **English**

A native, zero-config Android GBA emulator and 3D handheld museum frontend (Kotlin + Jetpack Compose + OpenGL ES 3.0 + AAudio + Libretro C/JNI), engineered around the **KONKR Pocket Advance (`960×640` native 3:2 / 4× integer pixel grid)** while supporting modern Android phones and handhelds. Building on v1.7.0's hardware PPU multi-layer HD-2D parallax engine, motion controls, and 4-stage handheld stabilization, **v1.8.0** adds **PPU-driven dynamic point lights, 2.5D pseudo-normal bump relief, and automatic water/lava shimmer**, **universal adaptive HD haptics across all 3,500+ GBA games**, and **1:1 calibrated WarioWare: Twisted! gyro scaling with singularity-free accelerometer stabilization**.

---

## What's New in v1.8.0: PPU Dynamic Lights & Water FX, Universal Adaptive Haptics & Gyro Calibration

### 1. PPU-Driven Dynamic Point Lights, 2.5D Pseudo-Normal Bump & Automatic Water/Lava Shimmer
- **Semantic Light & Temporal Surface Mask Extraction** ([GbaLayerExtractor](app/src/main/cpp/GbaLayerExtractor.cpp)):
  - Extracts up to 6 live point lights per frame from OAM semi-transparent/bright sprites and high-contrast BG regions (skipping HUD corners and large opaque panels, with smooth temporal tracking).
  - Tracks BG `PRAM` entries and 2,048 32-byte `VRAM` tile hashes every 4 frames (filtering out full-screen fades and scene loads) into `288×208` `R8` surface masks that cleanly separate animated water from emissive lava while leaving static blue/teal floors untouched; `padUnpopulatedOverscanEdges()` extends borders cleanly.
- **OpenGL ES 3.0 2.5D Lighting & Water Pipeline** ([hd2d_plane.frag](app/src/main/assets/shaders/hd2d_plane.frag), [hd2d_composite.frag](app/src/main/assets/shaders/hd2d_composite.frag), [GbaRenderer](app/src/main/cpp/GbaRenderer.cpp)):
  - Alpha-aware 4-tap procedural pseudo-normal bump beveling, directional key-light rim highlights, up to 6 dynamic Lambertian + Blinn-Phong point lights, shoreline-safe water ripples/Fresnel/caustics, lava thermal pulse, and HUD-preserving atmospheric light halos.
  - Adds **Dynamic Lights** and **Water/Lava FX** sliders plus live light count & water detection telemetry inside Quick Menu **`HD-2D 与体感` (HD-2D & Motion)**.

### 2. Universal Adaptive HD Haptics (Works Across All 3,500+ GBA Titles)
- **4-Signal Hardware Fusion Engine** ([GbaAdaptiveHaptics](app/src/main/cpp/GbaAdaptiveHaptics.cpp), [LibretroCore](app/src/main/cpp/LibretroCore.cpp), [EmulatorActivity](app/src/main/java/com/gbastudio/app/ui/emulator/EmulatorActivity.kt)):
  - Combines GBA PPU `BG0..BG3` opposing screen-shake reversals (ignoring normal walking & warps), sharp `BLDY` hit-flashes, hardware PSG Channel 4 low-pitch noise triggers (`0x78`–`0x84`, guarded by `ioLen >= 0x86`), and 140Hz low-pass PCM bass transients.
  - Shapes `26..105 ms` duration-modulated one-shot pulses with a 5-frame refractory cooldown (providing nuanced light/medium/heavy tactile punches even on motors without amplitude control), automatically yields to native cartridge rumble (*WarioWare: Twisted!*, *Drill Dozer*), and fixes a signed `jint` packing overflow in `consumeRumblePacked()` when `strong >= 32768`.
  - Configurable live in both Settings (`CORE` tab) and Quick Menu **`HD-2D 与体感` (HD-2D & Motion)**.

### 3. 1:1 Calibrated WarioWare Gyro Scaling & Singularity-Free Accelerometer Stabilization
- **mGBA Hardcoded `-5.5e8f` Compensation & Saturation Guard** ([MotionSensorController.kt](app/src/main/java/com/gbastudio/app/input/MotionSensorController.kt)):
  - `mGBA`'s libretro core multiplies `RETRO_SENSOR_GYROSCOPE_Z` by `-5.5e8f` before `fcvtzs` conversion (saturating `int32` ADC output past `±3.90 rad/s`), making raw `1.0× rad/s` hyper-sensitive. `MotionTiltSolver.computeCoreGyroZ()` applies `MGBA_GYRO_BASE_SCALE = 0.28f`, a soft gyro deadzone (`0.04f`), and `[-3.6f, 3.6f]` linear clamping so `100%` matches real piezoelectric cartridge rotation.
- **Rewritten Virtual Z-Axis Gyro for Accelerometer-Only Handhelds**:
  - Replaces raw `atan2` differentiation in `computeVirtualGyroZFromAccel()` with **shock-weighted 5.5Hz gravity pre-filtering (`shockTrust`) → regularized XY cross-product rotation delta (`dThetaPlane`) → derivative-only flat-hold wrist-roll assist (`wFlat`, zero spinning when held flat steady) → 40ms `dt`-normalized EMA & `0.14 rad/s` soft deadzone**, resetting cleanly on `recenter()` and `start()`.
- **Finer Sensitivity Range**: Expands gyro sensitivity to **`20%–250%`** with **`±5%`** D-Pad increments across [AppPreferences.kt](app/src/main/java/com/gbastudio/app/data/AppPreferences.kt), [QuickMenuOverlay.kt](app/src/main/java/com/gbastudio/app/ui/emulator/QuickMenuOverlay.kt), and [SettingsDialog.kt](app/src/main/java/com/gbastudio/app/ui/launcher/SettingsDialog.kt).

---

## What's New in v1.7.0: Real PPU HD-2D, Gyroscope & Anti-Jitter

### 1. Hardware GBA PPU Multi-Layer HD-2D Engine (Works Across All 2D Games)
- **Live PPU Memory Extraction**: Captures real-time Libretro Memory Maps (`IO 0x04000000`, `PRAM 0x05000000`, `VRAM 0x06000000`, `OAM 0x07000000`) from `mGBA`. [GbaLayerExtractor](app/src/main/cpp/GbaLayerExtractor.cpp) decodes GBA Mode 0 tiled backgrounds (4bpp/8bpp, `256×256`–`512×512` scrolling), Mode 1 affine `BG2`, all 128 OAM sprites (including affine rotation/scaling and semi-transparency), hardware color math (`BLDCNT / BLDALPHA / BLDY`), and hardware windows (`WIN0 / WIN1`) into **2–4 overscanned (`288×208`, `+24px` real tile margin) 3D depth planes**.
- **Artifact & Strobe Prevention**: `padUnpopulatedOverscanEdges()` seamlessly extends blanked offscreen VRAM borders on static/Mode-1 cutscenes, while 160-point pixel ground-truth verification paired with Schmitt-trigger hysteresis (`stayValid` tolerance + 10-frame exit threshold) eliminates 30Hz multi-layer mode strobing during intricate scenes.

### 2. OpenGL ES 3.0 Optical Post-Processing & Real-Time Tuning
- **3-Pass ES 3.00 Shader Pipeline** (validated by [verify_shaders.py](tools/verify_shaders.py)):
  - [hd2d_plane.vert](app/src/main/assets/shaders/hd2d_plane.vert) / [hd2d_plane.frag](app/src/main/assets/shaders/hd2d_plane.frag): MRT color + `CoC / depth / HUD` metadata pass with aerial mist and GBA LCD color correction.
  - [hd2d_bloom.frag](app/src/main/assets/shaders/hd2d_bloom.frag): Quarter-resolution (`240×160`) soft-knee bright-pass and separable 2-pass Gaussian HDR bloom.
  - [hd2d_composite.frag](app/src/main/assets/shaders/hd2d_composite.frag): 12-tap Vogel disc bokeh DoF (locking HUD overlays tack-sharp), screen-blended HDR bloom, and smooth directional Gaussian volumetric sunlight beams.
- **Quick Menu Controls**: A dedicated **`HD-2D 与体感` (HD-2D & Motion)** tab offers presets (`Off`, `Standard`, `Diorama`, `Cinema`, `Custom`), real-time sliders (`Parallax`, `Bokeh DoF`, `HDR Bloom`, `Volumetric Light`, `Diorama Tilt`), live PPU mode/layer/match diagnostics, and instant **Recenter**.

### 3. Gyroscope Cartridges, Virtual Z-Axis Gyro & Hardware Haptics
- **Native Libretro Sensor & Rumble Interfaces**: [LibretroCore](app/src/main/cpp/LibretroCore.cpp) implements `RETRO_ENVIRONMENT_GET_SENSOR_INTERFACE` and `RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE`, driving Android `Vibrator` haptics.
- **Accelerometer-Only Handheld Support (e.g. KONKR Pocket Advance)**: Using Android's 400Hz 3-axis accelerometer on devices without hardware `TYPE_GYROSCOPE`, [MotionTiltSolver](app/src/main/java/com/gbastudio/app/input/MotionSensorController.kt) synthesizes angular velocity around the screen Z-axis (`computeVirtualGyroZFromAccel` — introduced with `atan2` unwrapping in v1.7.0 and upgraded in v1.8.0 to shock-filtered regularized cross-product tracking + 1:1 `mGBA` `-5.5e8f` calibration), enabling **WarioWare: Twisted!** (`RZW*`), **Yoshi's Universal Gravitation** (`KYG*`), and **Drill Dozer** (`V49*`) to play naturally with real haptics.

### 4. 4-Stage Handheld Stabilization & Save/Load State Upgrades
- **4-Stage Anti-Jitter Pipeline**: [MotionSensorController.kt](app/src/main/java/com/gbastudio/app/input/MotionSensorController.kt) chains **(1) Shock-gated gravity pre-filtering** (`filterGravity` attenuating D-pad/button-tap spikes), **(2) Continuous soft deadzone** (`applySoftDeadzone`, `±1.6°` accel deadzone with zero step discontinuity), **(3) Velocity-adaptive 1€ low-pass filtering** (`OneEuroAxisFilter`), and **(4) `dt`-normalized second-stage smoothing** with slow posture baseline adaptation and auto-calibration 250ms after boot.
- **Atomic Save/Load States & Dual Xbox/Nintendo QuickMenu Keys**:
  - [LibretroCore.cpp](app/src/main/cpp/LibretroCore.cpp) writes `.tmp` files and commits via atomic `std::rename`, retries dynamic `retro_serialize` size changes, clears the rewind ring on load, and steps one muted frame post-load so 2D/HD-2D buffers refresh immediately.
  - [EmulatorActivity.kt](app/src/main/java/com/gbastudio/app/ui/emulator/EmulatorActivity.kt) and [QuickMenuOverlay.kt](app/src/main/java/com/gbastudio/app/ui/emulator/QuickMenuOverlay.kt) accept **both `KEYCODE_BUTTON_X` and `KEYCODE_BUTTON_Y`** for quick-loading slots (fixing Xbox-mapped handhelds where top physical `X` emits `KEYCODE_BUTTON_Y`), add D-Pad Up/Down slot selection, enlarge slot tap targets, and position OSD toast notifications cleanly in the right preview pane while QuickMenu is open.

---

## Core Museum & Emulator Highlights (v1.6.0+)

### 1. Five Live-Switchable KPA `960×640` (3:2) Museum Themes
Press **`START`** in the launcher to open **Settings -> Theme** (or tap the palette icon) and press **`← / →`** for instant zero-restart switching:
- **K1 · Pocket Stage (`k1_pocket_stage`)**: Fullscreen 3:2 live gameplay backdrop via `TextureView`, frameless 3D pedestal, ABXY legend, and 5-card dock.
- **K2 · Kyoto Gallery (`k2_kyoto_gallery`)**: Warm washi light mode (`#F4F1EA` / `#18191D` / `#D93829`) with gallery placard and tall frame artwork.
- **K3 · Pocket Carousel (`k3_pocket_carousel`)**: Bold center-stage carousel showcasing oversized 3D box/cartridge hero artwork.
- **K4 · Mini Deck (`k4_mini_deck`)**: Vertical L1/R1 tactile rail, single-line telemetry bar, and safety-orange reticle inspection bay.
- **K5 · GBA OS List (`k5_gba_os_list`)**: Fast 6-row D-Pad browser (`↑/↓` row, `←/→` ±6 page) paired side-by-side with 3:2 preview & 3D showcase.

### 2. Refined Museum Category Artwork
- **25+ Authentic Vector Studio Emblems**: Rendered via [StudioBrandLogos.kt](app/src/main/java/com/gbastudio/app/ui/components/StudioBrandLogos.kt) (Nintendo, Capcom, Konami, Square Enix, SEGA, Atlus, Bandai Namco, Game Freak, Intelligent Systems, HAL Laboratory, Camelot, Treasure, Natsume, THQ, Ubisoft, EA Games, Activision, Atari, SNK, and more).
- **Painted Famitsu Hall of Fame Sculptures**: High-detail Platinum (35–40), Gold (32–34), and Silver (30–31) WebP trophy renders.
- **Franchise Flagship Artwork & Hardware Timeline**: Representative franchise covers with live screenshot ambience, plus 2001–2007+ vector GBA hardware evolution (AGB-001, Glacier, SP, Famicom SP, Micro, AGS-101) and 40+ accurately classified franchises.

### 3. Stationary Photorealistic `AGB-002` Cartridge & Folding Box (`Gba3DShowcase`)
- Defaults to a calm **front-facing, label-forward stance** resting on a soft contact shadow (zero idle wobble); drag via touch or hold `SELECT + D-Pad` / Right Stick to inspect all angles, and **double-tap** to snap upright.
- Procedural box creases and dominant-color spines paired with detailed `AGB-002` cartridge geometry: rounded bottom corners, side notch, wide flared top grip ribs, debossed `GAME BOY ADVANCE` molded recess, beveled label cavity with generated cartridge art, bottom `▼` recess, gold pins, tri-wing screw hole, and translucent shells revealing emerald PCB, ROM/SRAM chips, and coin battery.

### 4. Multi-Version Aggregation, External Packs & Multi-Core Libretro
- **Smart Multi-Version Merging (`X` button)**: Groups localized (`ZH`), US, JP, EU, and ROM-hack variants under one title with per-game core/shader/bezel overrides.
- **External Pocket Museum Packs & Direct TF Card Browsing**: Mount external `images-data*.zip`, `video-data*.zip`, localized catalogs, and `.cht` packs directly from internal storage or SD/TF `Download` directories.
- **Offline Bundled Library & Shaders**: Ships `3,510` cataloged games, `59` documented hacks, `515` cheat groups (`7,020` cheats), `4,654` covers, `4,468` snapshots, built-in HLE BIOS, `mGBA` / `gpSP` / `VBA-M` cores (`arm64-v8a` + `armeabi-v7a`), and **19 GLSL ES 3.00 shaders** (15 classic LCD/CRT/xBR filters including `LCD-4x KPA Golden Grid`, plus 4 HD-2D shaders).

---

## Handheld Controls Reference

### Launcher Controls
| Scope | Input | Action |
| --- | --- | --- |
| **Global** | `L1 / R1` | Switch top / sidebar museum categories |
| **Global** | `START` | Toggle Settings (opens directly on Live Themes) |
| **Global** | `SELECT (tap)` | Expand / collapse pinyin (`bkm`) & bilingual search bar |
| **Gallery Wall** | `D-Pad / A` | Highlight / enter category shelf |
| **Game Pedestal** | `A / B` | Launch active ROM version / Go back |
| **Game Pedestal** | `X / Y` | Cycle ROM versions (or toggle favorite) / Open details & cheats |
| **Game Pedestal** | `L2 / R2` | Switch 3D Showcase / CoverFlow / Tilt Grid / Cinema view |
| **3D Showcase** | `Right Stick / SEL + D-Pad / Drag` | Inspect box & `AGB-002` cartridge (**double-tap** to reset) |

### In-Game & QuickMenu Hotkeys (KPA)
| Context | Input | Action |
| --- | --- | --- |
| **In-Game** | `R2` (hold) | 3× Fast-Forward |
| **In-Game** | `L2` (hold) | Rewind |
| **In-Game** | `LC / RC` | Quick Save / Open Quick Menu |
| **In-Game** | `X / Y` (hold) | Turbo A / Turbo B |
| **In-Game** | `Select + R1 / L1` | Combo Quick Save / Quick Load |
| **Quick Menu** | `L1 / R1` | Switch Save/Load, Shaders, HD-2D & Motion, Scaling/Bezels, Cheats, Core tabs |
| **Save/Load Tab** | `D-Pad / A / X or Y` | Navigate 10 slots + Auto Slot / Save / Load (`X/Y` dual layout) |
| **HD-2D & Motion Tab** | `↑↓ / ←→ / A` | Select parameter / Adjust preset or slider / Recenter camera tilt |

---

## Building & Verifying from Source

Requires Android SDK 34, NDK 26.3, and JDK 17 (if working on an exFAT drive on macOS, source [scripts/env.sh](scripts/env.sh) to route Gradle/CMake build intermediates to an HFS+/APFS volume):

```bash
source scripts/env.sh
python3 tools/verify_shaders.py
python3 tools/verify_assets.py
./gradlew --no-daemon testDebugUnitTest assembleRelease
```

Prebuilt signed Release APKs are published under [GitHub Releases](../../releases) and output locally to `output/`.

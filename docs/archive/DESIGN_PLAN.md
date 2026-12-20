# Meadow Minesweeper - Cozy Storybook Minesweeper Design & Implementation Plan

## 1. Project Identity, Confirmed Decisions & Toolchain

- **Title:** Meadow Minesweeper
- **Repository Directory:** `/Users/guy/dev/android/games/meadow-minesweeper/`
- **Package ID:** `com.happypuppy.meadowminesweeper`
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Confirmed Design & UI/UX Decisions:**
  1. **Theme & Bomb Replacement:** Cozy Meadow and Sleepy Bees. Zero bombs or explosions: players uncover lush grass mounds to bloom wildflowers while gently flagging napping bumblebees with flower signposts so they stay asleep.
  2. **Visual Art Style & Lighting:** Cozy Storybook Illustrated. High-resolution painted 2D sprites that stay razor-sharp at any zoom level, with a warm **Sunny Day Meadow** default palette and a **Twilight Garden** dark-mode toggle in Settings.
  3. **Gameplay Modes & Mechanics:** Classic+ Cozy Suite featuring three rectangular board presets (`Small Patch` 9x9, `Wildflower Field` 12x16, `Grand Meadow` 16x24), a deterministic `Daily Meadow` seeded by local date (`YYYY-MM-DD`), first-tap safe 3x3 clearing, a No-Guess logical solver board generator, cascading flower-bloom wave animations with ascending chimes, optional **Cozy Mode** helpers (`1` Honey Shield + `1` Firefly Hint per game), and **Pure Mode** toggle for purist best times.
  4. **Orientation & Touch Controls UX:** Portrait One-Handed + Smart Hybrid Controls (`sensorPortrait`, `540x960` virtual world via `ExtendViewport`), featuring a bottom thumb bar with a Reveal/Flag segmented toggle pill, Firefly Hint button, Honey Shield badge, Fit View button, configurable Long-Press quick-flag, Tap-to-Chord on satisfied numbers, and smooth pinch-to-zoom / 1-finger pan on larger boards.
  5. **Name & Repository:** Meadow Minesweeper under `/Users/guy/dev/android/games/meadow-minesweeper/`.
- **Build & Google Play Compliance:**
  - Android Gradle Plugin `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle `9.9.2`, Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced by release variant policy gate)
  - `abiFilters += listOf("arm64-v8a", "x86_64")`
  - Extract `natives-arm64-v8a` and `natives-x86_64` into `app/src/main/jniLibs/` (git-ignored) via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF page alignment
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no analytics, no telemetry)
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via:
    ```bash
    bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/meadow-minesweeper
    ```
- **Orientation & Viewport Geometry:**
  - Orientation: `sensorPortrait`
  - Viewport: `ExtendViewport(540f, 960f)` (Y-up virtual world coordinates; backdrops scaled with cover aspect so tall 20:9 displays like `Pixel_10` fill edge-to-edge without black bars)
- **Reference Templates:**
  - `/Users/guy/dev/android/games/simple-tiny-garden/` (portrait `540x960` layout, `Gradle` + AGP `9.5.2` + `libGDX 1.14.2` + `Preferences` save codec + splash wiring)
  - `/Users/guy/dev/android/games/simple-dig/` (16-bit sprite/SFX scripts, Option A modals, R8 rules)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, and `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 2. Gameplay Mechanics & Pure-Kotlin Simulation (`sim/`)

All game rules, solver logic, state transitions, and persistence codecs live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/meadowminesweeper/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 2.1 Theme Element Mapping

| Classic Minesweeper | Meadow Minesweeper Equivalent | Visual & Audio Behavior |
|---|---|---|
| Covered tile | Lush Grass Mound | Textured clover/grass tuft tile (`tile_grass_hidden_a/b`) with subtle breathing hover/press response |
| Mine | Sleepy Bumblebee | Plump napping bee curled up (`bee_sleeping`); waking one plays comical startled wiggle + buzz (`bee_startled`) |
| Flag | Flower Signpost | Painted wooden signpost topped with a bright flower (`marker_flower_flag`), placed with a crisp wooden tap + petal pop |
| Empty (`0`) cell | Blooming Wildflower | Revealed warm soil topped with a randomized daisy, tulip, lavender sprig, or buttercup; cascades outward in rings |
| Number (`1..8`) | Garden Stone Clue | High-contrast tabular stone numeral (`1..8`) showing adjacent sleepy bees (`>= 4.5:1` contrast in both themes) |
| Extra Life / Forgive | Honey Shield | Seals an accidentally tapped bee in a golden honey bubble (`bee_honey_sealed`) and auto-marks it safely |
| Hint | Firefly Hint | Glowing firefly circles one logically deducible tile and shows a brief plain-language deduction pill |

### 2.2 Board Presets & Daily Meadow

| Preset ID | Label | Columns x Rows | Sleepy Bees | Default Fit Mode |
|---|---|---|---|---|
| `SMALL_PATCH` | Small Patch | `9 x 9` | `10` | Fits 100% on screen (`54x54` virtual units/tile), zero scroll |
| `WILDFLOWER_FIELD` | Wildflower Field | `12 x 16` | `30` | Fits viewport cleanly (`38x38`), pinch/pan up to `2.4x` zoom |
| `GRAND_MEADOW` | Grand Meadow | `16 x 24` | `64` | Comfortable zoomed view (`~44` unit tiles) + smooth pan/zoom + Fit View |
| `DAILY_MEADOW` | Daily Meadow | `12 x 16` | `30` | Deterministic seed from local `YYYY-MM-DD`; 1 shared puzzle per day + daily streak counter |

### 2.3 First-Tap Safety & Deterministic No-Guess Board Generator

- **Deferred Generation on First Tap:** The board layout is generated on the player's very first reveal tap `(firstX, firstY)`.
- **Guaranteed `3x3` Safe Clearing:** `(firstX, firstY)` and all 8 orthogonal/diagonal neighbors `(dx in -1..1, dy in -1..1)` are strictly forbidden from holding a sleepy bee. This guarantees the first tap always opens a friendly wildflower clearing (`0` + immediate clue frontier) rather than an isolated single number.
- **`LogicalSolver` & `NoGuessBoardGenerator`:**
  - `LogicalSolver` simulates a deterministic human logic pass starting from the `3x3` safe opening:
    1. **Single-Cell Rule:** If `revealedValue == adjacentMarkedBees`, all remaining covered neighbors are provably safe. If `revealedValue - adjacentMarkedBees == remainingCoveredNeighbors`, all remaining covered neighbors are provably bees.
    2. **Coupled Subset-Subtraction Rule:** For adjacent revealed frontier cells `A` and `B`, compute remaining bee counts `remA`, `remB` and covered neighbor sets `setA`, `setB`. If `setA` is a subset of `setB` (or maximum-overlap constraint `|setB \ setA| == remB - remA` or `remB - remA == 0`), infer guaranteed bees or safe cells in `setB \ setA`.
  - `NoGuessBoardGenerator` generates candidate placements from `(seed, subAttempt)` using a pure-Kotlin `SplitMix64` PRNG and runs `LogicalSolver.isSolvableWithoutGuessing()`.
  - **Bounded Latency Budget:** Evaluates up to `80` deterministic sub-seeds (typically succeeds in `1..8` tries, well under `25 ms` on mobile CPU). If an extreme attempt budget exhausts `80` candidates, it selects the candidate with the highest solver completion percentage so generation can never hang.

### 2.4 Core Actions, Cozy Helpers & Pure Mode

- **Reveal Tile (`reveal(x, y)`):**
  - Ignored if tile is already revealed, flagged, or honey-sealed.
  - On `0` (empty meadow), executes a Breadth-First Search (BFS) cascade and records `waveRing` distance (`0..maxRing`) on each revealed tile event so the renderer and audio controller stagger flower blooms (`35 ms` per ring) and ascending pentatonic chimes cleanly.
  - On `1..8`, reveals the single stone number tile.
  - On a sleepy bee:
    - If `cozyMode == true && honeyShieldsRemaining > 0`: consumes `1` Honey Shield, seals that bee in golden honey (`CellState.HONEY_SEALED`, counting toward adjacent satisfied numbers and remaining bee count), triggers `MeadowEvent.HoneyShieldTriggered(x, y)`, and keeps play alive.
    - Otherwise: transitions to `GamePhase.GAME_OVER`, wakes the tapped bee (`bee_startled`), gently reveals unflagged sleeping bees (`bee_sleeping`) and marks any misplaced flower signposts with a clear `"X"` indicator so the player can learn from the mistake.
- **Flag / Unflag (`toggleFlag(x, y)`):**
  - Clean **2-state toggle** (`COVERED <-> FLAGGED`) on covered tiles (no confusing 3rd `?` question-mark cycle slowing down touch play).
  - Decrements/increments `beesRemaining = totalBees - flaggedCount - honeySealedCount` in real time.
- **Tap-to-Chord (`chord(x, y)`):**
  - Enabled by default (can be toggled in Settings).
  - Tapping an already-revealed number tile `N` counts adjacent `FLAGGED + HONEY_SEALED` tiles:
    - If `adjacentMarked == N` and at least `1` covered unflagged neighbor exists: reveals all unflagged covered neighbors in a single burst (`MeadowEvent.ChordBurst`). If the player placed a flag on the wrong tile, chording naturally triggers the bee-wake / Honey Shield rule on the uncovered bee.
    - If `adjacentMarked != N`: emits `MeadowEvent.ChordIncomplete(x, y)` for a subtle nudge shake without penalty.
- **Cozy Mode vs. Pure Mode:**
  - **Cozy Mode (Default):** Starts every board with `1` Honey Shield and `1` Firefly Hint.
  - **Firefly Hint (`useHint()`):**
    1. First checks if the player has any misplaced flag (`FLAGGED` on a non-bee tile). If so, highlights the mis-flagged tile and displays `"A flower flag looks misplaced here"` without revealing which neighbors are safe.
    2. Otherwise runs `LogicalSolver.findNextDeduction()` on the current player-visible board state and highlights one guaranteed-safe tile (to reveal) or guaranteed-bee tile (to flag) with a crisp 1-line cue (`"Check the clues around this tile"` / `"Logic guarantees a safe flower here"` / `"Clues confirm a sleepy bee here"`).
    3. If the player currently has zero logically deducible moves (possible only if they disabled hints on a fallback board), searches for a safe tile cleanly; consuming a hint marks `hintsUsed++`.
  - **Pure Mode:** Disables Honey Shield and Firefly Hint (`0` helpers) for classic Minesweeper purists; personal-best times are tracked separately for Cozy Mode and Pure Mode per difficulty.

### 2.5 Canonical `GamePhase` State Machine, Timer & Medals

```text
INTRO  --->  READY  --->  PLAYING  <--->  PAUSED
                            |               |
                            +---> VICTORY --+--> (PLAY AGAIN / DAILY / MENU)
                            |
                            +---> GAME_OVER ---> (RETRY SAME SEED / NEW BOARD / MENU)
```

- **Timer Lifecycle:** `elapsedSeconds` starts at `0f` in `READY` / before the first tile reveal (`hasStarted == false`), ticks only while `phase == PLAYING && hasStarted`, pauses immediately on `PAUSED`, Android `onPause()`, or Settings modal open, and freezes on `VICTORY` / `GAME_OVER`.
- **Victory Condition:** All non-bee tiles (`width * height - totalBees`) are revealed. Any remaining unflagged sleepy bees automatically receive gentle flower signposts as a celebratory finishing touch!
- **Post-Game Medals & Records:**
  - Displays time, best time (`"NEW BEST!"` pill if beaten), bees flagged, Cozy vs. Pure badge, and earned medals (`Clean Clear` for zero mistakes, `Untouched` for Honey Shield unused, `Self-Guided` for Hint unused, `Pure Master` for Pure Mode win, plus `Daily Streak` count on Daily Meadow).
  - On `GAME_OVER`, offers both **New Meadow** (fresh seed) and **Try Again** (same layout if Pure/Daily, or fresh board) clearly without hiding penalties.
- **Corruption-Safe Persistence (`MeadowSaveCodec`):**
  - Pure-Kotlin serialization of active board seed, dimensions, bee positions, revealed/flagged/honey-sealed states, `cozyMode`, `honeyShields`, `hintsUsed`, `elapsedSeconds`, and `dailyDate`. Malformed strings fall back gracefully to `null` (clean start) with zero crashes.

---

## 3. Visual Design, Dual Themes & Storybook Asset Pipeline

### 3.1 Cozy Storybook Illustrated Art Direction

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` using parallel `image-generator` calls with a unified storybook illustration prefix:

> **Unified Art Prefix:**
> `Cozy children's storybook watercolor and gouache 2D game illustration, crisp clean ink-brown outlines, warm charming shading, soft tactile shapes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`

- **Widescreen/Portrait Backdrops (9:16):** Leave the center area calm and uncluttered so the board frame and tiles stand out cleanly; frame top and bottom corners with soft clover vines, sunlit dappled bokeh (Day), or glowing willow silhouettes and firefly speckles (Twilight).
- **Isolated Sprites (1:1 on `#FF00FF` Pure Magenta):** Single centered subject with generous margins, flat solid `#FF00FF` background, zero floor shadows, and **strictly no pink or magenta tones anywhere on flowers, petals, bees, or wood** (use warm coral, sunny yellow, sky blue, soft lavender-indigo, and cream-white instead so chroma-keying never punches holes in petals).
- **Post-Processing (`scripts/process_sprites.py`):**
  - Corner BFS flood-fill alpha-cut + interior cutout pass + 2px magenta edge despill + aspect-preserving crisp downscale into `app/src/main/assets/sprites/`.
  - Generate dark-checkerboard contact sheet in scratch dir and visually inspect every sprite before Phase 3.

### 3.2 Complete Sprite & Asset Inventory

| Asset File | Purpose | Notes |
|---|---|---|
| `sprites/bg_meadow_day.png` | Sunny Day Meadow backdrop (`576x1024`) | Attenuated softness behind board |
| `sprites/bg_meadow_twilight.png` | Twilight Garden backdrop (`576x1024`) | Deep indigo-navy twilight forest |
| `sprites/tile_grass_hidden_a.png` | Covered grass tile variant A (`128x128`) | Subtle checkerboard contrast pair |
| `sprites/tile_grass_hidden_b.png` | Covered grass tile variant B (`128x128`) | Slightly deeper sage tint |
| `sprites/tile_soil_revealed.png` | Revealed garden soil tile (`128x128`) | Warm sunlit earth / mossy slate |
| `sprites/flower_daisy.png` | Revealed empty tile flower (`96x96`) | White petals, sunny gold center |
| `sprites/flower_tulip.png` | Revealed empty tile flower (`96x96`) | Warm coral-orange tulip |
| `sprites/flower_lavender.png` | Revealed empty tile flower (`96x96`) | Soft periwinkle-violet sprig |
| `sprites/flower_buttercup.png` | Revealed empty tile flower (`96x96`) | Golden yellow blossom |
| `sprites/marker_flower_flag.png` | Flag signpost (`112x112`) | Little wooden post + bright blossom |
| `sprites/bee_sleeping.png` | Sleepy bumblebee (`112x112`) | Peaceful curled nap, closed eyes |
| `sprites/bee_startled.png` | Woken bumblebee (`112x112`) | Wide-eyed comical startled pose |
| `sprites/bee_honey_sealed.png` | Honey-shielded bee (`112x112`) | Cozy golden honey drop around bee |
| `sprites/icon_honey_jar.png` | Honey Shield HUD/button icon (`96x96`) | Warm amber honey jar |
| `sprites/icon_firefly.png` | Firefly Hint HUD/button icon (`96x96`) | Glowing lantern-tail firefly |
| `sprites/icon_fit_view.png` | Reset zoom/pan icon (`96x96`) | Clean framing corners icon |
| `sprites/particle_petal.png` | Blossom petal burst sprite (`32x32`) | Tinted dynamically on cascade/win |
| `sprites/particle_sparkle.png` | Soft firefly/pollen glow (`32x32`) | Additive/blended ambient glow |
| `images/happy_puppy_logo.png` | Copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png` | Used in `INTRO` & `ABOUT` |

### 3.3 Dual Palette Tokens & WCAG >= 4.5:1 Contrast Guarantee

Both themes must pass automated JVM WCAG contrast ratio assertions (`>= 4.5:1` for all stone numerals `1..8` against revealed tile background, and `>= 4.5:1` for all HUD/modal labels).

| Token | Sunny Day Meadow (Default) | Twilight Garden (Dark Mode) | Usage |
|---|---|---|---|
| `bg_canvas` | `#DCEFD6` | `#0B1020` | Root clear color & splash parity |
| `surface_hud` | `#F8F5EA` (96% alpha) | `#11182C` (95% alpha) | Top HUD bar, bottom bar, modal card fill |
| `surface_card_elevated` | `#EDE7D3` | `#18223D` | Secondary buttons, option rows, selected pills |
| `border_subtle` | `#B8B094` | `#2B3A5C` | 1.5-2 px card and board frame border |
| `scrim_modal` | `#1C2A1E` (68% alpha) | `#070B16` (74% alpha) | Modal backdrop scrim |
| `text_primary` | `#1E2B20` | `#F8FAFC` | Titles, timers, scores (`>= 11:1` contrast) |
| `text_secondary` | `#4A5D4D` | `#94A3B8` | Subtitles, hints, labels (`>= 5.5:1` contrast) |
| `accent_primary` | `#2E7D5B` (Meadow Emerald) | `#22D3EE` (Sky Firefly) | Primary CTAs, active mode pill |
| `accent_honey` | `#D97706` (Warm Amber) | `#F59E0B` (Golden Honey) | Honey Shield, NEW BEST badge, Daily streak |
| `accent_danger` | `#C84B31` (Terracotta) | `#FB7185` (Coral Rose) | Woken bee highlight, flag mode accent |
| `tile_revealed_fill` | `#F3E9D2` (Warm Cream-Sand) | `#1C2642` (Moonlit Slate) | Background behind numerals `1..8` |
| **Numeral `1`** | `#155EEF` (Cobalt) | `#60A5FA` (Sky Blue) | `>= 5.2:1` on `tile_revealed_fill` |
| **Numeral `2`** | `#1E6F3D` (Forest Green) | `#4ADE80` (Mint Leaf) | `>= 5.4:1` on `tile_revealed_fill` |
| **Numeral `3`** | `#B91C1C` (Berry Red) | `#FB7185` (Coral Pink) | `>= 5.1:1` on `tile_revealed_fill` |
| **Numeral `4`** | `#4338CA` (Indigo) | `#A78BFA` (Soft Violet) | `>= 6.5:1` on `tile_revealed_fill` |
| **Numeral `5`** | `#92400E` (Chestnut) | `#FBBF24` (Amber Gold) | `>= 5.8:1` on `tile_revealed_fill` |
| **Numeral `6`** | `#0E7490` (Deep Teal) | `#2DD4BF` (Seafoam) | `>= 4.9:1` on `tile_revealed_fill` |
| **Numeral `7`** | `#374151` (Charcoal) | `#E2E8F0` (Silver Mist) | `>= 8.0:1` on `tile_revealed_fill` |
| **Numeral `8`** | `#6B21A8` (Plum) | `#F472B6` (Twilight Rose) | `>= 6.2:1` on `tile_revealed_fill` |

### 3.4 Juice, Animations & Reduced Motion Compliance

- **Cascading Bloom Wave:** When a zero clearing opens, tiles at ring `d` wait `d * 0.035f` seconds before springing from `0.6f -> 1.08f -> 1.0f` scale while tossing 2-3 pooled flower petals.
- **Flag Pop & Chord Pulse:** Placing a flower signpost triggers a snappy vertical spring; chording ripples a subtle translucent ring around the tapped number stone.
- **Firefly Hint Glow:** An animated firefly orbits the hinted cell with a pulsing ring + short readable caption banner at the top of the playfield.
- **Reduced Motion Gate:** Reads both `Settings.reducedMotion` and Android `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` (`ReducedMotionHelper`). When active, disables screen shake, petal bursts, ambient floating particles, and spring overshoot, snapping tile state transitions cleanly.

---

## 4. LibGDX Audio & Haptics Design (`audio/` & `scripts/generate_sfx.py`)

All sound effects and gentle background music loops are generated deterministically via `scripts/generate_sfx.py` and verified with `ffmpeg -af volumedetect` (`-1.0 dB` peak for SFX, `-6.0 dB` peak for BGM loops).

### 4.1 Sound Effects Catalog (`.wav` / `.ogg`)

| Sound File | Trigger | Sonic Character |
|---|---|---|
| `sfx/tile_pop.wav` | Reveal single numbered tile | Soft rounded wooden pop (`85 ms`) |
| `sfx/bloom_chime_1.wav`..`6.wav` | Cascading zero-clearing rings | Warm pentatonic marimba/harp notes (C5, D5, E5, G5, A5, C6) triggered per ring |
| `sfx/flag_place.wav` | Plant flower signpost | Tactile wooden peg click + bright harmonic (`110 ms`) |
| `sfx/flag_remove.wav` | Lift flower signpost | Soft reverse wood tap (`90 ms`) |
| `sfx/chord_burst.wav` | Successful Tap-to-Chord | Breezy double-harp pluck + rustle |
| `sfx/chord_nudge.wav` | Incomplete chord tap | Gentle muted hollow knock (non-punitive) |
| `sfx/honey_shield.wav` | Honey Shield saves woken bee | Warm golden chime + gentle bubble glissando |
| `sfx/firefly_hint.wav` | Firefly Hint activated | Shimmering bell twinkle |
| `sfx/bee_wake.wav` | Woken bee (Game Over) | Comical soft descending buzz + startled `"bzz-oop!"` (never harsh explosion) |
| `sfx/victory_fanfare.wav` | Board cleared | Cheerful acoustic arpeggio flourish (`~1.4 s`) |
| `sfx/ui_click.wav` | Menu / HUD button tap | Crisp storybook page-tap (`60 ms`) |

### 4.2 Music & Audio Hygiene

- **Two Looping Cozy Tracks (`-6.0 dB` peak, `.ogg`):**
  - `music/meadow_day_loop.ogg`: Gentle sunlit acoustic-style plucked marimba & flute melody (~32 s seamless loop).
  - `music/meadow_twilight_loop.ogg`: Calm lullaby celesta & warm pad loop (~32 s seamless loop).
- **Audio Controller Rules (`MeadowAudioController.kt`):**
  - Debounce rapid identical SFX (`45 ms` cooldown per sound key; max `8` concurrent channels) so large cascades never clip.
  - Cascade chimes cap at 1 note per `45 ms` stepping smoothly up `bloom_chime_1..6`.
  - Automatically pause music and stop active SFX on `ApplicationAdapter.pause()`, `GAME_OVER`, and `VICTORY`.
  - Haptics (`HapticType.LIGHT_TAP`, `FLAG_TICK`, `HONEY_SAVE`, `BEE_BUZZ`) gated strictly by `sound/haptics` settings.

---

## 5. Portrait One-Handed UI/UX Layout & Touch Controls

### 5.1 Virtual `540x960` Screen Geometry (`MeadowLayout.kt`)

All touch bounds are defined in pure Kotlin (`MeadowLayout.kt`) and tested in `MeadowLayoutTest.kt` to guarantee `width >= 48f` and `height >= 48f` with `>= 8f` spacing between adjacent controls:

```text
y = 960  +------------------------------------------+
         | Top Safe Margin (cutout / status bar)    |  24 units
y = 936  +------------------------------------------+
         | TOP HUD BAR (80 units tall)              |
         | [Bee Badge: 24] [Timer 01:42] [Pause >=52]|
y = 856  +------------------------------------------+
         |                                          |
         | CLIPPED PLAYFIELD VIEWPORT               |
         | (y = 148..844, height = 696, width = 508)|
         |  - 9x9: 54x54 tiles, centered, no scroll |
         |  - 12x16 / 16x24: pinch zoom + drag pan  |
         |  - ScissorStack clips strictly inside    |
         |  - Optional Hint Banner toast at top     |
         |                                          |
y = 148  +------------------------------------------+
         | BOTTOM ONE-HANDED THUMB BAR (116 units)  |
         | [ REVEAL | FLAG ]  [Hint] [Shield] [Fit] |
y = 32   +------------------------------------------+
         | Bottom Gesture Nav Safe Margin           |  32 units
y = 0    +------------------------------------------+
```

### 5.2 Smart Hybrid Touch Input (`MeadowInputController.kt` & `BoardCameraController.kt`)

- **Bottom Thumb Bar Controls:**
  - **Reveal / Flag Segmented Toggle (`236 x 64`):** Always within effortless thumb reach; high-contrast icon + text label (`REVEAL` vs `FLAG`) so mode is never ambiguous.
  - **Firefly Hint Button (`64 x 64`):** Shows remaining hint count (`1` in Cozy Mode, disabled/hidden in Pure Mode).
  - **Honey Shield Pill (`64 x 64`):** Displays active shield status (`1` intact amber jar vs cracked/used icon).
  - **Fit View Button (`64 x 64`):** Resets camera zoom & pan to full-board fit (`disabled/dimmed` cleanly when already at fit view or on 9x9).
- **Playfield Gesture Resolution:**
  1. **Single-Finger Tap (`travel < 12` virtual units, release before long-press threshold):**
     - On a covered/flagged tile: performs the currently selected bottom-bar action (`Reveal` or `Flag`, except tapping an already-flagged tile in `Reveal` mode does NOT accidentally reveal it; it gives a gentle nudge so flags protect against mis-taps).
     - On a revealed number tile (when Tap-to-Chord is enabled): executes `chord(x, y)`.
  2. **Long-Press (`220 ms` Fast / `320 ms` Normal / `Off` in Settings):**
     - Performs the **opposite** action on covered/flagged tiles (quick-flags in Reveal mode, or quick-reveals if user is in Flag mode and long-presses an unflagged tile).
     - Displays a smooth circular progress ring around the finger starting after `80 ms` hold, fires a crisp haptic tick upon completion, and locks out the release tap so lifting the finger does not double-trigger.
  3. **1-Finger Drag Pan (`travel >= 12` virtual units on zoomable boards):**
     - Immediately cancels any pending long-press and pans the board smoothly clamped to board bounds + `32` unit elastic overscroll margin.
  4. **2-Finger Pinch-to-Zoom:**
     - Tracks distinct `pointerId` values, immediately cancels any pending long-press or single-tap, and zooms centered on the pinch midpoint between `minFitScale` and `maxScale = 2.4f`.
- **Modal Isolation & Back Navigation:**
  - Whenever `INTRO`, `READY`, `PAUSED`, `VICTORY`, `GAME_OVER`, `SETTINGS`, or `ABOUT` is active, modal hit-testing consumes 100% of pointer events; gameplay tiles and bottom bar receive zero touch passthrough.
  - `Gdx.input.setCatchKey(Input.Keys.BACK, true)` pauses `PLAYING -> PAUSED`, steps back out of `SETTINGS` / `ABOUT`, and only exits from `READY` if desired.

### 5.3 Option A Screens & Modals

- **`INTRO` (~1.1 s tap-to-skip):** Uses `StartupSplashController` with Happy Puppy mascot (`puppy_logo_w_word.png`), `"HAPPY PUPPY APPS PRESENTS"`, `"MEADOW MINESWEEPER"`, subtle progress bar, and `"TAP TO SKIP"`, matching Android 12+ system splash polarity.
- **`READY` (Title & Mode Picker):** Cozy title card featuring Sunny/Twilight theme badge, 4 selectable mode cards (`Small Patch 9x9`, `Wildflower Field 12x16`, `Grand Meadow 16x24`, `Daily Meadow` with today's status & streak), **Cozy Mode / Pure Mode** segmented switch, Resume saved board CTA (when an unfinished board is saved), primary `PLAY` button, plus `Settings` and `About` icon buttons.
- **`PAUSED`:** Centered Option A modal card (`radius = 16`, max width `420`) with `RESUME`, `RESTART`, `SETTINGS`, and `MAIN MENU` (returning to menu mid-board preserves or confirms cleanly).
- **`VICTORY` & `GAME_OVER`:** Summary stats (Clear Time, Best Time + `"NEW BEST!"` pill, Bees Flagged, Medals earned), `PLAY AGAIN`, `CHANGE BOARD`, and `MAIN MENU`.
- **`SETTINGS`:** Grouped Option A cards:
  - **Audio & Feel:** Sound Effects, Music, Haptics
  - **Visuals:** Theme (`Sunny Day` / `Twilight Garden`), Reduced Motion
  - **Controls:** Long-Press Speed (`Fast 220ms` / `Normal 320ms` / `Off`), Tap-to-Chord (`On` / `Off`)
  - **Data & Support:** Reset Best Times (opens confirmation modal with `Cancel` as safe default), About Meadow Minesweeper
- **`ABOUT`:** App title, dynamically resolved `versionName (versionCode)`, 1-line tagline, `"Offline-first - No data collected"` trust pill, Privacy Policy link, MIT License note, and `"HappyPuppyApps"` branding badge.

---

## 6. Kotlin + libGDX Architecture & Package Tree

```text
/Users/guy/dev/android/games/meadow-minesweeper/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── DESIGN_PLAN.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   └── gradle-daemon-jvm.properties         # toolchainVersion=21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Corner BFS alpha-cut, despill, contact sheet
│   └── generate_sfx.py                      # 14 SFX + 2 BGM WAV/OGG synthesis + loudness audit
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk=36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorPortrait, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # meadow_ui.fnt + .png (tabular numerals & crisp glyphs)
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # meadow_day_loop.ogg, meadow_twilight_loop.ogg
        │   │   ├── sfx/                     # 14 normalized WAV SFX
        │   │   └── sprites/                 # Backdrops, grass/soil tiles, flowers, bees, icons
        │   ├── res/                         # Adaptive launcher icon + splash_branding_happy_puppy.webp
        │   └── java/com/happypuppy/meadowminesweeper/
        │       ├── AndroidLauncher.kt       # installSplashScreen(), edge-to-edge bars, ANIMATOR_DURATION_SCALE
        │       ├── MeadowMinesweeperGdxGame.kt    # ApplicationAdapter, ExtendViewport(540, 960), lifecycle & dispose()
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / gdx.* imports)
        │       │   ├── MeadowModels.kt      # Presets, CellState, BoardCell, GamePhase, ActionMode, Events
        │       │   ├── LogicalSolver.kt     # Single-cell + coupled subset-subtraction solver + hints
        │       │   ├── NoGuessBoardGenerator.kt # First-tap 3x3 safe + deterministic seeded solver generator
        │       │   ├── MeadowSimulation.kt  # Reveal, BFS wave rings, Flag, Chord, Honey Shield, Daily seed
        │       │   └── MeadowSaveCodec.kt   # Corruption-safe active board snapshot & daily streak codec
        │       ├── ui/
        │       │   ├── MeadowTheme.kt       # Sunny Day & Twilight Garden palettes + WCAG contrast helpers
        │       │   ├── MeadowLayout.kt      # Pure Kotlin 540x960 rects (all buttons >= 48 virtual units)
        │       │   ├── GameUiPrimitives.kt  # GL_BLEND-safe rounded rects, pills, modal cards, hit-testing
        │       │   ├── StartupSplashController.kt # Pure Kotlin 1.1s tap-to-skip Happy Puppy intro
        │       │   └── MeadowHudAndModals.kt # HUD, Bottom bar, Ready, Paused, Victory, Game Over, Settings, About
        │       ├── render/
        │       │   ├── MeadowSprites.kt     # Texture loading, Linear/MipMap filtering & centralized dispose()
        │       │   ├── BoardCameraController.kt # Fit scale, pinch-to-zoom, clamped pan, coordinate unproject
        │       │   └── MeadowWorldRenderer.kt # ScissorStack board clip, staggered bloom anim, pooled petals, zero-GC
        │       ├── input/
        │       │   └── MeadowInputController.kt # Hybrid tap / long-press / chord / drag / 2-finger pinch + Back key
        │       ├── audio/
        │       │   └── MeadowAudioController.kt # Cooldown SFX pool, bloom scale chimes, BGM switcher, haptics
        │       └── data/
        │           └── MeadowRepository.kt  # Corruption-safe libGDX Preferences persistence
        └── test/java/com/happypuppy/meadowminesweeper/
            ├── sim/
            │   ├── NoGuessGeneratorTest.kt
            │   ├── LogicalSolverTest.kt
            │   ├── MeadowSimulationTest.kt
            │   └── MeadowSaveCodecTest.kt
            └── ui/
                ├── MeadowThemeContrastTest.kt
                └── MeadowLayoutTest.kt
```

### Rendering & Memory Hygiene Contracts
- Always call `GameUiPrimitives.enableAlphaBlend()` (`Gdx.gl.glEnable(GL20.GL_BLEND)`) before blended `ShapeRenderer` passes after `SpriteBatch.end()`.
- Pre-allocate `Vector2`, `Rectangle`, `Color`, `GlyphLayout`, and a fixed `ParticlePool` (`64` petal/sparkle slots) at startup so `render()` performs zero heap allocations per frame.
- Enable mipmaps (`TextureFilter.MipMapLinearLinear` minification, `TextureFilter.Linear` magnification) on storybook illustrated sprites so tiles stay crisp across `0.7x..2.4x` zoom levels.
- Dispose every `Texture`, `BitmapFont`, `SpriteBatch`, `ShapeRenderer`, `Sound`, and `Music` resource inside `MeadowMinesweeperGdxGame.dispose()`.

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & JVM Unit Tests
1. Create `/Users/guy/dev/android/games/meadow-minesweeper/` with Gradle `9.9.2`, AGP `9.5.2`, JDK 21 daemon (`gradle-daemon-jvm.properties`), libGDX `1.14.2`, `targetSdk = 36`, `:app:copyAndroidNatives`, `useLegacyPackaging = false`, R8 + `proguard-rules.pro`, `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, and sync shared skills.
2. Implement `sim/` (`MeadowModels.kt`, `LogicalSolver.kt`, `NoGuessBoardGenerator.kt`, `MeadowSimulation.kt`, `MeadowSaveCodec.kt`), `ui/MeadowTheme.kt`, and `ui/MeadowLayout.kt` with zero Android/libGDX imports.
3. Write `>= 30` deterministic JVM unit tests covering:
   - First-tap `3x3` safe clearing across all 4 presets (`9x9`, `12x16`, `16x24`, `DAILY_MEADOW`)
   - Deterministic `DAILY_MEADOW` seed parity for identical `YYYY-MM-DD` dates
   - `LogicalSolver` single-cell and coupled subset-subtraction deductions, plus `NoGuessBoardGenerator` solvability without guessing and `< 25 ms` runtime budget
   - BFS cascade `waveRing` distances, `toggleFlag` 2-state transitions, `beesRemaining` count, and flag-protection in Reveal mode
   - Tap-to-Chord valid burst, incomplete chord nudge, and misplaced-flag consequence
   - Honey Shield survival + `HONEY_SEALED` neighbor counting, Firefly Hint mis-flag detection + logical deduction reason, and Pure Mode helper lockouts
   - Victory auto-flagging, timer pause/resume, `MeadowSaveCodec` roundtrip + malformed input resilience
   - `MeadowThemeContrastTest` (verifying every `1..8` numeral and HUD text color meets WCAG `>= 4.5:1` in both Sunny Day and Twilight Garden themes) and `MeadowLayoutTest` (all interactive bounds `>= 48` virtual units with `>= 8` spacing).

### Phase 2: Storybook Assets, Contact-Sheet QA, Normalized Audio & Splash
1. Launch parallel `image-generator` subagents with the unified Storybook Illustrated prefix for both Day/Twilight backdrops, grass/soil tiles, 4 wildflowers, flower flag, sleeping/startled/honey-sealed bees, Honey Jar, Firefly, Fit View icons, and particles.
2. Run `scripts/process_sprites.py` (corner BFS alpha-cut, interior cutout, 2px magenta despill, resize, contact sheet) and inspect the contact sheet visually to confirm zero clipping or magenta halos.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png`, configure Android 12+ `windowSplashScreenBrandingImage` (`splash_branding_happy_puppy.webp`), and generate adaptive launcher icons.
4. Run `scripts/generate_sfx.py` to synthesize all `14` `.wav` SFX (`-1.0 dB` peak) and `2` `.ogg` cozy music loops (`-6.0 dB` peak), verifying every output with `ffmpeg -af volumedetect`.

### Phase 3: LibGDX Rendering, Camera/Touch Input, Audio & Option A UI
1. Implement `MeadowSprites.kt`, `BoardCameraController.kt`, and `MeadowWorldRenderer.kt` (`ScissorStack` clipping, wave-bloom interpolation, pooled petal/firefly particles, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `MeadowInputController.kt` (bottom bar, tap, configurable long-press with radial progress cue, chord, drag pan, 2-finger pinch cancellation, modal pointer isolation, Back key handling).
3. Implement `MeadowAudioController.kt` (cooldown SFX pooling, ascending cascade chimes, dual-theme music switcher, haptics, `ReducedMotion` gate).
4. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `MeadowHudAndModals.kt`, `MeadowRepository.kt`, `MeadowMinesweeperGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, Emulator Smoke Test & Documentation
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on every `lib/arm64-v8a/*.so` entry in `app-release.apk` via `llvm-objdump -p`.
3. Install and exercise the release build on `Pixel_10` (`-s emulator-5564`):
   - Measure cold start via `adb -s emulator-5564 shell am start -W -n com.happypuppy.meadowminesweeper/.AndroidLauncher`
   - Exercise `INTRO` tap-to-skip, `READY` preset selection, `Small Patch` gameplay (reveal cascade, long-press flag, chord, Honey Shield, Firefly Hint), `Grand Meadow` pinch-zoom/pan + Fit View, `Twilight Garden` theme switch, `PAUSED` + auto-pause on `HOME`, `VICTORY`, `SETTINGS`, and `ABOUT`
   - Verify clean `logcat` (zero crashes, ANRs, or OpenGL errors), `2.0x` readability/contrast, and capture verified screenshots in `screenshots/`
4. Write `README.md` with screenshot gallery, mechanics overview, build instructions, and `[MIT](LICENSE)` link, then initialize local git inside `/Users/guy/dev/android/games/meadow-minesweeper` and commit all verified files locally (no remote push and no Play publish).

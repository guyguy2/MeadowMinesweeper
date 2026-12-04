# Meadow Minesweeper

A cozy, offline-first storybook Minesweeper game built with Kotlin and libGDX `1.14.2` for Android. Uncover sunlit grass mounds to bloom wildflowers while gently flagging napping bumblebees with flower signposts.

## Screenshots

| Title & Mode Picker (Sunny Day) | Small Patch Gameplay & Firefly Hint | Twilight Settings |
|---|---|---|
| ![Title screen](screenshots/01_title_ready.png) | ![Small Patch gameplay](screenshots/02_small_patch_gameplay.png) | ![Twilight Settings](screenshots/03_settings_twilight.png) |

| About Screen | Grand Meadow 16x24 (Twilight Garden) |
|---|---|
| ![About modal](screenshots/04_about_modal.png) | ![Grand Meadow gameplay](screenshots/05_grand_meadow_twilight.png) |

## Gameplay & Features

- **Cozy Meadow & Sleepy Bees:** Zero explosions or harsh game-overs. Reveal daisies, tulips, lavender, and buttercups, plant flower signposts over napping bees, and keep accidental taps cozy with **Honey Shield**.
- **Classic+ Cozy Suite:**
  - **Small Patch:** `9x9`, `10` bees (fits 100% on screen with zero scrolling)
  - **Wildflower Field:** `12x16`, `30` bees
  - **Grand Meadow:** `16x24`, `64` bees (smooth 1-finger pan, 2-finger pinch-to-zoom, and Fit View reset)
  - **Daily Meadow:** `12x16`, `30` bees deterministically seeded by local `YYYY-MM-DD` with daily streak tracking
- **First-Tap Safety & No-Guess Solver:** Deferred board generation guarantees a safe `3x3` clearing on your first reveal tap and validates boards through a deterministic Single-Cell + Coupled Subset-Subtraction logical solver (`LogicalSolver` / `NoGuessBoardGenerator`).
- **Cozy Mode & Pure Mode:** Cozy Mode includes `1` Honey Shield and `1` Firefly Hint per board; Pure Mode disables helpers and tracks personal-best times separately.
- **Dual Illustrated Themes:** Switch anytime between **Sunny Day Meadow** (default) and **Twilight Garden** (dark mode), with WCAG `>= 4.5:1` contrast across all numerals `1..8` and UI text.
- **Smart Hybrid One-Handed Controls:** Portrait `540x960` `ExtendViewport` with bottom `[ REVEAL | FLAG ]` segmented toggle, configurable long-press quick-flag (`Fast 220ms`, `Normal 320ms`, `Off`), Tap-to-Chord on satisfied numbers, and `>= 48` virtual unit touch targets.
- **Offline-First Privacy:** Zero `INTERNET` permission, zero ads, zero analytics, and zero telemetry.

## Architecture

- `app/src/main/java/com/happypuppy/meadowminesweeper/sim/`: 100% pure-Kotlin simulation (`MeadowModels`, `LogicalSolver`, `NoGuessBoardGenerator`, `MeadowSimulation`, `MeadowSaveCodec`) with zero Android or libGDX imports.
- `app/src/main/java/com/happypuppy/meadowminesweeper/ui/`: Pure-Kotlin `MeadowTheme` (WCAG contrast verified), `MeadowLayout`, and `StartupSplashController`, plus libGDX `GameUiPrimitives` and `MeadowHudAndModals`.
- `app/src/main/java/com/happypuppy/meadowminesweeper/render/`: `MeadowSprites`, `BoardCameraController`, and zero-GC `MeadowWorldRenderer` (`ScissorStack` clipping, staggered bloom animations, pooled particles).
- `app/src/main/java/com/happypuppy/meadowminesweeper/input/`: `MeadowInputController` (modal pointer isolation, tap/chord/long-press/pan/pinch, Android Back key).
- `app/src/main/java/com/happypuppy/meadowminesweeper/audio/`: `MeadowAudioController` (cooldown-throttled WAV SFX, ascending pentatonic bloom chimes, dual-theme BGM loops, haptics).
- `app/src/main/java/com/happypuppy/meadowminesweeper/data/`: Corruption-safe `MeadowRepository` backed by libGDX `Preferences`.

## Build & Verification

Run JVM unit tests, Android Lint, and the R8-minified release build with Android Studio's JBR:

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

## License

Licensed under the [MIT](LICENSE) License.

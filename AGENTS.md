# Meadow Minesweeper - AGENTS.md

Repo-specific contract for **Meadow Minesweeper**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.meadowminesweeper`
- **Stack:** libGDX (Kotlin, JVM 17); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; `sensorPortrait` (`ExtendViewport(540f, 960f)`, Y-up); zero `INTERNET` permission

## Architecture & Invariants
- `sim/`, `ui/MeadowTheme.kt`, `ui/MeadowLayout.kt`, and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests run deterministically.
- Flush/end active `SpriteBatch` or `ShapeRenderer` batches before `ScissorStack.pushScissors()` and `ScissorStack.popScissors()`.
- Preserve core gameplay & UX invariants: deferred first-tap `3x3` safe clearing, deterministic no-guess `LogicalSolver` / `NoGuessBoardGenerator`, Cozy vs Pure mode, and Sunny Day / Twilight themes with WCAG `>= 4.5:1` contrast.

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`).

## Workflow & Agent Execution
Follow [../AGENTS.md](../AGENTS.md) for feature/bug workflows, icons-over-text controls, agent execution, and prompting; local CI/CD: `/Users/guy/dev/android/cicd/scripts/local-ci.sh`.

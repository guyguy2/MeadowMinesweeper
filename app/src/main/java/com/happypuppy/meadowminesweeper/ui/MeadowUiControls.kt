package com.happypuppy.meadowminesweeper.ui

/**
 * Pure-Kotlin presentation tier for icon-first UI controls per Section 2.4 of
 * games/common_ui/STANDARDS.md. Zero android.* or com.badlogic.gdx.* imports.
 */
enum class ControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class MeadowIconGlyph {
    PAUSE,
    GEAR,
    INFO,
    CLOSE,
    CHEVRON_RIGHT,
    SPEAKER,
    MUSIC,
    HAPTICS,
    THEME_SUN_MOON,
    MOTION,
    RESTART,
    HOME,
}

data class MeadowUiControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: ControlTier,
    val glyph: MeadowIconGlyph,
    val bounds: LayoutRect,
    val screenGroup: String,
)

/**
 * Canonical registry of all Tier 1 (icon-only) and Tier 2 (icon + label) vector
 * icon controls rendered in MeadowHudAndModals (540x960 Y-up portrait virtual space).
 */
object MeadowUiControls {
    const val ICON_LABEL_GAP: Float = 8f
    const val SETTINGS_ICON_OFFSET_X: Float = 26f
    const val SETTINGS_CHEVRON_RIGHT_INSET: Float = 22f

    val allControls: List<MeadowUiControlSpec> = listOf(
        // Top HUD
        MeadowUiControlSpec(
            id = "hud_pause",
            contentDescription = "Pause game",
            tier = ControlTier.ICON_ONLY,
            glyph = MeadowIconGlyph.PAUSE,
            bounds = MeadowLayout.pauseButtonRect,
            screenGroup = "hud",
        ),

        // Ready header (Tier 1 icon-only replacing raw "SET" and "?")
        MeadowUiControlSpec(
            id = "ready_settings",
            contentDescription = "Open settings",
            tier = ControlTier.ICON_ONLY,
            glyph = MeadowIconGlyph.GEAR,
            bounds = MeadowLayout.settingsIconRect,
            screenGroup = "ready",
        ),
        MeadowUiControlSpec(
            id = "ready_about",
            contentDescription = "About Meadow Minesweeper",
            tier = ControlTier.ICON_ONLY,
            glyph = MeadowIconGlyph.INFO,
            bounds = MeadowLayout.aboutIconRect,
            screenGroup = "ready",
        ),

        // Pause modal (Tier 2 icon + label)
        MeadowUiControlSpec(
            id = "pause_restart",
            contentDescription = "Restart current board",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.RESTART,
            bounds = MeadowLayout.pauseRestartRect,
            screenGroup = "pause",
        ),
        MeadowUiControlSpec(
            id = "pause_settings",
            contentDescription = "Open settings",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.GEAR,
            bounds = MeadowLayout.pauseSettingsRect,
            screenGroup = "pause",
        ),
        MeadowUiControlSpec(
            id = "pause_main_menu",
            contentDescription = "Return to main menu",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.HOME,
            bounds = MeadowLayout.pauseMenuRect,
            screenGroup = "pause",
        ),

        // End modal (Victory / Game Over)
        MeadowUiControlSpec(
            id = "end_main_menu",
            contentDescription = "Return to main menu",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.HOME,
            bounds = MeadowLayout.endMenuRect,
            screenGroup = "end",
        ),

        // Settings modal
        MeadowUiControlSpec(
            id = "settings_close",
            contentDescription = "Close settings",
            tier = ControlTier.ICON_ONLY,
            glyph = MeadowIconGlyph.CLOSE,
            bounds = MeadowLayout.settingsCloseRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_sound",
            contentDescription = "Toggle sound effects",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.SPEAKER,
            bounds = MeadowLayout.settingsSoundRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_music",
            contentDescription = "Toggle background music",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.MUSIC,
            bounds = MeadowLayout.settingsMusicRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_haptics",
            contentDescription = "Toggle haptic feedback",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.HAPTICS,
            bounds = MeadowLayout.settingsHapticsRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_theme",
            contentDescription = "Switch Sunny Day or Twilight theme",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.THEME_SUN_MOON,
            bounds = MeadowLayout.settingsThemeRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_reduced_motion",
            contentDescription = "Toggle reduced motion",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.MOTION,
            bounds = MeadowLayout.settingsReducedMotionRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_reset_best",
            contentDescription = "Reset best times",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.CHEVRON_RIGHT,
            bounds = MeadowLayout.settingsResetBestRect,
            screenGroup = "settings",
        ),
        MeadowUiControlSpec(
            id = "settings_about",
            contentDescription = "About Meadow Minesweeper",
            tier = ControlTier.ICON_AND_LABEL,
            glyph = MeadowIconGlyph.INFO,
            bounds = MeadowLayout.settingsAboutRect,
            screenGroup = "settings",
        ),

        // About modal top-right close X
        MeadowUiControlSpec(
            id = "about_close_icon",
            contentDescription = "Close about dialog",
            tier = ControlTier.ICON_ONLY,
            glyph = MeadowIconGlyph.CLOSE,
            bounds = MeadowLayout.aboutCloseIconRect,
            screenGroup = "about",
        ),
    )

    fun controlsInGroup(group: String): List<MeadowUiControlSpec> =
        allControls.filter { it.screenGroup == group }
}

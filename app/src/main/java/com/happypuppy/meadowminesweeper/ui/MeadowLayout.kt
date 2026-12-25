package com.happypuppy.meadowminesweeper.ui

import kotlin.math.max
import kotlin.math.min

data class LayoutRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= right && py >= y && py <= top

    fun overlaps(other: LayoutRect): Boolean =
        x < other.right && right > other.x && y < other.top && top > other.y

    fun minGapTo(other: LayoutRect): Float {
        val dx = max(0f, max(other.x - right, x - other.right))
        val dy = max(0f, max(other.y - top, y - other.top))
        return if (dx > 0f && dy > 0f) min(dx, dy) else max(dx, dy)
    }
}

/**
 * Pure-Kotlin typography scale tokens for the 36px `meadow_ui.fnt` BMFont in 540x960 virtual world space.
 * On Pixel 10 (2 px/world unit, 420 dpi, 2.625 px/sp), equivalent sp is `27.43 * scale`.
 * All tokens stay <= 1.00f so the atlas only downsamples for crisp edges.
 */
object MeadowTypography {
    /** Nominal font em-size (`size=36`) of `meadow_ui.fnt` in atlas pixels. */
    const val FONT_EM_SIZE = 36f

    /** Tight capital ink height (`capHeight`) of `meadow_ui.fnt` in atlas pixels. */
    const val FONT_CAP_HEIGHT = 27f

    /** Descender depth below the cap baseline (`-descent`) of `meadow_ui.fnt` in atlas pixels. */
    const val FONT_DESCENT = 8f

    /** Upper bound to guarantee atlas downsampling only (never upscaled). */
    const val MAX_CRISP_SCALE = 1.00f

    // Titles (0.62 - 0.68 -> 17.0 - 18.7 sp)
    const val TITLE_LARGE = 0.68f
    const val TITLE_MODAL = 0.64f
    const val TITLE_READY = 0.62f

    // About app name (0.60 - 0.66 -> 16.5 - 18.1 sp)
    const val ABOUT_APP_NAME = 0.62f

    // Primary CTAs (0.54 - 0.58 -> 14.8 - 15.9 sp)
    const val CTA_HERO = 0.58f
    const val CTA_PRIMARY = 0.56f
    const val CTA_DIALOG = 0.54f

    // Settings / Menu / HUD row & button labels (0.50 - 0.54 -> 13.7 - 14.8 sp)
    const val HUD_COUNTER = 0.56f
    const val HUD_TIMER = 0.50f
    const val HUD_ACTION = 0.50f
    const val ROW_LABEL = 0.52f
    const val BUTTON_SECONDARY = 0.52f
    const val BUTTON_RESUME = 0.50f
    const val ICON_BUTTON_TEXT = 0.50f
    const val ICON_BUTTON_SYMBOL = 0.56f

    // Subtitles / body / trust / license (0.42 - 0.46 -> 11.5 - 12.6 sp)
    const val BODY_EMPHASIS = 0.46f
    const val SUBTITLE = 0.44f
    const val CAPTION = 0.42f

    // Compact bottom-bar utility counters & FIT label (0.38 - 0.40 -> 10.4 - 11.0 sp)
    const val HUD_BADGE_COUNT = 0.40f
    const val HUD_FIT_LABEL = 0.38f
}

/**
 * Pure-Kotlin 540x960 Y-up portrait virtual layout specification.
 * Every interactive control guarantees width >= 48 and height >= 48 with >= 8 unit spacing.
 */
object MeadowLayout {
    const val WORLD_W = 540f
    const val WORLD_H = 960f
    const val MIN_TOUCH = 48f
    const val MIN_GAP = 8f

    // Top HUD bar (y = 856..936)
    val topHudBar = LayoutRect(12f, 856f, 516f, 80f)
    val beeBadgeRect = LayoutRect(20f, 868f, 134f, 56f)
    val timerBadgeRect = LayoutRect(170f, 868f, 200f, 56f)
    val pauseButtonRect = LayoutRect(460f, 868f, 60f, 56f)

    // Clipped playfield area (y = 148..844)
    val playfieldRect = LayoutRect(16f, 148f, 508f, 696f)
    val hintBannerRect = LayoutRect(30f, 782f, 480f, 50f)

    // Bottom one-handed thumb bar (y = 36..132)
    val bottomBar = LayoutRect(12f, 36f, 516f, 96f)
    val revealTabRect = LayoutRect(20f, 52f, 132f, 64f)
    val flagTabRect = LayoutRect(160f, 52f, 114f, 64f)
    val hintButtonRect = LayoutRect(288f, 52f, 68f, 64f)
    val shieldBadgeRect = LayoutRect(368f, 52f, 68f, 64f)
    val fitViewButtonRect = LayoutRect(448f, 52f, 68f, 64f)

    // READY Title & Mode Picker
    val readyCard = LayoutRect(24f, 88f, 492f, 784f)
    val settingsIconRect = LayoutRect(388f, 788f, 52f, 52f)
    val aboutIconRect = LayoutRect(448f, 788f, 52f, 52f)
    val readyHeaderLeftX = readyCard.x + 24f
    val readyTitleY = readyCard.top - 44f
    val readySubtitleY = readyCard.top - 76f
    val presetSmallRect = LayoutRect(48f, 664f, 444f, 76f)
    val presetFieldRect = LayoutRect(48f, 574f, 444f, 76f)
    val presetGrandRect = LayoutRect(48f, 484f, 444f, 76f)
    val presetDailyRect = LayoutRect(48f, 394f, 444f, 76f)
    val cozyModeRect = LayoutRect(48f, 302f, 216f, 66f)
    val pureModeRect = LayoutRect(276f, 302f, 216f, 66f)
    val resumeSavedRect = LayoutRect(48f, 214f, 444f, 60f)
    val playButtonRect = LayoutRect(48f, 120f, 444f, 68f)

    // PAUSED modal
    val pauseCard = LayoutRect(60f, 258f, 420f, 444f)
    val pauseTitleY = pauseCard.top - 44f
    val pauseSubtitleY = pauseCard.top - 84f
    val pauseResumeRect = LayoutRect(92f, 526f, 356f, 62f)
    val pauseRestartRect = LayoutRect(92f, 450f, 356f, 58f)
    val pauseSettingsRect = LayoutRect(92f, 374f, 356f, 58f)
    val pauseMenuRect = LayoutRect(92f, 298f, 356f, 58f)

    // VICTORY & GAME_OVER modal
    val endCard = LayoutRect(52f, 216f, 436f, 528f)
    const val END_HERO_SIZE = 72f
    val endHeroY = endCard.top - 98f
    val endTitleY = endCard.top - 130f
    val endTimeY = endCard.top - 172f
    val endSummaryY = endCard.top - 206f
    val endDetailY = endCard.top - 240f
    val endPrimaryRect = LayoutRect(84f, 404f, 372f, 62f)
    val endSecondaryRect = LayoutRect(84f, 328f, 372f, 58f)
    val endMenuRect = LayoutRect(84f, 252f, 372f, 58f)

    // SETTINGS modal (Option A grouped cards)
    val settingsCard = LayoutRect(32f, 68f, 476f, 824f)
    val settingsCloseRect = LayoutRect(438f, 822f, 52f, 52f)
    val settingsTitleY = settingsCloseRect.centerY
    const val SETTINGS_ROW_INSET = 18f
    const val SETTINGS_ROW_LABEL_INSET = 48f
    val settingsSoundRect = LayoutRect(56f, 738f, 428f, 58f)
    val settingsMusicRect = LayoutRect(56f, 668f, 428f, 58f)
    val settingsHapticsRect = LayoutRect(56f, 598f, 428f, 58f)
    val settingsThemeRect = LayoutRect(56f, 514f, 428f, 58f)
    val settingsReducedMotionRect = LayoutRect(56f, 444f, 428f, 58f)
    val settingsLongPressRect = LayoutRect(56f, 360f, 428f, 58f)
    val settingsChordRect = LayoutRect(56f, 290f, 428f, 58f)
    val settingsResetBestRect = LayoutRect(56f, 212f, 428f, 56f)
    val settingsAboutRect = LayoutRect(56f, 146f, 428f, 56f)
    val settingsDoneRect = LayoutRect(56f, 80f, 428f, 54f)

    // RESET BEST TIMES confirmation modal
    val resetConfirmCard = LayoutRect(60f, 324f, 420f, 312f)
    val resetTitleY = resetConfirmCard.top - 56f
    val resetBodyLine1Y = resetConfirmCard.top - 112f
    val resetBodyLine2Y = resetConfirmCard.top - 144f
    val resetCancelRect = LayoutRect(88f, 356f, 174f, 58f)
    val resetConfirmRect = LayoutRect(278f, 356f, 174f, 58f)

    // ABOUT modal
    val aboutCard = LayoutRect(48f, 168f, 444f, 644f)
    val aboutCloseIconRect = LayoutRect(428f, 748f, 52f, 52f)
    const val ABOUT_LOGO_SIZE = 124f
    val aboutLogoY = aboutCard.top - 152f
    val aboutNameY = aboutCard.top - 186f
    val aboutVersionY = aboutCard.top - 222f
    val aboutTaglineY = aboutCard.top - 258f
    val aboutTrustPillRect = LayoutRect(80f, 492f, 380f, 36f)
    val aboutLicenseY = 460f
    val aboutRateRect = LayoutRect(80f, 368f, 380f, 58f)
    val aboutPrivacyRect = LayoutRect(80f, 292f, 380f, 58f)
    val aboutCloseRect = LayoutRect(80f, 204f, 380f, 62f)
}

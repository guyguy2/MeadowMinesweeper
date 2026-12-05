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
    val timerBadgeRect = LayoutRect(174f, 868f, 180f, 56f)
    val pauseButtonRect = LayoutRect(460f, 868f, 60f, 56f)

    // Clipped playfield area (y = 148..844)
    val playfieldRect = LayoutRect(16f, 148f, 508f, 696f)
    val hintBannerRect = LayoutRect(30f, 782f, 480f, 50f)

    // Bottom one-handed thumb bar (y = 32..148)
    val bottomBar = LayoutRect(12f, 36f, 516f, 96f)
    val revealTabRect = LayoutRect(20f, 52f, 120f, 64f)
    val flagTabRect = LayoutRect(148f, 52f, 120f, 64f)
    val hintButtonRect = LayoutRect(284f, 52f, 68f, 64f)
    val shieldBadgeRect = LayoutRect(366f, 52f, 68f, 64f)
    val fitViewButtonRect = LayoutRect(448f, 52f, 68f, 64f)

    // READY Title & Mode Picker
    val readyCard = LayoutRect(32f, 88f, 476f, 784f)
    val settingsIconRect = LayoutRect(376f, 800f, 54f, 54f)
    val aboutIconRect = LayoutRect(438f, 800f, 54f, 54f)
    val presetSmallRect = LayoutRect(56f, 648f, 428f, 76f)
    val presetFieldRect = LayoutRect(56f, 560f, 428f, 76f)
    val presetGrandRect = LayoutRect(56f, 472f, 428f, 76f)
    val presetDailyRect = LayoutRect(56f, 384f, 428f, 76f)
    val cozyModeRect = LayoutRect(56f, 304f, 206f, 56f)
    val pureModeRect = LayoutRect(278f, 304f, 206f, 56f)
    val resumeSavedRect = LayoutRect(56f, 224f, 428f, 58f)
    val playButtonRect = LayoutRect(56f, 128f, 428f, 68f)

    // PAUSED modal
    val pauseCard = LayoutRect(60f, 244f, 420f, 472f)
    val pauseResumeRect = LayoutRect(92f, 552f, 356f, 62f)
    val pauseRestartRect = LayoutRect(92f, 474f, 356f, 58f)
    val pauseSettingsRect = LayoutRect(92f, 396f, 356f, 58f)
    val pauseMenuRect = LayoutRect(92f, 318f, 356f, 58f)

    // VICTORY & GAME_OVER modal
    val endCard = LayoutRect(52f, 168f, 436f, 624f)
    val endPrimaryRect = LayoutRect(84f, 360f, 372f, 62f)
    val endSecondaryRect = LayoutRect(84f, 282f, 372f, 58f)
    val endMenuRect = LayoutRect(84f, 204f, 372f, 58f)

    // SETTINGS modal (Option A grouped cards)
    val settingsCard = LayoutRect(32f, 68f, 476f, 824f)
    val settingsCloseRect = LayoutRect(438f, 822f, 52f, 52f)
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
    val resetCancelRect = LayoutRect(88f, 356f, 174f, 58f)
    val resetConfirmRect = LayoutRect(278f, 356f, 174f, 58f)

    // ABOUT modal
    val aboutCard = LayoutRect(48f, 136f, 444f, 688f)
    val aboutRateRect = LayoutRect(80f, 356f, 380f, 58f)
    val aboutPrivacyRect = LayoutRect(80f, 280f, 380f, 58f)
    val aboutCloseRect = LayoutRect(80f, 188f, 380f, 62f)
}

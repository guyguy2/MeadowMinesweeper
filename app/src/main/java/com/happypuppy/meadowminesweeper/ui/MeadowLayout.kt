package com.happypuppy.meadowminesweeper.ui

import com.happypuppy.meadowminesweeper.sim.GamePhase
import kotlin.math.max
import kotlin.math.min

enum class ActiveModal {
    NONE,
    SETTINGS,
    RESET_CONFIRM,
    ABOUT,
}

object MeadowBackNavigation {
    fun shouldCatchBack(phase: GamePhase, modal: ActiveModal): Boolean =
        phase != GamePhase.READY || modal != ActiveModal.NONE
}

data class SafeAreaInsets(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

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

    fun offset(dx: Float, dy: Float): LayoutRect = LayoutRect(x + dx, y + dy, w, h)
}

data class MeadowChromeLayout(
    val topHudBar: LayoutRect,
    val beeBadgeRect: LayoutRect,
    val timerBadgeRect: LayoutRect,
    val pauseButtonRect: LayoutRect,
    val playfieldRect: LayoutRect,
    val hintBannerRect: LayoutRect,
    val bottomBar: LayoutRect,
    val revealTabRect: LayoutRect,
    val flagTabRect: LayoutRect,
    val hintButtonRect: LayoutRect,
    val shieldBadgeRect: LayoutRect,
    val fitViewButtonRect: LayoutRect,
)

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
 * Every interactive control guarantees width >= 64 and height >= 64 (>= 48dp physical floor on 411dp phones)
 * with >= 8 unit spacing.
 */
object MeadowLayout {
    const val WORLD_W = 540f
    const val WORLD_H = 960f
    const val MIN_TOUCH = 64f
    const val MIN_GAP = 8f
    private const val SAFE_EDGE_MARGIN = 12f
    private const val DEFAULT_TOP_MARGIN = 24f
    private const val DEFAULT_BOTTOM_MARGIN = 36f
    private const val PLAYFIELD_TOP_GAP = 12f
    private const val PLAYFIELD_BOTTOM_GAP = 16f
    private const val HINT_BANNER_TOP_INSET = 12f

    // Top HUD bar (y = 856..936)
    val topHudBar = LayoutRect(12f, 856f, 516f, 80f)
    val beeBadgeRect = LayoutRect(20f, 868f, 134f, 56f)
    val timerBadgeRect = LayoutRect(170f, 868f, 200f, 56f)
    val pauseButtonRect = LayoutRect(456f, 864f, 64f, 64f)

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

    val defaultChrome: MeadowChromeLayout = MeadowChromeLayout(
        topHudBar = topHudBar,
        beeBadgeRect = beeBadgeRect,
        timerBadgeRect = timerBadgeRect,
        pauseButtonRect = pauseButtonRect,
        playfieldRect = playfieldRect,
        hintBannerRect = hintBannerRect,
        bottomBar = bottomBar,
        revealTabRect = revealTabRect,
        flagTabRect = flagTabRect,
        hintButtonRect = hintButtonRect,
        shieldBadgeRect = shieldBadgeRect,
        fitViewButtonRect = fitViewButtonRect,
    )

    @Volatile
    var activeChrome: MeadowChromeLayout = defaultChrome
        private set

    fun computeChromeLayout(
        visibleLeftX: Float,
        visibleBottomY: Float,
        visibleWorldW: Float,
        visibleWorldH: Float,
        insets: SafeAreaInsets = SafeAreaInsets(),
    ): MeadowChromeLayout {
        val visibleTopY = visibleBottomY + visibleWorldH
        val visibleRightX = visibleLeftX + visibleWorldW

        val safeTopMargin = if (insets.top > 0f) insets.top + SAFE_EDGE_MARGIN else DEFAULT_TOP_MARGIN
        val safeBottomMargin = if (insets.bottom > 0f) insets.bottom + SAFE_EDGE_MARGIN else DEFAULT_BOTTOM_MARGIN

        val desiredTopHudY = visibleTopY - safeTopMargin - topHudBar.h
        val desiredBottomBarY = visibleBottomY + safeBottomMargin

        // Keep horizontal chrome centered inside safe horizontal bounds if side cutouts exist.
        val safeLeftX = visibleLeftX + max(0f, insets.left) + SAFE_EDGE_MARGIN
        val safeRightX = visibleRightX - max(0f, insets.right) - SAFE_EDGE_MARGIN
        val defaultBarLeft = topHudBar.x
        val barDx = when {
            safeLeftX > defaultBarLeft -> safeLeftX - defaultBarLeft
            safeRightX < topHudBar.right -> safeRightX - topHudBar.right
            else -> 0f
        }

        val minTopHudY = desiredBottomBarY + bottomBar.h + PLAYFIELD_BOTTOM_GAP + PLAYFIELD_TOP_GAP + 120f
        val topHudY = max(desiredTopHudY, minTopHudY)
        val topDy = topHudY - topHudBar.y
        val bottomDy = desiredBottomBarY - bottomBar.y

        val newTopHudBar = topHudBar.offset(barDx, topDy)
        val newBottomBar = bottomBar.offset(barDx, bottomDy)

        val pfY = newBottomBar.top + PLAYFIELD_BOTTOM_GAP
        val pfTop = newTopHudBar.y - PLAYFIELD_TOP_GAP
        val pfH = max(120f, pfTop - pfY)
        val newPlayfield = LayoutRect(playfieldRect.x + barDx, pfY, playfieldRect.w, pfH)
        val newHintBanner = LayoutRect(
            hintBannerRect.x + barDx,
            newPlayfield.top - HINT_BANNER_TOP_INSET - hintBannerRect.h,
            hintBannerRect.w,
            hintBannerRect.h,
        )

        return MeadowChromeLayout(
            topHudBar = newTopHudBar,
            beeBadgeRect = beeBadgeRect.offset(barDx, topDy),
            timerBadgeRect = timerBadgeRect.offset(barDx, topDy),
            pauseButtonRect = pauseButtonRect.offset(barDx, topDy),
            playfieldRect = newPlayfield,
            hintBannerRect = newHintBanner,
            bottomBar = newBottomBar,
            revealTabRect = revealTabRect.offset(barDx, bottomDy),
            flagTabRect = flagTabRect.offset(barDx, bottomDy),
            hintButtonRect = hintButtonRect.offset(barDx, bottomDy),
            shieldBadgeRect = shieldBadgeRect.offset(barDx, bottomDy),
            fitViewButtonRect = fitViewButtonRect.offset(barDx, bottomDy),
        )
    }

    fun updateSafeChrome(
        visibleLeftX: Float,
        visibleBottomY: Float,
        visibleWorldW: Float,
        visibleWorldH: Float,
        insets: SafeAreaInsets = SafeAreaInsets(),
    ): MeadowChromeLayout {
        val next = computeChromeLayout(visibleLeftX, visibleBottomY, visibleWorldW, visibleWorldH, insets)
        activeChrome = next
        return next
    }

    fun resetChrome() {
        activeChrome = defaultChrome
    }

    // READY Title & Mode Picker
    val readyCard = LayoutRect(24f, 88f, 492f, 784f)
    val settingsIconRect = LayoutRect(364f, 784f, 64f, 64f)
    val aboutIconRect = LayoutRect(436f, 784f, 64f, 64f)
    val readyHeaderLeftX = readyCard.x + 24f
    val readyTitleY = readyCard.top - 44f
    val readySubtitleY = readyCard.top - 76f
    val presetSmallRect = LayoutRect(48f, 664f, 444f, 76f)
    val presetFieldRect = LayoutRect(48f, 574f, 444f, 76f)
    val presetGrandRect = LayoutRect(48f, 484f, 444f, 76f)
    val presetDailyRect = LayoutRect(48f, 394f, 444f, 76f)
    val cozyModeRect = LayoutRect(48f, 302f, 216f, 66f)
    val pureModeRect = LayoutRect(276f, 302f, 216f, 66f)
    val resumeSavedRect = LayoutRect(48f, 212f, 444f, 64f)
    val playButtonRect = LayoutRect(48f, 120f, 444f, 68f)

    // PAUSED modal
    val pauseCard = LayoutRect(60f, 246f, 420f, 468f)
    val pauseTitleY = pauseCard.top - 44f
    val pauseSubtitleY = pauseCard.top - 84f
    val pauseResumeRect = LayoutRect(92f, 524f, 356f, 64f)
    val pauseRestartRect = LayoutRect(92f, 446f, 356f, 64f)
    val pauseSettingsRect = LayoutRect(92f, 368f, 356f, 64f)
    val pauseMenuRect = LayoutRect(92f, 290f, 356f, 64f)

    // VICTORY & GAME_OVER modal
    val endCard = LayoutRect(52f, 206f, 436f, 548f)
    const val END_HERO_SIZE = 72f
    val endHeroY = endCard.top - 98f
    val endTitleY = endCard.top - 130f
    val endTimeY = endCard.top - 172f
    val endSummaryY = endCard.top - 206f
    val endDetailY = endCard.top - 240f
    val endPrimaryRect = LayoutRect(84f, 404f, 372f, 64f)
    val endSecondaryRect = LayoutRect(84f, 326f, 372f, 64f)
    val endMenuRect = LayoutRect(84f, 248f, 372f, 64f)

    // SETTINGS modal (Option A grouped cards)
    val settingsCard = LayoutRect(32f, 60f, 476f, 840f)
    val settingsCloseRect = LayoutRect(428f, 824f, 64f, 64f)
    val settingsTitleY = settingsCloseRect.centerY
    const val SETTINGS_ROW_INSET = 18f
    const val SETTINGS_ROW_LABEL_INSET = 48f
    val settingsSoundRect = LayoutRect(56f, 748f, 428f, 64f)
    val settingsMusicRect = LayoutRect(56f, 676f, 428f, 64f)
    val settingsHapticsRect = LayoutRect(56f, 604f, 428f, 64f)
    val settingsThemeRect = LayoutRect(56f, 528f, 428f, 64f)
    val settingsReducedMotionRect = LayoutRect(56f, 456f, 428f, 64f)
    val settingsLongPressRect = LayoutRect(56f, 380f, 428f, 64f)
    val settingsChordRect = LayoutRect(56f, 308f, 428f, 64f)
    val settingsResetBestRect = LayoutRect(56f, 232f, 428f, 64f)
    val settingsAboutRect = LayoutRect(56f, 160f, 428f, 64f)
    val settingsDoneRect = LayoutRect(56f, 80f, 428f, 64f)

    // RESET BEST TIMES confirmation modal
    val resetConfirmCard = LayoutRect(60f, 324f, 420f, 312f)
    val resetTitleY = resetConfirmCard.top - 56f
    val resetBodyLine1Y = resetConfirmCard.top - 112f
    val resetBodyLine2Y = resetConfirmCard.top - 144f
    val resetCancelRect = LayoutRect(88f, 354f, 174f, 64f)
    val resetConfirmRect = LayoutRect(278f, 354f, 174f, 64f)

    // ABOUT modal
    val aboutCard = LayoutRect(48f, 160f, 444f, 668f)
    val aboutCloseIconRect = LayoutRect(416f, 752f, 64f, 64f)
    const val ABOUT_LOGO_SIZE = 124f
    val aboutLogoY = aboutCard.top - 152f
    val aboutNameY = aboutCard.top - 186f
    val aboutVersionY = aboutCard.top - 222f
    val aboutTaglineY = aboutCard.top - 258f
    val aboutTrustPillRect = LayoutRect(80f, 490f, 380f, 36f)
    val aboutLicenseY = 456f
    val aboutRateRect = LayoutRect(80f, 356f, 380f, 64f)
    val aboutPrivacyRect = LayoutRect(80f, 276f, 380f, 64f)
    val aboutCloseRect = LayoutRect(80f, 196f, 380f, 64f)
}

package com.happypuppy.meadowminesweeper.ui

import com.happypuppy.meadowminesweeper.sim.MeadowThemeId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure-Kotlin sRGB color representation with WCAG 2.1 contrast calculation.
 * Zero Android or libGDX dependencies so unit tests can assert contrast ratios on the JVM.
 */
data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int,
    val a: Float = 1f,
) {
    fun relativeLuminance(): Double {
        fun linearize(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    fun contrastRatio(other: RgbColor): Double {
        val l1 = relativeLuminance()
        val l2 = other.relativeLuminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    companion object {
        fun fromHex(hex: String, alpha: Float = 1f): RgbColor {
            val clean = hex.removePrefix("#")
            require(clean.length == 6) { "Expected 6-digit hex color, got '$hex'" }
            return RgbColor(
                r = clean.substring(0, 2).toInt(16),
                g = clean.substring(2, 4).toInt(16),
                b = clean.substring(4, 6).toInt(16),
                a = alpha,
            )
        }
    }
}

data class MeadowPalette(
    val themeId: MeadowThemeId,
    val isDark: Boolean,
    val bgCanvas: RgbColor,
    val surfaceHud: RgbColor,
    val surfaceCardElevated: RgbColor,
    val borderSubtle: RgbColor,
    val scrimModal: RgbColor,
    val textPrimary: RgbColor,
    val textSecondary: RgbColor,
    val accentPrimary: RgbColor,
    val accentPrimaryText: RgbColor,
    val textOnAccentPrimary: RgbColor,
    val accentHoney: RgbColor,
    val accentHoneyText: RgbColor,
    val textOnAccentHoney: RgbColor,
    val accentDanger: RgbColor,
    val accentDangerText: RgbColor,
    val textOnAccentDanger: RgbColor,
    val tileRevealedFill: RgbColor,
    val numeralColors: List<RgbColor>,
) {
    fun numeralColor(count: Int): RgbColor =
        numeralColors[(count - 1).coerceIn(0, numeralColors.lastIndex)]
}

object MeadowTheme {
    val SUNNY_DAY: MeadowPalette = MeadowPalette(
        themeId = MeadowThemeId.SUNNY_DAY,
        isDark = false,
        bgCanvas = RgbColor.fromHex("#DCEFD6"),
        surfaceHud = RgbColor.fromHex("#F8F5EA", 0.96f),
        surfaceCardElevated = RgbColor.fromHex("#EDE7D3"),
        borderSubtle = RgbColor.fromHex("#837A5E"), // 3.45:1 on #EDE7D3, 3.93:1 on #F8F5EA
        scrimModal = RgbColor.fromHex("#1C2A1E", 0.68f),
        textPrimary = RgbColor.fromHex("#1E2B20"),
        textSecondary = RgbColor.fromHex("#4A5D4D"),
        accentPrimary = RgbColor.fromHex("#2E7D5B"),
        accentPrimaryText = RgbColor.fromHex("#1E6044"), // 6.07:1 on #EDE7D3, 6.91:1 on #F8F5EA
        textOnAccentPrimary = RgbColor.fromHex("#FFFFFF"),
        accentHoney = RgbColor.fromHex("#D97706"),
        accentHoneyText = RgbColor.fromHex("#9A5100"), // 5.11:1 on #EDE7D3, 5.82:1 on #F8F5EA
        textOnAccentHoney = RgbColor.fromHex("#1E2B20"),
        accentDanger = RgbColor.fromHex("#C84B31"),
        accentDangerText = RgbColor.fromHex("#A53620"), // 5.55:1 on #EDE7D3, 6.32:1 on #F8F5EA
        textOnAccentDanger = RgbColor.fromHex("#FFFFFF"),
        tileRevealedFill = RgbColor.fromHex("#F3E9D2"),
        numeralColors = listOf(
            RgbColor.fromHex("#1D4ED8"), // 1: Cobalt (5.55:1 on #F3E9D2)
            RgbColor.fromHex("#1E6F3D"), // 2: Forest Green (5.12:1)
            RgbColor.fromHex("#B91C1C"), // 3: Berry Red (5.36:1)
            RgbColor.fromHex("#4338CA"), // 4: Indigo (6.55:1)
            RgbColor.fromHex("#92400E"), // 5: Chestnut (5.87:1)
            RgbColor.fromHex("#0F627A"), // 6: Deep Teal (5.71:1)
            RgbColor.fromHex("#374151"), // 7: Charcoal (8.54:1)
            RgbColor.fromHex("#6B21A8"), // 8: Plum (7.22:1)
        ),
    )

    val TWILIGHT_GARDEN: MeadowPalette = MeadowPalette(
        themeId = MeadowThemeId.TWILIGHT_GARDEN,
        isDark = true,
        bgCanvas = RgbColor.fromHex("#0B1020"),
        surfaceHud = RgbColor.fromHex("#11182C", 0.95f),
        surfaceCardElevated = RgbColor.fromHex("#18223D"),
        borderSubtle = RgbColor.fromHex("#5E739E"), // 3.31:1 on #18223D, 3.75:1 on #11182C
        scrimModal = RgbColor.fromHex("#070B16", 0.74f),
        textPrimary = RgbColor.fromHex("#F8FAFC"),
        textSecondary = RgbColor.fromHex("#94A3B8"),
        accentPrimary = RgbColor.fromHex("#22D3EE"),
        accentPrimaryText = RgbColor.fromHex("#22D3EE"),
        textOnAccentPrimary = RgbColor.fromHex("#0B1020"),
        accentHoney = RgbColor.fromHex("#F59E0B"),
        accentHoneyText = RgbColor.fromHex("#F59E0B"),
        textOnAccentHoney = RgbColor.fromHex("#0B1020"),
        accentDanger = RgbColor.fromHex("#FB7185"),
        accentDangerText = RgbColor.fromHex("#FB7185"),
        textOnAccentDanger = RgbColor.fromHex("#0B1020"),
        tileRevealedFill = RgbColor.fromHex("#1C2642"),
        numeralColors = listOf(
            RgbColor.fromHex("#60A5FA"), // 1: Sky Blue (5.88:1 on #1C2642)
            RgbColor.fromHex("#4ADE80"), // 2: Mint Leaf (8.58:1)
            RgbColor.fromHex("#FB7185"), // 3: Coral Pink (5.55:1)
            RgbColor.fromHex("#A78BFA"), // 4: Soft Violet (5.49:1)
            RgbColor.fromHex("#FBBF24"), // 5: Amber Gold (8.95:1)
            RgbColor.fromHex("#2DD4BF"), // 6: Seafoam (8.03:1)
            RgbColor.fromHex("#E2E8F0"), // 7: Silver Mist (12.12:1)
            RgbColor.fromHex("#F472B6"), // 8: Twilight Rose (5.64:1)
        ),
    )

    fun forId(id: MeadowThemeId): MeadowPalette = when (id) {
        MeadowThemeId.SUNNY_DAY -> SUNNY_DAY
        MeadowThemeId.TWILIGHT_GARDEN -> TWILIGHT_GARDEN
    }
}

package com.happypuppy.meadowminesweeper.sim

data class SavedBoardSnapshot(
    val preset: BoardPreset,
    val cozyMode: Boolean,
    val seed: Long,
    val dailyDate: String?,
    val width: Int,
    val height: Int,
    val totalBees: Int,
    val boardGenerated: Boolean,
    val hasStarted: Boolean,
    val elapsedSeconds: Float,
    val honeyShieldsRemaining: Int,
    val hintsRemaining: Int,
    val honeyShieldsUsed: Int,
    val hintsUsed: Int,
    val hasBee: BooleanArray,
    val states: Array<CellState>,
    val flowers: Array<FlowerVariant>,
)

/**
 * Corruption-safe pure-Kotlin codec for persisting an in-progress board snapshot.
 * Malformed, truncated, or version-mismatched strings return null instead of throwing.
 */
object MeadowSaveCodec {
    private const val FORMAT_PREFIX = "MS1"
    private const val FIELD_COUNT = 16
    private const val MAX_DIM = 32

    fun encode(snapshot: SavedBoardSnapshot): String {
        val total = snapshot.width * snapshot.height
        require(snapshot.hasBee.size == total && snapshot.states.size == total && snapshot.flowers.size == total) {
            "Snapshot grid arrays must match width * height"
        }
        val beeChars = CharArray(total) { i -> if (snapshot.hasBee[i]) '1' else '0' }
        val stateChars = CharArray(total) { i ->
            when (snapshot.states[i]) {
                CellState.COVERED -> 'C'
                CellState.REVEALED -> 'R'
                CellState.FLAGGED -> 'F'
                CellState.HONEY_SEALED -> 'H'
            }
        }
        val flowerChars = CharArray(total) { i ->
            when (snapshot.flowers[i]) {
                FlowerVariant.DAISY -> '0'
                FlowerVariant.TULIP -> '1'
                FlowerVariant.LAVENDER -> '2'
                FlowerVariant.BUTTERCUP -> '3'
            }
        }
        val safeDate = (snapshot.dailyDate ?: "-").replace('|', '_')
        val elapsedMillis = (snapshot.elapsedSeconds.coerceAtLeast(0f) * 1000f).toLong()
        return listOf(
            FORMAT_PREFIX,
            snapshot.preset.id,
            if (snapshot.cozyMode) "1" else "0",
            snapshot.seed.toString(),
            safeDate,
            snapshot.width.toString(),
            snapshot.height.toString(),
            snapshot.totalBees.toString(),
            if (snapshot.boardGenerated) "1" else "0",
            if (snapshot.hasStarted) "1" else "0",
            elapsedMillis.toString(),
            snapshot.honeyShieldsRemaining.toString(),
            snapshot.hintsRemaining.toString(),
            snapshot.honeyShieldsUsed.toString(),
            snapshot.hintsUsed.toString(),
            "${String(beeChars)}:${String(stateChars)}:${String(flowerChars)}",
        ).joinToString("|")
    }

    fun decode(raw: String?): SavedBoardSnapshot? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != FIELD_COUNT || parts[0] != FORMAT_PREFIX) return null

        val preset = BoardPreset.fromId(parts[1]) ?: return null
        val cozyMode = parseBool(parts[2]) ?: return null
        val seed = parts[3].toLongOrNull() ?: return null
        val dailyDate = parts[4].takeIf { it != "-" }
        val width = parts[5].toIntOrNull() ?: return null
        val height = parts[6].toIntOrNull() ?: return null
        if (width !in 1..MAX_DIM || height !in 1..MAX_DIM) return null
        val total = width * height

        val totalBees = parts[7].toIntOrNull() ?: return null
        if (totalBees !in 0..total) return null

        val boardGenerated = parseBool(parts[8]) ?: return null
        val hasStarted = parseBool(parts[9]) ?: return null
        val elapsedMillis = parts[10].toLongOrNull() ?: return null
        if (elapsedMillis < 0L) return null
        val honeyShieldsRemaining = parts[11].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val hintsRemaining = parts[12].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val honeyShieldsUsed = parts[13].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val hintsUsed = parts[14].toIntOrNull()?.takeIf { it >= 0 } ?: return null

        val gridParts = parts[15].split(':')
        if (gridParts.size != 3) return null
        val beeStr = gridParts[0]
        val stateStr = gridParts[1]
        val flowerStr = gridParts[2]
        if (beeStr.length != total || stateStr.length != total || flowerStr.length != total) return null

        val hasBee = BooleanArray(total)
        val states = Array(total) { CellState.COVERED }
        val flowers = Array(total) { FlowerVariant.DAISY }

        for (i in 0 until total) {
            hasBee[i] = when (beeStr[i]) {
                '0' -> false
                '1' -> true
                else -> return null
            }
            states[i] = when (stateStr[i]) {
                'C' -> CellState.COVERED
                'R' -> CellState.REVEALED
                'F' -> CellState.FLAGGED
                'H' -> CellState.HONEY_SEALED
                else -> return null
            }
            flowers[i] = when (flowerStr[i]) {
                '0' -> FlowerVariant.DAISY
                '1' -> FlowerVariant.TULIP
                '2' -> FlowerVariant.LAVENDER
                '3' -> FlowerVariant.BUTTERCUP
                else -> return null
            }
        }

        return SavedBoardSnapshot(
            preset = preset,
            cozyMode = cozyMode,
            seed = seed,
            dailyDate = dailyDate,
            width = width,
            height = height,
            totalBees = totalBees,
            boardGenerated = boardGenerated,
            hasStarted = hasStarted,
            elapsedSeconds = elapsedMillis / 1000f,
            honeyShieldsRemaining = honeyShieldsRemaining,
            hintsRemaining = hintsRemaining,
            honeyShieldsUsed = honeyShieldsUsed,
            hintsUsed = hintsUsed,
            hasBee = hasBee,
            states = states,
            flowers = flowers,
        )
    }

    private fun parseBool(token: String): Boolean? = when (token) {
        "1" -> true
        "0" -> false
        else -> null
    }
}

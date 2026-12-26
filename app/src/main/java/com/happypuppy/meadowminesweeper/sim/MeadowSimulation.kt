package com.happypuppy.meadowminesweeper.sim

/**
 * Pure-Kotlin game simulation for Meadow Minesweeper.
 * Zero Android or libGDX imports; drives state machine, first-tap safe cascade,
 * flag toggling, Tap-to-Chord, Honey Shield, Firefly Hint, timer, and victory medals.
 */
class MeadowSimulation {
    var phase: GamePhase = GamePhase.INTRO
        private set

    var preset: BoardPreset = BoardPreset.SMALL_PATCH
        private set

    var cozyMode: Boolean = true
        private set

    var seed: Long = 1L
        private set

    var dailyDate: String? = null
        private set

    var width: Int = preset.cols
        private set

    var height: Int = preset.rows
        private set

    var totalBees: Int = preset.bees
        private set

    var boardGenerated: Boolean = false
        private set

    var hasStarted: Boolean = false
        private set

    var elapsedSeconds: Float = 0f
        private set

    var honeyShieldsRemaining: Int = 1
        private set

    var hintsRemaining: Int = 1
        private set

    var honeyShieldsUsed: Int = 0
        private set

    var hintsUsed: Int = 0
        private set

    var actionMode: ActionMode = ActionMode.REVEAL
        private set

    var activeHint: HintDeduction? = null
        private set

    var lastWinIsNewBest: Boolean = false
        private set

    var lastEarnedMedals: List<MeadowMedal> = emptyList()
        private set

    private val internalCells = ArrayList<BoardCell>()
    val cells: List<BoardCell>
        get() = internalCells

    private val eventQueue = ArrayList<MeadowEvent>()

    init {
        resetEmptyGrid(BoardPreset.SMALL_PATCH, true, 1L, null)
        phase = GamePhase.INTRO
    }

    val beesRemaining: Int
        get() {
            var marked = 0
            for (i in 0 until internalCells.size) {
                val state = internalCells[i].state
                if (state == CellState.FLAGGED || state == CellState.HONEY_SEALED) {
                    marked++
                }
            }
            return totalBees - marked
        }

    val flaggedCount: Int
        get() = internalCells.count { it.state == CellState.FLAGGED }

    val revealedSafeCount: Int
        get() = internalCells.count { it.state == CellState.REVEALED && !it.hasBee }

    val totalSafeCount: Int
        get() = width * height - totalBees

    fun drainEvents(): List<MeadowEvent> {
        if (eventQueue.isEmpty()) return emptyList()
        val copy = eventQueue.toList()
        eventQueue.clear()
        return copy
    }

    fun enterReady() {
        phase = GamePhase.READY
        activeHint = null
        eventQueue.add(MeadowEvent.PhaseChanged(phase))
    }

    fun startNewBoard(
        preset: BoardPreset,
        cozyMode: Boolean,
        seed: Long,
        dailyDate: String? = null,
    ) {
        resetEmptyGrid(preset, cozyMode, seed, dailyDate)
        phase = GamePhase.PLAYING
        eventQueue.add(MeadowEvent.PhaseChanged(phase))
    }

    fun restoreFromSnapshot(snapshot: SavedBoardSnapshot) {
        preset = snapshot.preset
        cozyMode = snapshot.cozyMode
        seed = snapshot.seed
        dailyDate = snapshot.dailyDate
        width = snapshot.width
        height = snapshot.height
        totalBees = snapshot.totalBees
        boardGenerated = snapshot.boardGenerated
        hasStarted = snapshot.hasStarted
        elapsedSeconds = snapshot.elapsedSeconds
        honeyShieldsRemaining = snapshot.honeyShieldsRemaining
        hintsRemaining = snapshot.hintsRemaining
        honeyShieldsUsed = snapshot.honeyShieldsUsed
        hintsUsed = snapshot.hintsUsed
        actionMode = ActionMode.REVEAL
        activeHint = null
        lastWinIsNewBest = false
        lastEarnedMedals = emptyList()

        val adj = IntArray(width * height)
        if (boardGenerated) {
            NoGuessBoardGenerator.computeAdjacency(width, height, snapshot.hasBee, adj)
        }
        internalCells.clear()
        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                internalCells.add(
                    BoardCell(
                        x = x,
                        y = y,
                        hasBee = snapshot.hasBee[idx],
                        adjacentBees = adj[idx],
                        state = snapshot.states[idx],
                        flowerVariant = snapshot.flowers[idx],
                        revealWaveRing = 0,
                        wokenBee = false,
                    ),
                )
            }
        }
        phase = GamePhase.PLAYING
        eventQueue.add(MeadowEvent.PhaseChanged(phase))
    }

    fun toSnapshot(): SavedBoardSnapshot? {
        if (!boardGenerated) return null
        if (phase != GamePhase.PLAYING && phase != GamePhase.PAUSED) return null
        val total = width * height
        val hasBee = BooleanArray(total)
        val states = Array(total) { CellState.COVERED }
        val flowers = Array(total) { FlowerVariant.DAISY }
        for (i in 0 until total) {
            val c = internalCells[i]
            hasBee[i] = c.hasBee
            states[i] = c.state
            flowers[i] = c.flowerVariant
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
            elapsedSeconds = elapsedSeconds,
            honeyShieldsRemaining = honeyShieldsRemaining,
            hintsRemaining = hintsRemaining,
            honeyShieldsUsed = honeyShieldsUsed,
            hintsUsed = hintsUsed,
            hasBee = hasBee,
            states = states,
            flowers = flowers,
        )
    }

    fun setActionMode(mode: ActionMode) {
        actionMode = mode
    }

    fun toggleActionMode(): ActionMode {
        actionMode = if (actionMode == ActionMode.REVEAL) ActionMode.FLAG else ActionMode.REVEAL
        return actionMode
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, MAX_STEP_DT)
        if (phase == GamePhase.PLAYING && hasStarted) {
            elapsedSeconds += dt
        }
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
            eventQueue.add(MeadowEvent.PhaseChanged(phase))
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
            eventQueue.add(MeadowEvent.PhaseChanged(phase))
        }
    }

    fun cellAt(x: Int, y: Int): BoardCell? {
        if (x !in 0 until width || y !in 0 until height) return null
        return internalCells[y * width + x]
    }

    fun tapCell(x: Int, y: Int): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val cell = cellAt(x, y) ?: return false
        return when (cell.state) {
            CellState.REVEALED -> false
            CellState.HONEY_SEALED -> false
            CellState.FLAGGED -> {
                if (actionMode == ActionMode.FLAG) {
                    toggleFlag(x, y)
                } else {
                    eventQueue.add(MeadowEvent.FlagProtectedTap(x, y))
                    false
                }
            }
            CellState.COVERED -> {
                if (actionMode == ActionMode.FLAG) {
                    toggleFlag(x, y)
                } else {
                    reveal(x, y)
                }
            }
        }
    }

    fun reveal(x: Int, y: Int): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val idx = indexOf(x, y) ?: return false

        if (!boardGenerated) {
            generateForFirstTap(x, y)
        }

        val cell = internalCells[idx]
        if (cell.state == CellState.FLAGGED) {
            eventQueue.add(MeadowEvent.FlagProtectedTap(x, y))
            return false
        }
        if (cell.state != CellState.COVERED) return false

        hasStarted = true
        clearHintIfTargeted(x, y)

        if (cell.hasBee) {
            return handleBeeTap(idx, cell)
        }

        if (cell.adjacentBees == 0) {
            val cascadeResult = revealZeroCascade(x, y)
            eventQueue.add(
                MeadowEvent.CascadeStarted(
                    originX = x,
                    originY = y,
                    tileCount = cascadeResult.first,
                    maxRing = cascadeResult.second,
                ),
            )
        } else {
            internalCells[idx] = cell.copy(
                state = CellState.REVEALED,
                revealWaveRing = 0,
            )
            eventQueue.add(
                MeadowEvent.TileRevealed(
                    x = x,
                    y = y,
                    adjacentBees = cell.adjacentBees,
                    waveRing = 0,
                ),
            )
        }

        checkVictory()
        return true
    }

    fun toggleFlag(x: Int, y: Int): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val idx = indexOf(x, y) ?: return false
        val cell = internalCells[idx]
        if (cell.state == CellState.REVEALED || cell.state == CellState.HONEY_SEALED) {
            return false
        }
        val newFlagged = cell.state == CellState.COVERED
        internalCells[idx] = cell.copy(
            state = if (newFlagged) CellState.FLAGGED else CellState.COVERED,
        )
        clearHintIfTargeted(x, y)
        eventQueue.add(MeadowEvent.FlagToggled(x, y, newFlagged))
        return true
    }

    fun chord(x: Int, y: Int): Boolean {
        if (phase != GamePhase.PLAYING || !boardGenerated) return false
        val cell = cellAt(x, y) ?: return false
        if (cell.state != CellState.REVEALED || cell.adjacentBees <= 0) return false

        var markedNeighbors = 0
        val coveredNeighbors = ArrayList<Int>(8)
        for (dy in -1..1) {
            val ny = y + dy
            if (ny < 0 || ny >= height) continue
            for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = x + dx
                if (nx < 0 || nx >= width) continue
                val nIdx = ny * width + nx
                val n = internalCells[nIdx]
                when (n.state) {
                    CellState.FLAGGED, CellState.HONEY_SEALED -> markedNeighbors++
                    CellState.COVERED -> coveredNeighbors.add(nIdx)
                    CellState.REVEALED -> Unit
                }
            }
        }

        if (markedNeighbors != cell.adjacentBees || coveredNeighbors.isEmpty()) {
            eventQueue.add(MeadowEvent.ChordIncomplete(x, y))
            return false
        }

        var revealedAny = false
        var maxRing = 0
        var totalBurst = 0
        for (nIdx in coveredNeighbors) {
            if (phase != GamePhase.PLAYING) break
            val target = internalCells[nIdx]
            if (target.state != CellState.COVERED) continue
            clearHintIfTargeted(target.x, target.y)
            if (target.hasBee) {
                handleBeeTap(nIdx, target)
                revealedAny = true
            } else if (target.adjacentBees == 0) {
                val (count, ring) = revealZeroCascade(target.x, target.y)
                totalBurst += count
                if (ring > maxRing) maxRing = ring
                revealedAny = true
            } else {
                internalCells[nIdx] = target.copy(state = CellState.REVEALED, revealWaveRing = 0)
                eventQueue.add(
                    MeadowEvent.TileRevealed(
                        x = target.x,
                        y = target.y,
                        adjacentBees = target.adjacentBees,
                        waveRing = 0,
                    ),
                )
                totalBurst++
                revealedAny = true
            }
        }

        if (phase == GamePhase.PLAYING && totalBurst > 0) {
            eventQueue.add(MeadowEvent.ChordBurst(x, y, totalBurst, maxRing))
            checkVictory()
        }
        return revealedAny
    }

    fun useHint(): HintDeduction? {
        if (phase != GamePhase.PLAYING || !cozyMode || hintsRemaining <= 0) return null
        if (!boardGenerated) {
            val starterHint = HintDeduction(
                x = width / 2,
                y = height / 2,
                kind = HintKind.SAFE_TO_REVEAL,
                message = "Tap any grass mound to start",
            )
            activeHint = starterHint
            eventQueue.add(MeadowEvent.FireflyHintShown(starterHint))
            return starterHint
        }

        val deduction = LogicalSolver.findNextDeduction(width, height, internalCells) ?: return null
        hintsRemaining--
        hintsUsed++
        activeHint = deduction
        eventQueue.add(MeadowEvent.FireflyHintShown(deduction))
        return deduction
    }

    fun clearActiveHint() {
        activeHint = null
    }

    fun markLastWinNewBest(isNewBest: Boolean) {
        lastWinIsNewBest = isNewBest
    }

    private fun handleBeeTap(idx: Int, cell: BoardCell): Boolean {
        if (cozyMode && honeyShieldsRemaining > 0) {
            honeyShieldsRemaining--
            honeyShieldsUsed++
            internalCells[idx] = cell.copy(state = CellState.HONEY_SEALED)
            eventQueue.add(MeadowEvent.HoneyShieldTriggered(cell.x, cell.y))
            checkVictory()
            return true
        }
        internalCells[idx] = cell.copy(wokenBee = true)
        phase = GamePhase.GAME_OVER
        activeHint = null
        eventQueue.add(MeadowEvent.BeeWoken(cell.x, cell.y))
        eventQueue.add(MeadowEvent.PhaseChanged(phase))
        return true
    }

    private fun revealZeroCascade(startX: Int, startY: Int): Pair<Int, Int> {
        val total = width * height
        val dist = IntArray(total) { -1 }
        val queue = IntArray(total)
        var qHead = 0
        var qTail = 0

        val startIdx = startY * width + startX
        dist[startIdx] = 0
        queue[qTail++] = startIdx

        var revealedCount = 0
        var maxRing = 0

        while (qHead < qTail) {
            val cur = queue[qHead++]
            val curCell = internalCells[cur]
            val ring = dist[cur]
            if (curCell.state == CellState.COVERED && !curCell.hasBee) {
                internalCells[cur] = curCell.copy(
                    state = CellState.REVEALED,
                    revealWaveRing = ring,
                )
                clearHintIfTargeted(curCell.x, curCell.y)
                eventQueue.add(
                    MeadowEvent.TileRevealed(
                        x = curCell.x,
                        y = curCell.y,
                        adjacentBees = curCell.adjacentBees,
                        waveRing = ring,
                    ),
                )
                revealedCount++
                if (ring > maxRing) maxRing = ring
            }

            if (curCell.adjacentBees != 0) continue

            val cx = curCell.x
            val cy = curCell.y
            for (dy in -1..1) {
                val ny = cy + dy
                if (ny < 0 || ny >= height) continue
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = cx + dx
                    if (nx < 0 || nx >= width) continue
                    val nIdx = ny * width + nx
                    val nCell = internalCells[nIdx]
                    if (dist[nIdx] == -1 && nCell.state == CellState.COVERED && !nCell.hasBee) {
                        dist[nIdx] = ring + 1
                        queue[qTail++] = nIdx
                    }
                }
            }
        }
        return revealedCount to maxRing
    }

    private fun checkVictory() {
        if (phase != GamePhase.PLAYING) return
        if (revealedSafeCount < totalSafeCount) return

        // Auto-flag any remaining covered sleepy bees as a celebratory finishing touch.
        for (i in internalCells.indices) {
            val c = internalCells[i]
            if (c.hasBee && c.state == CellState.COVERED) {
                internalCells[i] = c.copy(state = CellState.FLAGGED)
            }
        }

        val medals = ArrayList<MeadowMedal>(4)
        if (honeyShieldsUsed == 0) {
            medals.add(MeadowMedal.CLEAN_CLEAR)
        }
        if (cozyMode && honeyShieldsUsed == 0) {
            medals.add(MeadowMedal.UNTOUCHED)
        }
        if (cozyMode && hintsUsed == 0) {
            medals.add(MeadowMedal.SELF_GUIDED)
        }
        if (!cozyMode) {
            medals.add(MeadowMedal.PURE_MASTER)
        }

        lastEarnedMedals = medals
        lastWinIsNewBest = false
        activeHint = null
        phase = GamePhase.VICTORY
        eventQueue.add(MeadowEvent.BoardWon(elapsedSeconds, lastWinIsNewBest, medals))
        eventQueue.add(MeadowEvent.PhaseChanged(phase))
    }

    private fun generateForFirstTap(firstX: Int, firstY: Int) {
        val generated = NoGuessBoardGenerator.generate(
            width = width,
            height = height,
            beeCount = totalBees,
            seed = seed,
            firstX = firstX,
            firstY = firstY,
        )
        for (i in internalCells.indices) {
            val prev = internalCells[i]
            internalCells[i] = prev.copy(
                hasBee = generated.hasBee[i],
                adjacentBees = generated.adjacentBees[i],
                flowerVariant = generated.flowerVariants[i],
                revealWaveRing = 0,
                wokenBee = false,
            )
        }
        activeHint = null
        boardGenerated = true
        hasStarted = true
    }

    private fun resetEmptyGrid(
        preset: BoardPreset,
        cozyMode: Boolean,
        seed: Long,
        dailyDate: String?,
    ) {
        this.preset = preset
        this.cozyMode = cozyMode
        this.seed = seed
        this.dailyDate = dailyDate
        this.width = preset.cols
        this.height = preset.rows
        this.totalBees = preset.bees
        this.boardGenerated = false
        this.hasStarted = false
        this.elapsedSeconds = 0f
        this.honeyShieldsRemaining = if (cozyMode) 1 else 0
        this.hintsRemaining = if (cozyMode) 1 else 0
        this.honeyShieldsUsed = 0
        this.hintsUsed = 0
        this.actionMode = ActionMode.REVEAL
        this.activeHint = null
        this.lastWinIsNewBest = false
        this.lastEarnedMedals = emptyList()
        this.eventQueue.clear()

        internalCells.clear()
        for (y in 0 until height) {
            for (x in 0 until width) {
                internalCells.add(BoardCell(x = x, y = y))
            }
        }
    }

    private fun clearHintIfTargeted(x: Int, y: Int) {
        val h = activeHint ?: return
        if (h.x == x && h.y == y) {
            activeHint = null
        }
    }

    private fun indexOf(x: Int, y: Int): Int? {
        if (x !in 0 until width || y !in 0 until height) return null
        return y * width + x
    }

    companion object {
        const val MAX_STEP_DT = 0.05f
    }
}

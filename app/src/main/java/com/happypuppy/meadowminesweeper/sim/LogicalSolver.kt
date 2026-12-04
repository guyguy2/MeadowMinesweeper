package com.happypuppy.meadowminesweeper.sim

import kotlin.math.abs

data class SolveReport(
    val solvableWithoutGuessing: Boolean,
    val revealedCount: Int,
    val totalSafeCount: Int,
    val solvedFraction: Float,
)

/**
 * Pure-Kotlin deterministic logical Minesweeper solver and hint analyzer.
 * Implements Single-Cell rules and Coupled Subset-Subtraction pair rules.
 */
object LogicalSolver {
    private const val CELL_COVERED = 0
    private const val CELL_REVEALED = 1
    private const val CELL_BEE_MARKED = 2

    fun evaluate(
        width: Int,
        height: Int,
        hasBee: BooleanArray,
        adjacentBees: IntArray,
        firstX: Int,
        firstY: Int,
    ): SolveReport {
        val total = width * height
        val state = IntArray(total)
        val queue = IntArray(total)
        var qHead = 0
        var qTail = 0
        var totalSafeCount = 0
        for (i in 0 until total) {
            if (!hasBee[i]) totalSafeCount++
        }

        var revealedCount = 0
        fun revealCell(idx: Int) {
            if (state[idx] != CELL_COVERED || hasBee[idx]) return
            state[idx] = CELL_REVEALED
            revealedCount++
            if (adjacentBees[idx] == 0) {
                queue[qTail++] = idx
            }
        }

        fun drainBfs() {
            while (qHead < qTail) {
                val cur = queue[qHead++]
                val cx = cur % width
                val cy = cur / width
                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cx + dx
                        if (nx < 0 || nx >= width) continue
                        val nIdx = ny * width + nx
                        if (state[nIdx] == CELL_COVERED && !hasBee[nIdx]) {
                            revealCell(nIdx)
                        }
                    }
                }
            }
        }

        val startIdx = firstY * width + firstX
        revealCell(startIdx)
        drainBfs()

        val frontier = IntArray(total)
        val unkA = IntArray(8)
        val unkB = IntArray(8)
        val diffBA = IntArray(8)
        val diffAB = IntArray(8)

        while (revealedCount < totalSafeCount) {
            var progress = false
            var frontierCount = 0
            for (i in 0 until total) {
                if (state[i] == CELL_REVEALED && adjacentBees[i] > 0) {
                    frontier[frontierCount++] = i
                }
            }

            // Pass 1: Single-cell rules
            for (fi in 0 until frontierCount) {
                val idx = frontier[fi]
                val cx = idx % width
                val cy = idx / width
                var marked = 0
                var unkCount = 0
                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cx + dx
                        if (nx < 0 || nx >= width) continue
                        val nIdx = ny * width + nx
                        when (state[nIdx]) {
                            CELL_BEE_MARKED -> marked++
                            CELL_COVERED -> unkA[unkCount++] = nIdx
                        }
                    }
                }
                if (unkCount == 0) continue
                val rem = adjacentBees[idx] - marked
                if (rem == 0) {
                    for (k in 0 until unkCount) {
                        revealCell(unkA[k])
                    }
                    progress = true
                } else if (rem == unkCount) {
                    for (k in 0 until unkCount) {
                        if (state[unkA[k]] == CELL_COVERED) {
                            state[unkA[k]] = CELL_BEE_MARKED
                            progress = true
                        }
                    }
                }
            }

            if (progress) {
                drainBfs()
                continue
            }

            // Pass 2: Coupled subset-subtraction / overlap bounds between nearby frontier cells
            var pairProgress = false
            for (i in 0 until frontierCount) {
                val idxA = frontier[i]
                val ax = idxA % width
                val ay = idxA / width
                var markedA = 0
                var countA = 0
                for (dy in -1..1) {
                    val ny = ay + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = ax + dx
                        if (nx < 0 || nx >= width) continue
                        val nIdx = ny * width + nx
                        when (state[nIdx]) {
                            CELL_BEE_MARKED -> markedA++
                            CELL_COVERED -> unkA[countA++] = nIdx
                        }
                    }
                }
                if (countA == 0) continue
                val remA = adjacentBees[idxA] - markedA

                for (j in i + 1 until frontierCount) {
                    val idxB = frontier[j]
                    val bx = idxB % width
                    val by = idxB / width
                    if (abs(ax - bx) > 2 || abs(ay - by) > 2) continue

                    var markedB = 0
                    var countB = 0
                    for (dy in -1..1) {
                        val ny = by + dy
                        if (ny < 0 || ny >= height) continue
                        for (dx in -1..1) {
                            if (dx == 0 && dy == 0) continue
                            val nx = bx + dx
                            if (nx < 0 || nx >= width) continue
                            val nIdx = ny * width + nx
                            when (state[nIdx]) {
                                CELL_BEE_MARKED -> markedB++
                                CELL_COVERED -> unkB[countB++] = nIdx
                            }
                        }
                    }
                    if (countB == 0) continue
                    val remB = adjacentBees[idxB] - markedB

                    var shared = 0
                    var diffABCount = 0
                    for (a in 0 until countA) {
                        val v = unkA[a]
                        var found = false
                        for (b in 0 until countB) {
                            if (unkB[b] == v) {
                                found = true
                                break
                            }
                        }
                        if (found) shared++ else diffAB[diffABCount++] = v
                    }
                    if (shared == 0) continue

                    var diffBACount = 0
                    for (b in 0 until countB) {
                        val v = unkB[b]
                        var found = false
                        for (a in 0 until countA) {
                            if (unkA[a] == v) {
                                found = true
                                break
                            }
                        }
                        if (!found) diffBA[diffBACount++] = v
                    }

                    if (diffABCount == 0 && diffBACount == 0) continue

                    val diffRemBA = remB - remA
                    if (diffRemBA == diffBACount) {
                        for (k in 0 until diffBACount) {
                            if (state[diffBA[k]] == CELL_COVERED) {
                                state[diffBA[k]] = CELL_BEE_MARKED
                                pairProgress = true
                            }
                        }
                        for (k in 0 until diffABCount) {
                            if (state[diffAB[k]] == CELL_COVERED) {
                                revealCell(diffAB[k])
                                pairProgress = true
                            }
                        }
                    } else if (remA - remB == diffABCount) {
                        for (k in 0 until diffABCount) {
                            if (state[diffAB[k]] == CELL_COVERED) {
                                state[diffAB[k]] = CELL_BEE_MARKED
                                pairProgress = true
                            }
                        }
                        for (k in 0 until diffBACount) {
                            if (state[diffBA[k]] == CELL_COVERED) {
                                revealCell(diffBA[k])
                                pairProgress = true
                            }
                        }
                    }
                }
            }

            if (pairProgress) {
                drainBfs()
            } else {
                break
            }
        }

        val fraction = if (totalSafeCount > 0) revealedCount.toFloat() / totalSafeCount.toFloat() else 1f
        return SolveReport(
            solvableWithoutGuessing = revealedCount == totalSafeCount,
            revealedCount = revealedCount,
            totalSafeCount = totalSafeCount,
            solvedFraction = fraction,
        )
    }

    /**
     * Finds the next logical move for Firefly Hint on the current player-visible board.
     * Priority: misplaced flag -> single-cell deduction -> coupled pair deduction -> fallback safe tile.
     */
    fun findNextDeduction(
        width: Int,
        height: Int,
        cells: List<BoardCell>,
    ): HintDeduction? {
        // 1. Check misplaced flags first so deductions remain sound.
        for (cell in cells) {
            if (cell.state == CellState.FLAGGED && !cell.hasBee) {
                return HintDeduction(
                    x = cell.x,
                    y = cell.y,
                    kind = HintKind.MISPLACED_FLAG,
                    message = "A flower flag looks misplaced here",
                )
            }
        }

        fun isMarkedBee(c: BoardCell): Boolean =
            c.state == CellState.FLAGGED || c.state == CellState.HONEY_SEALED

        val frontier = ArrayList<BoardCell>()
        for (cell in cells) {
            if (cell.state == CellState.REVEALED && cell.adjacentBees > 0) {
                frontier.add(cell)
            }
        }

        // 2. Single-cell deduction
        val unk = ArrayList<BoardCell>(8)
        for (cell in frontier) {
            unk.clear()
            var marked = 0
            for (dy in -1..1) {
                val ny = cell.y + dy
                if (ny < 0 || ny >= height) continue
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = cell.x + dx
                    if (nx < 0 || nx >= width) continue
                    val n = cells[ny * width + nx]
                    when {
                        isMarkedBee(n) -> marked++
                        n.state == CellState.COVERED -> unk.add(n)
                    }
                }
            }
            if (unk.isEmpty()) continue
            val rem = cell.adjacentBees - marked
            if (rem == 0) {
                val target = unk[0]
                return HintDeduction(
                    x = target.x,
                    y = target.y,
                    kind = HintKind.SAFE_TO_REVEAL,
                    message = "Logic guarantees a safe flower here",
                )
            }
            if (rem == unk.size) {
                val target = unk[0]
                return HintDeduction(
                    x = target.x,
                    y = target.y,
                    kind = HintKind.BEE_TO_FLAG,
                    message = "Clues confirm a sleepy bee here",
                )
            }
        }

        // 3. Coupled pair deduction
        val unkA = ArrayList<BoardCell>(8)
        val unkB = ArrayList<BoardCell>(8)
        for (i in frontier.indices) {
            val cellA = frontier[i]
            unkA.clear()
            var markedA = 0
            for (dy in -1..1) {
                val ny = cellA.y + dy
                if (ny < 0 || ny >= height) continue
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = cellA.x + dx
                    if (nx < 0 || nx >= width) continue
                    val n = cells[ny * width + nx]
                    when {
                        isMarkedBee(n) -> markedA++
                        n.state == CellState.COVERED -> unkA.add(n)
                    }
                }
            }
            if (unkA.isEmpty()) continue
            val remA = cellA.adjacentBees - markedA

            for (j in i + 1 until frontier.size) {
                val cellB = frontier[j]
                if (abs(cellA.x - cellB.x) > 2 || abs(cellA.y - cellB.y) > 2) continue
                unkB.clear()
                var markedB = 0
                for (dy in -1..1) {
                    val ny = cellB.y + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cellB.x + dx
                        if (nx < 0 || nx >= width) continue
                        val n = cells[ny * width + nx]
                        when {
                            isMarkedBee(n) -> markedB++
                            n.state == CellState.COVERED -> unkB.add(n)
                        }
                    }
                }
                if (unkB.isEmpty()) continue
                val remB = cellB.adjacentBees - markedB

                var shared = false
                for (a in unkA) {
                    if (unkB.contains(a)) {
                        shared = true
                        break
                    }
                }
                if (!shared) continue

                val diffAB = unkA.filter { !unkB.contains(it) }
                val diffBA = unkB.filter { !unkA.contains(it) }
                if (diffAB.isEmpty() && diffBA.isEmpty()) continue

                if (remB - remA == diffBA.size) {
                    if (diffAB.isNotEmpty()) {
                        val t = diffAB[0]
                        return HintDeduction(
                            x = t.x,
                            y = t.y,
                            kind = HintKind.SAFE_TO_REVEAL,
                            message = "Logic guarantees a safe flower here",
                        )
                    }
                    if (diffBA.isNotEmpty()) {
                        val t = diffBA[0]
                        return HintDeduction(
                            x = t.x,
                            y = t.y,
                            kind = HintKind.BEE_TO_FLAG,
                            message = "Clues confirm a sleepy bee here",
                        )
                    }
                } else if (remA - remB == diffAB.size) {
                    if (diffBA.isNotEmpty()) {
                        val t = diffBA[0]
                        return HintDeduction(
                            x = t.x,
                            y = t.y,
                            kind = HintKind.SAFE_TO_REVEAL,
                            message = "Logic guarantees a safe flower here",
                        )
                    }
                    if (diffAB.isNotEmpty()) {
                        val t = diffAB[0]
                        return HintDeduction(
                            x = t.x,
                            y = t.y,
                            kind = HintKind.BEE_TO_FLAG,
                            message = "Clues confirm a sleepy bee here",
                        )
                    }
                }
            }
        }

        // 4. Fallback: safe covered neighbor of a revealed tile, or any safe covered tile
        for (cell in frontier) {
            for (dy in -1..1) {
                val ny = cell.y + dy
                if (ny < 0 || ny >= height) continue
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = cell.x + dx
                    if (nx < 0 || nx >= width) continue
                    val n = cells[ny * width + nx]
                    if (n.state == CellState.COVERED && !n.hasBee) {
                        return HintDeduction(
                            x = n.x,
                            y = n.y,
                            kind = HintKind.FALLBACK_SAFE,
                            message = "Check the clues around this tile",
                        )
                    }
                }
            }
        }

        for (cell in cells) {
            if (cell.state == CellState.COVERED && !cell.hasBee) {
                return HintDeduction(
                    x = cell.x,
                    y = cell.y,
                    kind = HintKind.FALLBACK_SAFE,
                    message = "Check the clues around this tile",
                )
            }
        }
        return null
    }
}

package com.happypuppy.meadowminesweeper.sim

import kotlin.math.abs

data class GeneratedBoard(
    val width: Int,
    val height: Int,
    val seed: Long,
    val subAttempt: Int,
    val hasBee: BooleanArray,
    val adjacentBees: IntArray,
    val flowerVariants: Array<FlowerVariant>,
    val verifiedNoGuess: Boolean,
    val solvedFraction: Float,
)

/**
 * Deterministic seeded board generator enforcing a 3x3 safe clearing around the
 * player's first tap and verifying solvability via LogicalSolver within a bounded budget.
 */
object NoGuessBoardGenerator {
    const val DEFAULT_MAX_ATTEMPTS = 80

    fun generate(
        width: Int,
        height: Int,
        beeCount: Int,
        seed: Long,
        firstX: Int,
        firstY: Int,
        maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    ): GeneratedBoard {
        val total = width * height
        require(firstX in 0 until width && firstY in 0 until height) {
            "First tap ($firstX, $firstY) out of bounds for ${width}x$height"
        }

        val eligible = IntArray(total)
        var eligibleCount = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (abs(x - firstX) <= 1 && abs(y - firstY) <= 1) continue
                eligible[eligibleCount++] = y * width + x
            }
        }

        val clampedBees = beeCount.coerceIn(0, eligibleCount)
        val scratchEligible = IntArray(eligibleCount)
        val candidateBees = BooleanArray(total)
        val candidateAdj = IntArray(total)

        var bestBees: BooleanArray? = null
        var bestAdj: IntArray? = null
        var bestFraction = -1f
        var bestAttempt = 0
        var solved = false

        val attempts = maxAttempts.coerceAtLeast(1)
        for (attempt in 0 until attempts) {
            eligible.copyInto(scratchEligible, 0, 0, eligibleCount)
            val attemptSeed = seed xor ((attempt.toLong() + 1L) * -0x61c8864680b583ebL)
            val rng = SplitMix64(attemptSeed)

            candidateBees.fill(false)
            for (i in 0 until clampedBees) {
                val swapIdx = i + rng.nextInt(eligibleCount - i)
                val picked = scratchEligible[swapIdx]
                scratchEligible[swapIdx] = scratchEligible[i]
                scratchEligible[i] = picked
                candidateBees[picked] = true
            }

            computeAdjacency(width, height, candidateBees, candidateAdj)
            val report = LogicalSolver.evaluate(
                width = width,
                height = height,
                hasBee = candidateBees,
                adjacentBees = candidateAdj,
                firstX = firstX,
                firstY = firstY,
            )

            if (report.solvableWithoutGuessing) {
                bestBees = candidateBees.copyOf()
                bestAdj = candidateAdj.copyOf()
                bestFraction = report.solvedFraction
                bestAttempt = attempt
                solved = true
                break
            }

            if (report.solvedFraction > bestFraction) {
                bestBees = candidateBees.copyOf()
                bestAdj = candidateAdj.copyOf()
                bestFraction = report.solvedFraction
                bestAttempt = attempt
            }
        }

        val flowerRng = SplitMix64(seed xor 0x2545F4914F6CDD1DL)
        val variants = FlowerVariant.entries
        val flowers = Array(total) { variants[flowerRng.nextInt(variants.size)] }

        return GeneratedBoard(
            width = width,
            height = height,
            seed = seed,
            subAttempt = bestAttempt,
            hasBee = bestBees ?: candidateBees,
            adjacentBees = bestAdj ?: candidateAdj,
            flowerVariants = flowers,
            verifiedNoGuess = solved,
            solvedFraction = bestFraction.coerceAtLeast(0f),
        )
    }

    fun computeAdjacency(
        width: Int,
        height: Int,
        hasBee: BooleanArray,
        outAdj: IntArray,
    ) {
        outAdj.fill(0)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                if (hasBee[idx]) continue
                var count = 0
                for (dy in -1..1) {
                    val ny = y + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        if (nx < 0 || nx >= width) continue
                        if (hasBee[ny * width + nx]) count++
                    }
                }
                outAdj[idx] = count
            }
        }
    }
}

package com.marketwear.shared.ui

/**
 * Pure KMP bipolar gauge math mirroring the formally verified TypeScript module
 * (`src/utils/bipolarGaugeMath.ts`) proven via PDD Kit (LemmaScript + Lean 4).
 *
 * Formal invariants enforced across all integers:
 * - `clampProgressUnits(deltaUnits)` always returns a value in `[0, 1000]`,
 *   centered at `500` when `deltaUnits == 0`.
 * - `classifySentimentCode(deltaBps)` returns `1` (bullish) for `> 5` bps,
 *   `-1` (bearish) for `< -5` bps, and `0` (neutral) for `[-5, 5]` bps.
 */
object BipolarGaugeMath {
    const val MIN_PROGRESS: Int = 0
    const val MIDPOINT_PROGRESS: Int = 500
    const val MAX_PROGRESS: Int = 1000
    const val NEUTRAL_BAND_BPS: Int = 5

    fun clampProgressUnits(deltaUnits: Int): Int {
        val raw = MIDPOINT_PROGRESS + deltaUnits
        if (raw < MIN_PROGRESS) {
            return MIN_PROGRESS
        }
        if (raw > MAX_PROGRESS) {
            return MAX_PROGRESS
        }
        return raw
    }

    fun classifySentimentCode(deltaBps: Int): Int {
        if (deltaBps > NEUTRAL_BAND_BPS) {
            return 1
        }
        if (deltaBps < -NEUTRAL_BAND_BPS) {
            return -1
        }
        return 0
    }
}

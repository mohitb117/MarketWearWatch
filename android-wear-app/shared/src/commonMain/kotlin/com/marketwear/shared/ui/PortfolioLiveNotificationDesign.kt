package com.marketwear.shared.ui

import kotlin.math.round

object PortfolioLiveNotificationDesign {
    const val COLOR_GAIN_GREEN: Int = 0xFF00E676.toInt() // Striking Material Green A400
    const val COLOR_LOSS_RED: Int = 0xFFFF1744.toInt()   // Striking Material Red A400
    const val COLOR_FLAT_SILVER: Int = 0xFFE2E8F0.toInt() // Clean Light Silver
    const val COLOR_CHECKPOINT_WHITE: Int = 0xFFFFFFFF.toInt() // Pure White Checkpoint
    const val COLOR_DARK_TRACK: Int = 0xFF334155.toInt() // Deep Slate Track

    const val MIDPOINT_POSITION: Int = 500
    const val MAX_POSITION: Int = 1000

    data class SegmentSpec(
        val startRatio: Float,
        val endRatio: Float,
        val length: Int,
        val color: Int
    )

    data class NotificationDesignState(
        val progress: Int,
        val color: Int,
        val trackerEmoji: String,
        val segments: List<SegmentSpec>
    )

    fun resolve(percentChange: Double): NotificationDesignState {
        val progress = calculateProgress(percentChange)
        val color = resolveColor(percentChange)
        val emoji = resolveTrackerEmoji(percentChange)
        val segments = buildSegments(progress, color)
        return NotificationDesignState(progress, color, emoji, segments)
    }

    fun calculateProgress(percentChange: Double): Int {
        val deltaUnits = round(percentChange * 10.0).toInt()
        return (MIDPOINT_POSITION + deltaUnits).coerceIn(0, MAX_POSITION)
    }

    fun resolveColor(percentChange: Double): Int {
        return when {
            percentChange > 0.05 -> COLOR_GAIN_GREEN
            percentChange < -0.05 -> COLOR_LOSS_RED
            else -> COLOR_FLAT_SILVER
        }
    }

    fun resolveTrackerEmoji(percentChange: Double): String {
        return when {
            percentChange > 0.05 -> "🚀"
            percentChange < -0.05 -> "🚑"
            else -> "⚖️"
        }
    }

    fun buildSegments(progress: Int, color: Int): List<SegmentSpec> {
        val clampedProgress = progress.coerceIn(0, MAX_POSITION)
        val segments = mutableListOf<SegmentSpec>()

        if (clampedProgress >= MIDPOINT_POSITION) {
            // Segment 0: 0% to 50% (Dark Track)
            segments.add(
                SegmentSpec(
                    startRatio = 0.0f,
                    endRatio = 0.50f,
                    length = MIDPOINT_POSITION,
                    color = COLOR_DARK_TRACK
                )
            )
            // Segment 1: 50% to Progress (Gain Color)
            val gainLength = (clampedProgress - MIDPOINT_POSITION).coerceAtLeast(1)
            val progressRatio = (clampedProgress.toFloat() / MAX_POSITION.toFloat()).coerceIn(0.50f, 1.0f)
            segments.add(
                SegmentSpec(
                    startRatio = 0.50f,
                    endRatio = progressRatio,
                    length = gainLength,
                    color = color
                )
            )
            // Segment 2: Progress to 100% (Dark Track) if any remaining
            if (progressRatio < 1.0f) {
                val tailLength = (MAX_POSITION - clampedProgress).coerceAtLeast(1)
                segments.add(
                    SegmentSpec(
                        startRatio = progressRatio,
                        endRatio = 1.0f,
                        length = tailLength,
                        color = COLOR_DARK_TRACK
                    )
                )
            }
        } else {
            // Segment 0: 0% to Progress (Dark Track) if any
            val progressRatio = (clampedProgress.toFloat() / MAX_POSITION.toFloat()).coerceIn(0.0f, 0.50f)
            if (progressRatio > 0.0f) {
                segments.add(
                    SegmentSpec(
                        startRatio = 0.0f,
                        endRatio = progressRatio,
                        length = clampedProgress,
                        color = COLOR_DARK_TRACK
                    )
                )
            }
            // Segment 1: Progress to 50% (Loss Color)
            val lossLength = (MIDPOINT_POSITION - clampedProgress).coerceAtLeast(1)
            segments.add(
                SegmentSpec(
                    startRatio = progressRatio,
                    endRatio = 0.50f,
                    length = lossLength,
                    color = color
                )
            )
            // Segment 2: 50% to 100% (Dark Track)
            segments.add(
                SegmentSpec(
                    startRatio = 0.50f,
                    endRatio = 1.0f,
                    length = MIDPOINT_POSITION,
                    color = COLOR_DARK_TRACK
                )
            )
        }

        return segments
    }
}

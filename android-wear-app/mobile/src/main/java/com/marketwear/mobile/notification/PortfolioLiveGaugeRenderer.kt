package com.marketwear.mobile.notification

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.marketwear.shared.ui.PortfolioLiveUpdateSpec

/**
 * High-fidelity Android Canvas renderer that draws the 50%-centered intraday portfolio
 * fluctuation gauge for live notification RemoteViews.
 *
 * Visual hierarchy:
 * - Rounded background track (Slate 700 with Slate 600 border for high contrast against dark cards)
 * - 50% Morning Baseline marker (Crisp white vertical pill at 100.0)
 * - Gain/Loss colored progress fill from 50% baseline to current progress (vibrant Mint or Coral)
 * - Elevated indicator needle / thumb circle with glowing white border
 * - Range milestone labels (-5%, 100.0 Open, +5%) for full view
 */
object PortfolioLiveGaugeRenderer {

    fun calculateProgressFraction(spec: PortfolioLiveUpdateSpec): Float {
        return (spec.progress.toFloat() / spec.maxProgress.toFloat()).coerceIn(0.04f, 0.96f)
    }

    fun renderGaugeBitmap(
        spec: PortfolioLiveUpdateSpec,
        width: Int = 640,
        height: Int = 84,
        isCompact: Boolean = false
    ): Bitmap {
        val targetHeight = if (isCompact) 44 else height
        val bitmap = Bitmap.createBitmap(width, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val trackTop = if (isCompact) 8f else 10f
        val trackBottom = if (isCompact) 36f else 46f
        val trackHeight = trackBottom - trackTop
        val cornerRadius = trackHeight / 2f
        val trackRect = RectF(4f, trackTop, width.toFloat() - 4f, trackBottom)

        // 1. Background Track (Slate 700 with Slate 500 border for high visibility)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(trackRect, cornerRadius, cornerRadius, bgPaint)

        val trackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawRoundRect(trackRect, cornerRadius, cornerRadius, trackBorderPaint)

        val centerX = width * 0.5f

        // 2. Active Progress Fill from Center Baseline (50%) to Current Progress
        val progressFraction = calculateProgressFraction(spec)
        val currentX = width * progressFraction

        val accentColor = PortfolioLiveNotificationManager.resolveHighContrastChipColor(spec)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }

        if (currentX >= centerX) {
            // Upward gain: green fill from 50% baseline rightward to currentX
            val fillRect = RectF(centerX, trackTop + 2f, currentX, trackBottom - 2f)
            canvas.drawRoundRect(fillRect, 4f, 4f, fillPaint)
        } else {
            // Downward loss: red fill leaning to the left from currentX rightward to 50% baseline
            val fillRect = RectF(currentX, trackTop + 2f, centerX, trackBottom - 2f)
            canvas.drawRoundRect(fillRect, 4f, 4f, fillPaint)
        }

        // 3. Center Baseline Marker (100.00 Morning Open at 50%)
        val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(centerX, trackTop - 3f, centerX, trackBottom + 3f, baselinePaint)

        // 4. Milestone Tick Marks at 45% (-5%) and 55% (+5%)
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val tick45X = width * 0.45f
        val tick55X = width * 0.55f
        canvas.drawLine(tick45X, trackTop + 4f, tick45X, trackBottom - 4f, tickPaint)
        canvas.drawLine(tick55X, trackTop + 4f, tick55X, trackBottom - 4f, tickPaint)

        // 5. Elevated Indicator Needle / Thumb with Dynamic Tracker Emoji (🚀 or 🚑)
        val thumbRadius = trackHeight * 0.56f
        val thumbCenterY = (trackTop + trackBottom) / 2f

        val thumbBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val thumbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }

        canvas.drawCircle(currentX, thumbCenterY, thumbRadius, thumbFillPaint)
        canvas.drawCircle(currentX, thumbCenterY, thumbRadius, thumbBorderPaint)

        // Render dynamic tracker emoji inside or directly on the elevated thumb
        val trackerEmoji = spec.trackerEmoji.ifBlank {
            if (currentX > centerX) "🚀" else if (currentX < centerX) "🚑" else "⚖️"
        }
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = if (isCompact) 18f else 22f
            textAlign = Paint.Align.CENTER
        }
        val fontMetrics = emojiPaint.fontMetrics
        val textCenterOffset = (fontMetrics.ascent + fontMetrics.descent) / 2f
        val emojiY = thumbCenterY - textCenterOffset
        canvas.drawText(trackerEmoji, currentX, emojiY, emojiPaint)

        // 6. Text Labels Below Track (Full Expanded Mode)
        if (!isCompact) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 19f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }

            val textY = targetHeight.toFloat() - 6f

            // Left bound label
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = Color.parseColor("#94A3B8")
            canvas.drawText("-10%", 8f, textY, textPaint)

            // -5% (45%) tick label
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.parseColor("#FCA5A5")
            canvas.drawText("-5%", tick45X, textY, textPaint)

            // Center baseline label
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.WHITE
            canvas.drawText("100.0 Open", centerX, textY, textPaint)

            // +5% (55%) tick label
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.parseColor("#86EFAC")
            canvas.drawText("+5%", tick55X, textY, textPaint)

            // Right bound label
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.color = Color.parseColor("#94A3B8")
            canvas.drawText("+10%", width - 8f, textY, textPaint)
        }

        return bitmap
    }
}

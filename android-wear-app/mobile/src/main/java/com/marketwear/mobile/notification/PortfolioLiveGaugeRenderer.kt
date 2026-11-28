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
        val progressFraction = (spec.progress.toFloat() / spec.maxProgress.toFloat()).coerceIn(0.02f, 0.98f)
        val currentX = width * progressFraction

        val accentColor = PortfolioLiveNotificationManager.resolveHighContrastChipColor(spec)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }

        if (currentX >= centerX) {
            val fillRect = RectF(centerX, trackTop + 2f, currentX, trackBottom - 2f)
            canvas.drawRoundRect(fillRect, 4f, 4f, fillPaint)
        } else {
            val fillRect = RectF(currentX, trackTop + 2f, centerX, trackBottom - 2f)
            canvas.drawRoundRect(fillRect, 4f, 4f, fillPaint)
        }

        // 3. Center Baseline Marker (100.00 Morning Open)
        val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(centerX, trackTop - 3f, centerX, trackBottom + 3f, baselinePaint)

        // 4. Milestone Tick Marks at 25% and 75%
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(width * 0.25f, trackTop + 4f, width * 0.25f, trackBottom - 4f, tickPaint)
        canvas.drawLine(width * 0.75f, trackTop + 4f, width * 0.75f, trackBottom - 4f, tickPaint)

        // 5. Elevated Indicator Needle / Thumb at current progress
        val thumbRadius = trackHeight * 0.52f
        val thumbCenterY = (trackTop + trackBottom) / 2f

        val thumbBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }
        val thumbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }

        canvas.drawCircle(currentX, thumbCenterY, thumbRadius, thumbFillPaint)
        canvas.drawCircle(currentX, thumbCenterY, thumbRadius, thumbBorderPaint)

        // 6. Text Labels Below Track (Full Expanded Mode)
        if (!isCompact) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 20f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }

            val textY = targetHeight.toFloat() - 6f
            // Left bound label
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = Color.parseColor("#CBD5E1")
            canvas.drawText("-5%", 8f, textY, textPaint)

            // Center baseline label
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.WHITE
            canvas.drawText("100.0 Open", centerX, textY, textPaint)

            // Right bound label
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.color = Color.parseColor("#CBD5E1")
            canvas.drawText("+5%", width - 8f, textY, textPaint)
        }

        return bitmap
    }
}

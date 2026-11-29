package com.marketwear.shared.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Icon

object PortfolioTrackerIconFactory {

    /**
     * Creates a high-contrast circular thumb icon for the system notification seek bar and watch badge.
     * Dimensions default to 96x96 px (scaled cleanly by SystemUI / OngoingSeekBarCreator / Wear OS).
     */
    fun createTrackerBitmap(
        emoji: String,
        color: Int,
        size: Int = 96,
        bitmapFactory: (Int, Int, Bitmap.Config) -> Bitmap? = { w, h, cfg ->
            runCatching { Bitmap.createBitmap(w, h, cfg) }.getOrNull()
        },
        canvasFactory: (Bitmap) -> Canvas? = { bmp ->
            runCatching { Canvas(bmp) }.getOrNull()
        }
    ): Bitmap? {
        val bitmap = bitmapFactory(size, size, Bitmap.Config.ARGB_8888) ?: return null
        val canvas = canvasFactory(bitmap) ?: return bitmap

        // Circular background filled with accent color
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size / 2f, size / 2f, (size / 2f) - 4f, bgPaint)

        // Luminous white outline ring
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            strokeWidth = 5f
            style = Paint.Style.STROKE
        }
        canvas.drawCircle(size / 2f, size / 2f, (size / 2f) - 4f, borderPaint)

        // Centered emoji
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size * 0.52f
            textAlign = Paint.Align.CENTER
        }
        val fontMetrics = textPaint.fontMetrics
        val y = if (fontMetrics != null) {
            (size / 2f) - (fontMetrics.ascent + fontMetrics.descent) / 2f
        } else {
            size / 2f
        }
        canvas.drawText(emoji, size / 2f, y, textPaint)

        return bitmap
    }

    fun createTrackerIcon(
        emoji: String,
        color: Int,
        size: Int = 96,
        bitmapFactory: (Int, Int, Bitmap.Config) -> Bitmap? = { w, h, cfg ->
            runCatching { Bitmap.createBitmap(w, h, cfg) }.getOrNull()
        },
        canvasFactory: (Bitmap) -> Canvas? = { bmp ->
            runCatching { Canvas(bmp) }.getOrNull()
        },
        iconFactory: (Bitmap) -> Icon? = { bmp ->
            runCatching { Icon.createWithBitmap(bmp) }.getOrNull()
        }
    ): Icon? {
        val bitmap = createTrackerBitmap(emoji, color, size, bitmapFactory, canvasFactory) ?: return null
        return iconFactory(bitmap)
    }
}

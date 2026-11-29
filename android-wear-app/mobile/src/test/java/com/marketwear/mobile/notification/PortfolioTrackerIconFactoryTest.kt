package com.marketwear.mobile.notification

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.mockito.Mockito

class PortfolioTrackerIconFactoryTest {

    @Test
    fun testCreateTrackerIconReturnsValidIcon() {
        val mockBitmap = Mockito.mock(Bitmap::class.java)
        val mockCanvas = Mockito.mock(Canvas::class.java)
        val mockIcon = Mockito.mock(Icon::class.java)

        val rocketIcon = PortfolioTrackerIconFactory.createTrackerIcon(
            emoji = "🚀",
            color = 0xFF00E676.toInt(),
            bitmapFactory = { _, _, _ -> mockBitmap },
            canvasFactory = { _ -> mockCanvas },
            iconFactory = { _ -> mockIcon }
        )
        assertNotNull(rocketIcon)

        val ambulanceIcon = PortfolioTrackerIconFactory.createTrackerIcon(
            emoji = "🚑",
            color = 0xFFFF1744.toInt(),
            bitmapFactory = { _, _, _ -> mockBitmap },
            canvasFactory = { _ -> mockCanvas },
            iconFactory = { _ -> mockIcon }
        )
        assertNotNull(ambulanceIcon)

        val flatIcon = PortfolioTrackerIconFactory.createTrackerIcon(
            emoji = "⚖️",
            color = 0xFFE2E8F0.toInt(),
            bitmapFactory = { _, _, _ -> mockBitmap },
            canvasFactory = { _ -> mockCanvas },
            iconFactory = { _ -> mockIcon }
        )
        assertNotNull(flatIcon)

        // Verify canvas draw operations occurred
        Mockito.verify(mockCanvas, Mockito.atLeastOnce()).drawCircle(
            Mockito.anyFloat(), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any()
        )
        Mockito.verify(mockCanvas, Mockito.atLeastOnce()).drawText(
            Mockito.eq("🚀"), Mockito.anyFloat(), Mockito.anyFloat(), Mockito.any()
        )
    }
}

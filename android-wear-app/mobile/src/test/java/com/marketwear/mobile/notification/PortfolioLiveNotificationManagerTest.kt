package com.marketwear.mobile.notification

import android.app.Notification
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Resources
import com.marketwear.shared.model.IndexQuote
import com.marketwear.shared.model.PortfolioRegistry
import com.marketwear.shared.ui.PortfolioLiveNotificationDesign
import com.marketwear.shared.ui.PortfolioLiveUpdateFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito

class PortfolioLiveNotificationManagerTest {

    private fun sampleQuote(pct: Double): IndexQuote {
        return IndexQuote(
            symbol = PortfolioRegistry.PORTFOLIO_SYMBOL,
            name = "Portfolio Score",
            price = 100.0 + pct,
            change = pct,
            percentChange = pct,
            dayHigh = 110.0,
            dayLow = 90.0,
            lastUpdated = 1700000000000L,
            category = "PORTFOLIO"
        )
    }

    @Test
    fun testNotificationHasNoCustomContentViews() {
        val mockContext = Mockito.mock(Context::class.java)
        val mockResources = Mockito.mock(Resources::class.java)
        val appInfo = ApplicationInfo().apply { targetSdkVersion = 36 }

        Mockito.`when`(mockContext.resources).thenReturn(mockResources)
        Mockito.`when`(mockContext.packageName).thenReturn("com.marketwear.indices")
        Mockito.`when`(mockContext.applicationInfo).thenReturn(appInfo)

        val manager = PortfolioLiveNotificationManager(mockContext)
        val spec = PortfolioLiveUpdateFormatter.buildSpec(sampleQuote(1.93))

        val notification = manager.buildNotificationForTesting(spec, isAndroid16 = true)

        // Strict Requirement: MUST NOT HAVE ANY customContentView set (no RemoteViews)
        assertNull("contentView must be null", notification.contentView)
        assertNull("bigContentView must be null", notification.bigContentView)
        assertNull("headsUpContentView must be null", notification.headsUpContentView)
        assertNotNull("extras must not be null", notification.extras)
    }

    @Test
    fun testResolveHighContrastChipColor() {
        val gainSpec = PortfolioLiveUpdateFormatter.buildSpec(sampleQuote(1.93))
        assertEquals(
            PortfolioLiveNotificationDesign.COLOR_GAIN_GREEN,
            PortfolioLiveNotificationManager.resolveHighContrastChipColor(gainSpec)
        )

        val lossSpec = PortfolioLiveUpdateFormatter.buildSpec(sampleQuote(-2.5))
        assertEquals(
            PortfolioLiveNotificationDesign.COLOR_LOSS_RED,
            PortfolioLiveNotificationManager.resolveHighContrastChipColor(lossSpec)
        )

        val flatSpec = PortfolioLiveUpdateFormatter.buildSpec(sampleQuote(0.0))
        assertEquals(
            PortfolioLiveNotificationDesign.COLOR_FLAT_SILVER,
            PortfolioLiveNotificationManager.resolveHighContrastChipColor(flatSpec)
        )
    }
}

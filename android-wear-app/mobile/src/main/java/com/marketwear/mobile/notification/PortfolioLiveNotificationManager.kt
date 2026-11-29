package com.marketwear.mobile.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.marketwear.mobile.MainActivity
import com.marketwear.mobile.R
import com.marketwear.shared.model.IndexQuote
import com.marketwear.shared.model.PortfolioRegistry
import com.marketwear.shared.ui.LiveNotificationDeliveryState
import com.marketwear.shared.ui.LiveNotificationPreference
import com.marketwear.shared.ui.MarketUiStateBuilder
import com.marketwear.shared.ui.NotificationExpansionMode
import com.marketwear.shared.ui.PortfolioLiveNotificationDesign
import com.marketwear.shared.ui.PortfolioLiveUpdateFormatter
import com.marketwear.shared.ui.PortfolioLiveUpdateSpec
import com.marketwear.shared.ui.PortfolioMomentumBand
import com.marketwear.shared.ui.PortfolioWeightMode

/**
 * Renders pure native Android Live Update Notifications using standard [Notification.ProgressStyle]
 * and Samsung One UI 7 Ongoing Activity system contract:
 * - Status Bar Chip: directional arrow small icon + short critical text (e.g. 🚀 +1.93%)
 * - Native System Card: striking neon green/red segmented progress bar with a 50% midpoint balance checkpoint
 * - Dynamic Tracker Icon: 🚀 (rocket) for gains, 🚑 (ambulance) for losses, ⚖️ for flat balance
 * - STRICT REQUIREMENT: Absolutely NO [android.widget.RemoteViews] or customContentView set.
 */
class PortfolioLiveNotificationManager(private val context: Context) {

    private val notificationManager: NotificationManager? = runCatching {
        context.getSystemService(NotificationManager::class.java)
    }.getOrNull()

    companion object {
        private const val LEGACY_CHANNEL_V2 = "marketwear_portfolio_live_v2"
        private const val LEGACY_CHANNEL_V3 = "marketwear_portfolio_live_v3"
        private const val LEGACY_CHANNEL_V4 = "marketwear_portfolio_live"
        private const val LEGACY_CHANNEL_V5 = "marketwear_portfolio_live_v5"
        const val CHANNEL_ID = "marketwear_portfolio_live_v6"
        const val CHANNEL_NAME = "Portfolio Live Updates"
        const val NOTIFICATION_ID = 1001
        private const val REQUEST_CODE_LAUNCH = 1001
        private const val REQUEST_CODE_TOGGLE_EXPANSION = 1002
        private const val REQUEST_CODE_TOGGLE_WEIGHT_MODE = 1003
        private const val ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS =
            "android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS"

        @DrawableRes
        fun statusTrackerIconRes(band: PortfolioMomentumBand): Int = when (band) {
            PortfolioMomentumBand.FLAT -> R.drawable.ic_stat_scales
            PortfolioMomentumBand.MILD_GAIN,
            PortfolioMomentumBand.MODERATE_GAIN,
            PortfolioMomentumBand.STRONG_GAIN -> R.drawable.ic_stat_rocket
            PortfolioMomentumBand.MILD_LOSS,
            PortfolioMomentumBand.MODERATE_LOSS,
            PortfolioMomentumBand.STRONG_LOSS -> R.drawable.ic_stat_ambulance
        }

        @Deprecated("Use statusTrackerIconRes", ReplaceWith("statusTrackerIconRes(band)"))
        fun statusArrowIconRes(band: PortfolioMomentumBand): Int = statusTrackerIconRes(band)

        fun resolveHighContrastChipColor(spec: PortfolioLiveUpdateSpec): Int {
            return PortfolioLiveNotificationDesign.resolveColor(spec.percentChange)
        }
    }

    fun isNotificationPermissionGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canPostPromotedNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < 36) return true
        return try {
            notificationManager?.canPostPromotedNotifications() ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun resolveDeliveryState(preference: LiveNotificationPreference): LiveNotificationDeliveryState {
        return when (preference) {
            LiveNotificationPreference.PAUSED -> LiveNotificationDeliveryState.PAUSED_BY_USER
            LiveNotificationPreference.ACTIVE -> when {
                !isNotificationPermissionGranted() -> LiveNotificationDeliveryState.PERMISSION_REQUIRED
                !canPostPromotedNotifications() -> LiveNotificationDeliveryState.STANDARD_ONGOING_NEEDS_OPT_IN
                else -> LiveNotificationDeliveryState.PROMOTED_LIVE_UPDATE
            }
        }
    }

    fun createPromotionSettingsIntent(): Intent {
        val packageManager = context.packageManager
        val promoIntent = Intent(ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (promoIntent.resolveActivity(packageManager) != null) {
            return promoIntent
        }
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }

    fun showOrUpdateFromDashboard(
        dashboard: com.marketwear.shared.ui.MarketDashboardState,
        expansionMode: NotificationExpansionMode = NotificationExpansionMode.EXPANDED
    ) {
        showOrUpdate(dashboard.portfolioState.liveUpdateSpec, expansionMode)
    }

    fun showOrUpdateFromQuotes(
        quotes: List<IndexQuote>,
        weightMode: PortfolioWeightMode = PortfolioWeightMode.NORMALIZED_100,
        disabledHoldingIds: Set<String> = emptySet(),
        customWeights: Map<String, Double> = emptyMap(),
        expansionMode: NotificationExpansionMode = NotificationExpansionMode.EXPANDED
    ) {
        val portfolioQuote = quotes.firstOrNull { it.symbol == PortfolioRegistry.PORTFOLIO_SYMBOL } ?: return
        val cardState = MarketUiStateBuilder.buildPortfolioCardState(
            normalizedQuote = portfolioQuote,
            weightMode = weightMode,
            disabledHoldingIds = disabledHoldingIds,
            customWeights = customWeights
        )
        showOrUpdate(cardState.liveUpdateSpec, expansionMode)
    }

    fun showOrUpdate(
        spec: PortfolioLiveUpdateSpec,
        expansionMode: NotificationExpansionMode = NotificationExpansionMode.EXPANDED
    ) {
        if (!isNotificationPermissionGranted()) return
        ensureChannelCreated()

        val launchIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_LAUNCH,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleExpansionIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TOGGLE_EXPANSION,
            Intent(context, PortfolioNotificationActionReceiver::class.java).apply {
                action = PortfolioNotificationActionReceiver.ACTION_TOGGLE_EXPANSION_MODE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleWeightModeIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TOGGLE_WEIGHT_MODE,
            Intent(context, PortfolioNotificationActionReceiver::class.java).apply {
                action = PortfolioNotificationActionReceiver.ACTION_TOGGLE_WEIGHT_MODE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            buildAndroid16ProgressNotification(
                spec = spec,
                expansionMode = expansionMode,
                launchIntent = launchIntent,
                toggleExpansionIntent = toggleExpansionIntent,
                toggleWeightModeIntent = toggleWeightModeIntent
            )
        } else {
            buildLegacyProgressNotification(
                spec = spec,
                expansionMode = expansionMode,
                launchIntent = launchIntent,
                toggleExpansionIntent = toggleExpansionIntent,
                toggleWeightModeIntent = toggleWeightModeIntent
            )
        }

        // Start or update the ForegroundService so Android 14/15/16 and Samsung One UI 7
        // mark this notification with FLAG_FOREGROUND_SERVICE (isForegroundService=true),
        // making it non-dismissible and eligible for PromotedOngoing / NowBar status bar chip.
        runCatching {
            PortfolioLiveForegroundService.startOrUpdate(context, notification)
        }.onFailure {
            notificationManager?.notify(NOTIFICATION_ID, notification)
        }
    }

    fun dismiss() {
        runCatching { PortfolioLiveForegroundService.stop(context) }
        notificationManager?.cancel(NOTIFICATION_ID)
    }

    internal fun buildNotificationForTesting(
        spec: PortfolioLiveUpdateSpec,
        isAndroid16: Boolean = true,
        testIntent: PendingIntent? = null
    ): Notification {
        val launchIntent = testIntent ?: runCatching {
            PendingIntent.getActivity(
                context,
                REQUEST_CODE_LAUNCH,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }.getOrNull()
        val dummyIntent = launchIntent ?: runCatching {
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }.getOrNull()

        return if (isAndroid16) {
            buildAndroid16ProgressNotification(
                spec = spec,
                expansionMode = NotificationExpansionMode.EXPANDED,
                launchIntent = launchIntent,
                toggleExpansionIntent = dummyIntent,
                toggleWeightModeIntent = dummyIntent
            )
        } else {
            buildLegacyProgressNotification(
                spec = spec,
                expansionMode = NotificationExpansionMode.EXPANDED,
                launchIntent = launchIntent,
                toggleExpansionIntent = dummyIntent,
                toggleWeightModeIntent = dummyIntent
            )
        }
    }

    @SuppressLint("NewApi")
    private fun buildAndroid16ProgressNotification(
        spec: PortfolioLiveUpdateSpec,
        expansionMode: NotificationExpansionMode,
        launchIntent: PendingIntent?,
        toggleExpansionIntent: PendingIntent?,
        toggleWeightModeIntent: PendingIntent?
    ): Notification {
        val trackerIconRes = statusTrackerIconRes(spec.momentumBand)
        val trackerEmoji = spec.trackerEmoji.ifBlank {
            PortfolioLiveNotificationDesign.resolveTrackerEmoji(spec.percentChange)
        }
        val chipText = "$trackerEmoji ${spec.shortCriticalText}".trim()
        val chipColor = PortfolioLiveNotificationDesign.resolveColor(spec.percentChange)
        val now = System.currentTimeMillis()

        val (titleText, bodyText, toggleLabel) = when (expansionMode) {
            NotificationExpansionMode.COLLAPSED -> Triple(
                spec.collapsedTitle,
                spec.collapsedSubtitle,
                "Expanded View"
            )
            NotificationExpansionMode.EXPANDED -> Triple(
                spec.expandedTitle,
                spec.expandedSubtitle,
                "Collapsed View"
            )
        }

        val trackerIcon = PortfolioTrackerIconFactory.createTrackerIcon(trackerEmoji, chipColor)

        // Native Android 16 ProgressStyle
        val progressStyle = Notification.ProgressStyle()
        runCatching { progressStyle.setProgress(spec.progress) }
        if (trackerIcon != null) {
            runCatching { progressStyle.setProgressTrackerIcon(trackerIcon) }
        }

        // 50% midpoint balance checkpoint (Position 500)
        try {
            val midpoint = Notification.ProgressStyle.Point(PortfolioLiveNotificationDesign.MIDPOINT_POSITION)
                .setColor(PortfolioLiveNotificationDesign.COLOR_CHECKPOINT_WHITE)
            progressStyle.setProgressPoints(listOf(midpoint))
        } catch (_: Exception) {}

        // Android 16 Progress Segments
        val segments = PortfolioLiveNotificationDesign.buildSegments(spec.progress, chipColor)
        try {
            val android16Segments = segments.map { seg ->
                Notification.ProgressStyle.Segment(seg.length).setColor(seg.color)
            }
            progressStyle.setProgressSegments(android16Segments)
        } catch (_: Exception) {}

        // Translate segments to Samsung Ongoing Activity Array<Bundle>
        val samsungSegments = segments.map { seg ->
            Bundle().apply {
                putFloat("android.ongoingActivityNoti.progressSegments.segmentStart", seg.startRatio)
                putInt("android.ongoingActivityNoti.progressSegments.segmentColor", seg.color)
            }
        }.toTypedArray()

        // Pure native notification builder - Zero RemoteViews!
        val builder = Notification.Builder(context, CHANNEL_ID).apply {
            setSmallIcon(trackerIconRes)
            setContentTitle(titleText)
            setContentText(bodyText)
            setSubText(spec.subText)
            setShortCriticalText(chipText)
            setWhen(now)
            setShowWhen(true)
            setProgress(spec.maxProgress, spec.progress, false)
            setColor(chipColor)
            setOngoing(true)
            setLocalOnly(true)
            setOnlyAlertOnce(true)
            setRequestPromotedOngoing(true)
            setVisibility(Notification.VISIBILITY_PUBLIC)
            setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            setCategory(Notification.CATEGORY_PROGRESS)
            if (launchIntent != null) setContentIntent(launchIntent)
            setStyle(progressStyle)
            if (toggleExpansionIntent != null) {
                addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(context, trackerIconRes),
                        toggleLabel,
                        toggleExpansionIntent
                    ).build()
                )
            }
            if (toggleWeightModeIntent != null) {
                addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(context, trackerIconRes),
                        "Toggle Norm",
                        toggleWeightModeIntent
                    ).build()
                )
            }
        }

        val chipExtras = Bundle().apply {
            putCharSequence("android.shortCriticalText", chipText)
            putBoolean("android.requestPromotedOngoing", true)
            putString("android.ongoingActivityNoti.chipExpandedText", chipText)
            putString("android.ongoingActivityNoti.chipText", chipText)
            putString("android.ongoingActivityPrimaryInfo", chipText)
            putString("android.ongoingActivityNoti.primaryInfo", chipText)
            putString("android.ongoingActivityNoti.nowbarPrimaryInfo", chipText)
            putBoolean("android.ongoingActivityNoti.show", true)
            putInt("android.ongoingActivityNoti.style", 1)
            putInt("android.ongoingActivityNoti.chipColor", chipColor)
            putInt("android.ongoingActivityNoti.primaryColor", chipColor)
            putInt("android.ongoingActivityCardIconBg", chipColor)
            putInt("android.ongoingActivityNoti.progress", spec.progress)
            putInt("android.ongoingActivityNoti.progressMax", spec.maxProgress)
            putInt("android.ongoingActivityNoti.progressSegments.progressColor", chipColor)
            putInt("android.ongoingActivityNoti.progressColor", chipColor)
            putParcelableArray("android.ongoingActivityNoti.progressSegments", samsungSegments)
            if (trackerIcon != null) {
                putParcelable("android.ongoingActivityNoti.progressSegments.icon", trackerIcon)
                putParcelable("android.ongoingActivityNoti.secondaryInfoIcon", trackerIcon)
            }
            putBoolean("android.ongoingActivityNoti.progressIndeterminate", false)
            putInt("android.progress", spec.progress)
            putInt("android.progressMax", spec.maxProgress)
            putBoolean("android.progressIndeterminate", false)
        }
        builder.addExtras(chipExtras)

        return runCatching { builder.build() }.getOrNull() ?: Notification().apply { this.extras = chipExtras }
    }

    private fun buildLegacyProgressNotification(
        spec: PortfolioLiveUpdateSpec,
        expansionMode: NotificationExpansionMode,
        launchIntent: PendingIntent?,
        toggleExpansionIntent: PendingIntent?,
        toggleWeightModeIntent: PendingIntent?
    ): Notification {
        val trackerIconRes = statusTrackerIconRes(spec.momentumBand)
        val trackerEmoji = spec.trackerEmoji.ifBlank {
            PortfolioLiveNotificationDesign.resolveTrackerEmoji(spec.percentChange)
        }
        val chipText = "$trackerEmoji ${spec.shortCriticalText}".trim()
        val chipColor = PortfolioLiveNotificationDesign.resolveColor(spec.percentChange)
        val now = System.currentTimeMillis()

        val (titleText, bodyText, toggleLabel) = when (expansionMode) {
            NotificationExpansionMode.COLLAPSED -> Triple(
                spec.collapsedTitle,
                spec.collapsedSubtitle,
                "Expanded View"
            )
            NotificationExpansionMode.EXPANDED -> Triple(
                spec.expandedTitle,
                spec.expandedSubtitle,
                "Collapsed View"
            )
        }

        val trackerIcon = PortfolioTrackerIconFactory.createTrackerIcon(trackerEmoji, chipColor)
        val segments = PortfolioLiveNotificationDesign.buildSegments(spec.progress, chipColor)
        val samsungSegments = segments.map { seg ->
            Bundle().apply {
                putFloat("android.ongoingActivityNoti.progressSegments.segmentStart", seg.startRatio)
                putInt("android.ongoingActivityNoti.progressSegments.segmentColor", seg.color)
            }
        }.toTypedArray()

        // Pure native NotificationCompat builder - Zero RemoteViews!
        val builder = NotificationCompat.Builder(context, CHANNEL_ID).apply {
            setSmallIcon(trackerIconRes)
            setContentTitle(titleText)
            setContentText(bodyText)
            setSubText(spec.subText)
            setWhen(now)
            setShowWhen(true)
            setProgress(spec.maxProgress, spec.progress, false)
            setColor(chipColor)
            setOngoing(true)
            setLocalOnly(true)
            setOnlyAlertOnce(true)
            setPriority(NotificationCompat.PRIORITY_HIGH)
            setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            setCategory(NotificationCompat.CATEGORY_PROGRESS)
            if (launchIntent != null) setContentIntent(launchIntent)
            if (toggleExpansionIntent != null) {
                addAction(
                    NotificationCompat.Action.Builder(
                        trackerIconRes,
                        toggleLabel,
                        toggleExpansionIntent
                    ).build()
                )
            }
            if (toggleWeightModeIntent != null) {
                addAction(
                    NotificationCompat.Action.Builder(
                        trackerIconRes,
                        "Toggle Norm",
                        toggleWeightModeIntent
                    ).build()
                )
            }
        }

        val chipExtras = Bundle().apply {
            putCharSequence("android.shortCriticalText", chipText)
            putBoolean("android.requestPromotedOngoing", true)
            putString("android.ongoingActivityNoti.chipExpandedText", chipText)
            putString("android.ongoingActivityNoti.chipText", chipText)
            putString("android.ongoingActivityPrimaryInfo", chipText)
            putString("android.ongoingActivityNoti.primaryInfo", chipText)
            putString("android.ongoingActivityNoti.nowbarPrimaryInfo", chipText)
            putBoolean("android.ongoingActivityNoti.show", true)
            putInt("android.ongoingActivityNoti.style", 1)
            putInt("android.ongoingActivityNoti.chipColor", chipColor)
            putInt("android.ongoingActivityNoti.primaryColor", chipColor)
            putInt("android.ongoingActivityCardIconBg", chipColor)
            putInt("android.ongoingActivityNoti.progress", spec.progress)
            putInt("android.ongoingActivityNoti.progressMax", spec.maxProgress)
            putInt("android.ongoingActivityNoti.progressSegments.progressColor", chipColor)
            putInt("android.ongoingActivityNoti.progressColor", chipColor)
            putParcelableArray("android.ongoingActivityNoti.progressSegments", samsungSegments)
            if (trackerIcon != null) {
                putParcelable("android.ongoingActivityNoti.progressSegments.icon", trackerIcon)
                putParcelable("android.ongoingActivityNoti.secondaryInfoIcon", trackerIcon)
            }
            putBoolean("android.ongoingActivityNoti.progressIndeterminate", false)
            putInt("android.progress", spec.progress)
            putInt("android.progressMax", spec.maxProgress)
            putBoolean("android.progressIndeterminate", false)
        }
        builder.addExtras(chipExtras)

        return runCatching { builder.build() }.getOrNull() ?: Notification().apply { this.extras = chipExtras }
    }

    private fun ensureChannelCreated() {
        val nm = notificationManager ?: return
        runCatching {
            nm.deleteNotificationChannel(LEGACY_CHANNEL_V2)
            nm.deleteNotificationChannel(LEGACY_CHANNEL_V3)
            nm.deleteNotificationChannel(LEGACY_CHANNEL_V4)
            nm.deleteNotificationChannel(LEGACY_CHANNEL_V5)
        }
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Live 50%-centered daily portfolio fluctuation bar on Android 16+"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }
}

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
import android.provider.Settings
import android.widget.RemoteViews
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
import com.marketwear.shared.ui.PortfolioLiveUpdateFormatter
import com.marketwear.shared.ui.PortfolioLiveUpdateSpec
import com.marketwear.shared.ui.PortfolioMomentumBand
import com.marketwear.shared.ui.PortfolioWeightMode

/**
 * Renders Android 16 (API 36+) Progress-Centric Notifications ("Live Updates") showing intraday
 * portfolio fluctuations around a 50% morning baseline (100.00):
 * - Status Bar Mini Chip: directional up/down arrow small icon (`setSmallIcon`) + `setShortCriticalText`
 * - [NotificationExpansionMode.COLLAPSED] View: compact 1-line title + 1-line subtitle + 50%-centered `ProgressStyle` bar
 * - [NotificationExpansionMode.EXPANDED] View: full title + detailed subtitle + 50%-centered `ProgressStyle` bar + quick actions
 */
class PortfolioLiveNotificationManager(private val context: Context) {

    private val notificationManager: NotificationManager =
        context.getSystemService(NotificationManager::class.java)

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
        fun statusArrowIconRes(band: PortfolioMomentumBand): Int = when (band) {
            PortfolioMomentumBand.FLAT -> R.drawable.ic_stat_arrow_flat
            PortfolioMomentumBand.MILD_GAIN,
            PortfolioMomentumBand.MODERATE_GAIN,
            PortfolioMomentumBand.STRONG_GAIN -> R.drawable.ic_stat_arrow_up
            PortfolioMomentumBand.MILD_LOSS,
            PortfolioMomentumBand.MODERATE_LOSS,
            PortfolioMomentumBand.STRONG_LOSS -> R.drawable.ic_stat_arrow_down
        }

        @DrawableRes
        fun trackerIconRes(band: PortfolioMomentumBand): Int = when (band) {
            PortfolioMomentumBand.FLAT -> R.drawable.ic_tracker_flat
            PortfolioMomentumBand.MILD_GAIN,
            PortfolioMomentumBand.MODERATE_GAIN,
            PortfolioMomentumBand.STRONG_GAIN -> R.drawable.ic_tracker_up
            PortfolioMomentumBand.MILD_LOSS,
            PortfolioMomentumBand.MODERATE_LOSS,
            PortfolioMomentumBand.STRONG_LOSS -> R.drawable.ic_tracker_down
        }

        fun resolveHighContrastChipColor(spec: PortfolioLiveUpdateSpec): Int = when (spec.momentumBand) {
            PortfolioMomentumBand.FLAT -> Color.parseColor("#E2E8F0") // Crisp Light Silver
            PortfolioMomentumBand.MILD_GAIN,
            PortfolioMomentumBand.MODERATE_GAIN,
            PortfolioMomentumBand.STRONG_GAIN -> Color.parseColor("#34D399") // Light, luminous Mint/Emerald (high contrast outline)
            PortfolioMomentumBand.MILD_LOSS,
            PortfolioMomentumBand.MODERATE_LOSS,
            PortfolioMomentumBand.STRONG_LOSS -> Color.parseColor("#FF6B6B") // Light, luminous Coral Red (high contrast outline)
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
            notificationManager.canPostPromotedNotifications()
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

        // Start or update the ForegroundService so Android 14/15/16 and Samsung One UI 8
        // mark this notification with FLAG_FOREGROUND_SERVICE (isForegroundService=true),
        // making it non-dismissible and eligible for PromotedOngoing / NowBar status bar chip.
        runCatching {
            PortfolioLiveForegroundService.startOrUpdate(context, notification)
        }.onFailure {
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    fun dismiss() {
        runCatching { PortfolioLiveForegroundService.stop(context) }
        notificationManager.cancel(NOTIFICATION_ID)
    }

    @SuppressLint("NewApi")
    private fun buildAndroid16ProgressNotification(
        spec: PortfolioLiveUpdateSpec,
        expansionMode: NotificationExpansionMode,
        launchIntent: PendingIntent,
        toggleExpansionIntent: PendingIntent,
        toggleWeightModeIntent: PendingIntent
    ): Notification {
        val arrowIconRes = statusArrowIconRes(spec.momentumBand)
        val trackerRes = trackerIconRes(spec.momentumBand)
        val chipText = spec.shortCriticalText.take(7)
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

        val chipColor = resolveHighContrastChipColor(spec)
        val isGain = spec.progress >= 500
        val badgeBackgroundRes = if (isGain) R.drawable.bg_badge_gain else R.drawable.bg_badge_loss
        val badgeTextColor = chipColor
        val badgeText = if (spec.shortCriticalText.startsWith("+") || spec.shortCriticalText.startsWith("-")) {
            "↗ ${spec.shortCriticalText}"
        } else {
            spec.shortCriticalText
        }

        val compactGaugeBitmap = PortfolioLiveGaugeRenderer.renderGaugeBitmap(spec, width = 640, isCompact = true)
        val fullGaugeBitmap = PortfolioLiveGaugeRenderer.renderGaugeBitmap(spec, width = 640, isCompact = false)

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_portfolio_live_collapsed).apply {
            setTextViewText(R.id.notif_score_title, spec.collapsedTitle)
            setTextViewText(R.id.notif_badge_percent, badgeText)
            setTextColor(R.id.notif_badge_percent, badgeTextColor)
            setInt(R.id.notif_badge_percent, "setBackgroundResource", badgeBackgroundRes)
            setImageViewBitmap(R.id.notif_progress_gauge, compactGaugeBitmap)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.notification_portfolio_live_expanded).apply {
            setTextViewText(R.id.notif_score_title, spec.expandedTitle)
            setTextViewText(R.id.notif_badge_percent, badgeText)
            setTextColor(R.id.notif_badge_percent, badgeTextColor)
            setInt(R.id.notif_badge_percent, "setBackgroundResource", badgeBackgroundRes)
            setImageViewBitmap(R.id.notif_progress_gauge, fullGaugeBitmap)
            setTextViewText(R.id.notif_subtitle_text, spec.expandedSubtitle)
            setTextViewText(R.id.notif_meta_subtext, spec.subText)
            setOnClickPendingIntent(R.id.notif_action_toggle, toggleWeightModeIntent)
        }

        val primaryViews = if (expansionMode == NotificationExpansionMode.EXPANDED) expandedViews else collapsedViews

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(arrowIconRes)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setSubText(spec.subText)
            .setShortCriticalText(chipText)
            .setWhen(now)
            .setShowWhen(true)
            .setProgress(spec.maxProgress, spec.progress, false)
            .setColor(chipColor)
            .setOngoing(true)
            .setLocalOnly(true)
            .setOnlyAlertOnce(true)
            .setRequestPromotedOngoing(true)
            .setPriority(Notification.PRIORITY_HIGH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setContentIntent(launchIntent)
            .setCustomContentView(primaryViews)
            .setCustomBigContentView(expandedViews)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, arrowIconRes),
                    toggleLabel,
                    toggleExpansionIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, arrowIconRes),
                    "Toggle Norm",
                    toggleWeightModeIntent
                ).build()
            )

        val chipExtras = android.os.Bundle().apply {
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
            putBoolean("android.ongoingActivityNoti.progressIndeterminate", false)
            putInt("android.progress", spec.progress)
            putInt("android.progressMax", spec.maxProgress)
            putBoolean("android.progressIndeterminate", false)
            putParcelable("android.ongoingActivityNoti.expandedRemoteView", expandedViews)
            putParcelable("android.ongoingActivityNoti.nowbarExpandRemoteView", expandedViews)
        }
        builder.addExtras(chipExtras)

        return builder.build()
    }

    private fun buildLegacyProgressNotification(
        spec: PortfolioLiveUpdateSpec,
        expansionMode: NotificationExpansionMode,
        launchIntent: PendingIntent,
        toggleExpansionIntent: PendingIntent,
        toggleWeightModeIntent: PendingIntent
    ): Notification {
        val arrowIconRes = statusArrowIconRes(spec.momentumBand)
        val chipText = spec.shortCriticalText.take(7)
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

        val chipColor = resolveHighContrastChipColor(spec)
        val isGain = spec.progress >= 500
        val badgeBackgroundRes = if (isGain) R.drawable.bg_badge_gain else R.drawable.bg_badge_loss
        val badgeTextColor = chipColor
        val badgeText = if (spec.shortCriticalText.startsWith("+") || spec.shortCriticalText.startsWith("-")) {
            "↗ ${spec.shortCriticalText}"
        } else {
            spec.shortCriticalText
        }

        val compactGaugeBitmap = PortfolioLiveGaugeRenderer.renderGaugeBitmap(spec, width = 640, isCompact = true)
        val fullGaugeBitmap = PortfolioLiveGaugeRenderer.renderGaugeBitmap(spec, width = 640, isCompact = false)

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_portfolio_live_collapsed).apply {
            setTextViewText(R.id.notif_score_title, spec.collapsedTitle)
            setTextViewText(R.id.notif_badge_percent, badgeText)
            setTextColor(R.id.notif_badge_percent, badgeTextColor)
            setInt(R.id.notif_badge_percent, "setBackgroundResource", badgeBackgroundRes)
            setImageViewBitmap(R.id.notif_progress_gauge, compactGaugeBitmap)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.notification_portfolio_live_expanded).apply {
            setTextViewText(R.id.notif_score_title, spec.expandedTitle)
            setTextViewText(R.id.notif_badge_percent, badgeText)
            setTextColor(R.id.notif_badge_percent, badgeTextColor)
            setInt(R.id.notif_badge_percent, "setBackgroundResource", badgeBackgroundRes)
            setImageViewBitmap(R.id.notif_progress_gauge, fullGaugeBitmap)
            setTextViewText(R.id.notif_subtitle_text, spec.expandedSubtitle)
            setTextViewText(R.id.notif_meta_subtext, spec.subText)
            setOnClickPendingIntent(R.id.notif_action_toggle, toggleWeightModeIntent)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(arrowIconRes)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setSubText(spec.subText)
            .setWhen(now)
            .setShowWhen(true)
            .setProgress(spec.maxProgress, spec.progress, false)
            .setColor(chipColor)
            .setOngoing(true)
            .setLocalOnly(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(launchIntent)
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .addAction(
                NotificationCompat.Action.Builder(
                    arrowIconRes,
                    toggleLabel,
                    toggleExpansionIntent
                ).build()
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    arrowIconRes,
                    "Toggle Norm",
                    toggleWeightModeIntent
                ).build()
            )

        val chipExtras = android.os.Bundle().apply {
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
            putBoolean("android.ongoingActivityNoti.progressIndeterminate", false)
            putInt("android.progress", spec.progress)
            putInt("android.progressMax", spec.maxProgress)
            putBoolean("android.progressIndeterminate", false)
            putParcelable("android.ongoingActivityNoti.expandedRemoteView", expandedViews)
            putParcelable("android.ongoingActivityNoti.nowbarExpandRemoteView", expandedViews)
        }
        builder.addExtras(chipExtras)

        return builder.build()
    }

    private fun ensureChannelCreated() {
        runCatching {
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_V2)
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_V3)
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_V4)
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_V5)
        }
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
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
        notificationManager.createNotificationChannel(channel)
    }
}

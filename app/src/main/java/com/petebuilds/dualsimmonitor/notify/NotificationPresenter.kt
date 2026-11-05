package com.petebuilds.dualsimmonitor.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.petebuilds.dualsimmonitor.R
import com.petebuilds.dualsimmonitor.model.CarrierKind
import com.petebuilds.dualsimmonitor.model.DataSimState
import com.petebuilds.dualsimmonitor.model.Describe
import com.petebuilds.dualsimmonitor.model.Indicator
import com.petebuilds.dualsimmonitor.ui.MainActivity

object NotificationPresenter {
    const val CHANNEL_ID = "data_sim"
    const val NOTIFICATION_ID = 1

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "Active data SIM", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shows which SIM is carrying mobile data. Silent; no sound or vibration."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    /**
     * Blue for Google Fi, green for AT&T, neutral grey otherwise. Android draws the status-bar icon
     * itself as a single-colour silhouette no matter what, so colour shows up in the shade instead:
     * setColorized (allowed for foreground-service notifications) fills the whole notification.
     */
    fun accentColor(state: DataSimState): Int = when ((state.indicator as? Indicator.Sim)?.kind) {
        CarrierKind.GOOGLE_FI -> 0xFF1A62D6.toInt()
        CarrierKind.ATT -> 0xFF1B7F3B.toInt()
        else -> 0xFF5F6368.toInt()
    }

    fun build(context: Context, state: DataSimState): Notification {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val simSettings = PendingIntent.getActivity(
            context, 1, Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val publicVersion = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(IconFactory.forIndicator(context, state.indicator))
            .setContentTitle("Data SIM monitor")
            .build()

        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(IconFactory.forIndicator(context, state.indicator))
            .setContentTitle(Describe.title(state))
            .setContentText(Describe.internetLine(state))
            .setStyle(Notification.BigTextStyle().bigText(Describe.expanded(state)))
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Mobile network settings", simSettings).build())
            .setColor(accentColor(state))
            .setColorized(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setCategory(Notification.CATEGORY_STATUS)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}

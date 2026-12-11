package com.arn.scrobble.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import androidx.work.ForegroundInfo
import com.arn.scrobble.R
import com.arn.scrobble.api.lastfm.LastfmPeriod
import com.arn.scrobble.charts.TimePeriod
import com.arn.scrobble.main.MainActivity
import com.arn.scrobble.navigation.DeepLinkUtils
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.updates.UpdateAction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.getString
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.charts
import pano_scrobbler.composeapp.generated.resources.update_available

actual object PanoNotifications {
    private val context
        get() = AndroidStuff.applicationContext
    private val notificationManager by lazy {
        AndroidStuff.applicationContext.getSystemService(NotificationManager::class.java)!!
    }
    private val notiColor by lazy { context.getColor(R.color.pinkNoti) }
    private var channelsCreated = false

    private const val NOTI_ID = 1

    actual val forcePersistentNoti by lazy {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                Build.MANUFACTURER.lowercase() in arrayOf(
            Stuff.MANUFACTURER_HUAWEI,
            Stuff.MANUFACTURER_HONOR,
            Stuff.MANUFACTURER_XIAOMI,
            Stuff.MANUFACTURER_SAMSUNG,
            Stuff.MANUFACTURER_MOTOROLA,
            Stuff.MANUFACTURER_OPPO,
            Stuff.MANUFACTURER_ONEPLUS,
            Stuff.MANUFACTURER_REALME,
            Stuff.MANUFACTURER_TRANSSION,
            Stuff.MANUFACTURER_INFINIX,
        )
                || PlatformStuff.isTv
    }

    private fun buildNotificationAction(
        icon: Int,
        emoji: String,
        text: String,
        pIntent: PendingIntent,
    ): Notification.Action {
        val icon = Icon.createWithResource(context, icon)
        return Notification.Action.Builder(icon, text, pIntent).build()
    }

    private fun Notification.Builder.setChannelIdCompat(channelId: String): Notification.Builder {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!channelsCreated) {
                createChannels()
            }

            setChannelId(channelId)
        }
        return this
    }

    private fun Notification.Builder.setTimeoutAfterCompat(ms: Long): Notification.Builder {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setTimeoutAfter(ms)
        }
        return this
    }

    actual suspend fun notifyDigest(lastfmPeriod: LastfmPeriod, title: String, text: String) {
        if (text.isEmpty()) {
            return
        }

        val channelId = if (lastfmPeriod == LastfmPeriod.WEEK)
            Stuff.CHANNEL_NOTI_DIGEST_WEEKLY
        else
            Stuff.CHANNEL_NOTI_DIGEST_MONTHLY

        val user =
            PlatformStuff.mainPrefs.data.map { it.currentAccount?.user }.first() ?: return
        val chartsDeepLinkUri =
            DeepLinkUtils.createMainActivityDeepLinkUri(PanoRoute.SelfHomePager(lastfmPeriod.name))
        val chartsPi =
            PendingIntent.getActivity(
                context,
                chartsDeepLinkUri.hashCode(),
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                    action = Intent.ACTION_VIEW
                    data = chartsDeepLinkUri
                },
                AndroidStuff.updateCurrentOrImmutable
            )!!

        val nb = Notification.Builder(context)
            .setChannelIdCompat(channelId)
            .setGroup(Stuff.GROUP_NOTI_DIGESTS)
            .setColor(notiColor)
            .setSmallIcon(R.drawable.vd_charts)
            .setPriority(Notification.PRIORITY_DEFAULT)
            .setContentTitle(title)
            .setContentIntent(chartsPi)
            .addAction(
                buildNotificationAction(
                    R.drawable.vd_charts,
                    "📊",
                    getString(Res.string.charts),
                    chartsPi
                )
            )
            .setContentText(text)
            .setShowWhen(true)
            .setStyle(
                Notification.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(text)
            )

        notificationManager.notify(lastfmPeriod.toString(), NOTI_ID, nb.build())
    }

    actual suspend fun notifyUpdater(updateAction: UpdateAction) {
        if (VariantStuff.githubApiUrl == null) return

        // create channel if not exists
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    Stuff.CHANNEL_NOTI_UPDATER,
                    getString(Res.string.update_available, ""),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }

        if (!isNotiChannelEnabled(Stuff.CHANNEL_NOTI_UPDATER))
            return

        val contentIntent = Intent(Intent.ACTION_VIEW).apply {
            data = updateAction.urlOrFilePath.toUri()
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val contentPi = PendingIntent.getActivity(
            context, 32, contentIntent,
            AndroidStuff.updateCurrentOrImmutable
        )

        val nb = Notification.Builder(context)
            .setChannelIdCompat(Stuff.CHANNEL_NOTI_UPDATER)
            .setGroup(Stuff.GROUP_NOTI_UPDATER)
            .setShowWhen(false)
            .setColor(notiColor)
            .setSmallIcon(R.drawable.vd_noti)
            .setContentTitle(getString(Res.string.update_available, updateAction.version))
            .setPriority(Notification.PRIORITY_LOW)
            .setContentIntent(contentPi)
            .setAutoCancel(true)

        notificationManager.notify(Stuff.CHANNEL_NOTI_UPDATER, NOTI_ID, nb.build())
    }


    actual fun isNotiChannelEnabled(channelId: String): Boolean {
        return when {
            PlatformStuff.isTv -> false

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                notificationManager.areNotificationsEnabled() &&
                        notificationManager.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE
            }

            else -> true
        }
    }

    fun createForegroundInfo(title: String): ForegroundInfo {
        val intent = Intent(context, MainActivity::class.java)
        val launchIntent = PendingIntent.getActivity(
            context, 8, intent,
            AndroidStuff.updateCurrentOrImmutable
        )
        val notification = Notification.Builder(context)
            .setChannelIdCompat(Stuff.CHANNEL_NOTI_FGS)
            .setGroup(Stuff.GROUP_NOTI_SCROBBLES)
            .setShowWhen(false)
            .setColor(notiColor)
            .setSmallIcon(R.drawable.vd_noti_persistent)
            .setPriority(Notification.PRIORITY_MIN)
            .setContentIntent(launchIntent)
            .setContentTitle(title)
            .build()

        return ForegroundInfo(
            title.hashCode(),
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else
                0
        )
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun createChannels() {
        channelsCreated = true

        // Create channel groups first
        val groups = mutableListOf<NotificationChannelGroup>()

        groups += NotificationChannelGroup(
            Stuff.GROUP_NOTI_SCROBBLES,
            context.getString(R.string.scrobbles)
        )
        groups += NotificationChannelGroup(
            Stuff.GROUP_NOTI_DIGESTS,
            context.getString(
                R.string.s_top_scrobbles,
                context.getString(R.string.weekly) + " / " +
                        context.getString(R.string.monthly)
            )
        )

        notificationManager.createNotificationChannelGroups(groups)

        // Now create channels
        val channels = mutableListOf<NotificationChannel>()

        channels += NotificationChannel(
            Stuff.CHANNEL_NOTI_SCROBBLING,
            context.getString(R.string.scrobbles),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = Stuff.GROUP_NOTI_SCROBBLES
        }
//        channels += NotificationChannel(
//            Stuff.CHANNEL_NOTI_SCR_ERR,
//            context.getString(R.string.channel_err),
//            NotificationManager.IMPORTANCE_MIN
//        ).apply {
//            group = Stuff.GROUP_NOTI_SCROBBLES
//        }
        channels += NotificationChannel(
            Stuff.CHANNEL_NOTI_NEW_APP,
            context.getString(
                R.string.new_player,
                context.getString(R.string.new_app)
            ),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = Stuff.GROUP_NOTI_SCROBBLES
        }
        channels += NotificationChannel(
            Stuff.CHANNEL_NOTI_FGS,
            context.getString(R.string.show_persistent_noti),
            // foreground service noti cannot be IMPORTANCE_MIN
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = Stuff.GROUP_NOTI_SCROBBLES
        }
        channels += NotificationChannel(
            Stuff.CHANNEL_NOTI_DIGEST_WEEKLY,
            context.getString(
                R.string.s_top_scrobbles,
                context.getString(R.string.weekly)
            ),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = Stuff.GROUP_NOTI_DIGESTS
        }
        channels += NotificationChannel(
            Stuff.CHANNEL_NOTI_DIGEST_MONTHLY,
            context.getString(
                R.string.s_top_scrobbles,
                context.getString(R.string.monthly)
            ),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = Stuff.GROUP_NOTI_DIGESTS
        }
        notificationManager.deleteNotificationChannel("noti_persistent")
        notificationManager.deleteNotificationChannel("noti_pending_scrobbles")
        notificationManager.deleteNotificationChannel("noti_scrobble_errors")
        notificationManager.deleteNotificationChannelGroup("group_fg_service")
        notificationManager.createNotificationChannels(channels)
    }
}
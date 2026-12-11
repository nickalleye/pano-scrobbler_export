package com.arn.scrobble.utils

import com.arn.scrobble.api.lastfm.LastfmPeriod
import com.arn.scrobble.updates.UpdateAction

expect object PanoNotifications {
    val forcePersistentNoti: Boolean
    suspend fun notifyDigest(lastfmPeriod: LastfmPeriod, title: String, text: String)

    suspend fun notifyUpdater(updateAction: UpdateAction)

    fun isNotiChannelEnabled(channelId: String): Boolean

}
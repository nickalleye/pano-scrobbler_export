package com.arn.scrobble.utils

import co.touchlab.kermit.Logger
import com.arn.scrobble.PanoNativeComponents
import com.arn.scrobble.api.lastfm.LastfmPeriod
import com.arn.scrobble.updates.UpdateAction
import org.jetbrains.compose.resources.getString
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.update_downloaded

actual object PanoNotifications {
    actual val forcePersistentNoti = false

    actual suspend fun notifyDigest(lastfmPeriod: LastfmPeriod, title: String, text: String) {
        if (text.isEmpty()) {
            return
        }
        PanoNativeComponents.notify(
            title,
            text
        )

        Logger.i { "notifyDigest: $lastfmPeriod, $text" }
    }

    actual suspend fun notifyUpdater(
        updateAction: UpdateAction
    ) {
        PanoNativeComponents.notify(
            getString(Res.string.update_downloaded),
            updateAction.version
        )
    }

    actual fun isNotiChannelEnabled(channelId: String): Boolean {
        // todo implement
        return false
    }
}
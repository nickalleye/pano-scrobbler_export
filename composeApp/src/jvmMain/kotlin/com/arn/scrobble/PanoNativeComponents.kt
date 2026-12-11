package com.arn.scrobble

import androidx.annotation.Keep
import co.touchlab.kermit.Logger
import com.arn.scrobble.utils.DesktopStuff
import com.arn.scrobble.utils.PanoTrayUtils
import com.arn.scrobble.utils.Stuff
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.system.exitProcess

@Keep
object PanoNativeComponents {
    val onFilePickedFlow = MutableSharedFlow<Pair<Int, String>>(extraBufferCapacity = 1)
    val onDarkModeChangeFlow = MutableStateFlow<Boolean?>(null)
    private var isEventLoopRunning = false

    @Suppress("UnsafeDynamicallyLoadedCode")
    fun load() {
        System.load(DesktopStuff.getLibraryPath("pano_native_components"))
    }

    fun init() {
        startEventLoopInThread()
    }

    fun startEventLoopInThread() {
        Thread {
            isEventLoopRunning = true
            startEventLoop()
            isEventLoopRunning = false
        }.apply {
            name = "MainEventLoopThread"
        }
            .start()
    }


    // jni callbacks


    @JvmStatic
    fun onActiveSessionsChanged(uniqueAppIds: Array<String>, appNames: Array<String>) {
    }

    @JvmStatic
    fun onMetadataChanged(
        uniqueAppId: String,
        title: String,
        artist: String,
        album: String,
        albumArtist: String,
        trackNumber: Int,
        duration: Long,
        userRating: Float,
        artUrl: String,
        trackUrl: String,
    ) {
    }

    @JvmStatic
    fun onPlaybackStateChanged(
        uniqueAppId: String,
        state: String,
        position: Long,
        canSkip: Boolean,
        canChangeChannel: Boolean,
    ) {
    }

    @JvmStatic
    fun onTrayMenuItemClicked(id: String) {
        PanoTrayUtils.onTrayMenuItemClickedFn(id)
    }

    @JvmStatic
    fun onReceiveIpcCommand(command: String, arg: String) {
        if (command == "focus-existing") {
            PanoTrayUtils.onTrayMenuItemClickedFn(PanoTrayUtils.ItemId.Open.name)
        } else if (command == "quit") {
            exitProcess(0)
        } else {
            Logger.w("Unsupported command '$command'")
        }
    }

    @JvmStatic
    fun onFilePicked(requestId: Int, uri: String) {
        onFilePickedFlow.tryEmit(requestId to uri)
    }

    @JvmStatic
    fun onDarkModeChange(isDarkMode: Boolean) {
        onDarkModeChangeFlow.value = isDarkMode
    }

    @JvmStatic
    fun isAppIdAllowed(appId: String): Boolean {
        return false
    }

    // external

    @JvmStatic
    external fun setLogFilePath(path: String)

    @JvmStatic
    external fun stopEventLoop()

    @JvmStatic
    external fun refreshSessions()

    @JvmStatic
    private external fun startEventLoop()

    @JvmStatic
    external fun skip(appId: String)

    @JvmStatic
    external fun mute(appId: String)

    @JvmStatic
    external fun unmute(appId: String)

    @JvmStatic
    external fun notify(title: String, body: String)

    @JvmStatic
    external fun setTray(
        iconsDir: String,
        iconName: String,
        tooltip: String,
        menuItemIds: Array<String>,
        menuItemTexts: Array<String>
    )

    @JvmStatic
    external fun getMachineId(): String

    @JvmStatic
    external fun setEnvironmentVariable(key: String, value: String)

    @JvmStatic
    external fun applyWindowEffects(handle: Long, isDark: Boolean, isBlur: Boolean)

    @JvmStatic
    external fun sendIpcCommand(command: String, arg: String): Boolean

    @JvmStatic
    external fun isFileLockedWindows(path: String): Boolean

    @JvmStatic
    external fun attachParentConsoleWindows(): Boolean

    @JvmStatic
    external fun fileChooser(
        requestId: Int,
        save: Boolean,
        title: String,
        fileName: String,
        extensions: Array<String>
    )

    @JvmStatic
    external fun openUrlLinux(url: String)

    @JvmStatic
    external fun autoStartLinux(add: Boolean)

    @JvmStatic
    external fun updateDiscordActivity(
        clientId: String,
        name: String,
        state: String,
        details: String,
        largeText: String,
        startTime: Long,
        endTime: Long,
        artUrl: String,
        detailsUrl: String,
        isPlaying: Boolean,
        statusLine: Int,
        buttonText: String,
        buttonUrl: String,
    ): Boolean

    @JvmStatic
    external fun clearDiscordActivity(shutdown: Boolean): Boolean
}
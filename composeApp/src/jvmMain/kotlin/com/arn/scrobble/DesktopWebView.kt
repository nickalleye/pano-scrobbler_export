package com.arn.scrobble

import com.arn.scrobble.utils.DesktopStuff
import kotlinx.coroutines.flow.MutableSharedFlow

object DesktopWebView {

    var inited = false
        private set
    private var thread: Thread? = null
    private var callbackUrlAndCookies: MutableSharedFlow<String>? = null

    init {
        Runtime.getRuntime().addShutdownHook(Thread {
            if (inited)
                quit()

            // quit() is actually async on the native side. It returns immediately.
            thread?.takeIf { it.isAlive }
                ?.join()
        })
    }

    @Suppress("UnsafeDynamicallyLoadedCode")
    fun load() {
        System.load(DesktopStuff.getLibraryPath("native_webview"))
    }

    fun init() {
        if (inited) return
        inited = true
        // Start the event loop in a separate thread
        thread = Thread {
            startEventLoop()
            inited = false
        }.apply {
            name = "WebviewEventLoopThread"
            start()
        }
    }

    fun setCallbackFlow(flow: MutableSharedFlow<String>) {
        callbackUrlAndCookies = flow
    }

    fun closeP() {
        callbackUrlAndCookies = null
        close()
    }

    // jni callbacks

    @JvmStatic
    fun onCallback(url: String, cookies: Array<String>) {
        callbackUrlAndCookies?.tryEmit(url)
    }

    @JvmStatic
    private external fun startEventLoop()

    @JvmStatic
    external fun launchWebView(
        url: String,
        callbackPrefix: String,
        cookiesUrl: String,
        dataDir: String,
        proxyType: Int,
        proxyHost: String,
        proxyPort: Int,
    )

    @JvmStatic
    private external fun close()

    @JvmStatic
    private external fun quit()
}
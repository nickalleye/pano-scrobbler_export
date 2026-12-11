package com.arn.scrobble.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arn.scrobble.api.UserAccountTemp
import com.arn.scrobble.api.lastfm.LastFm
import com.arn.scrobble.pref.MainPrefs
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.redactedMessage
import io.ktor.http.Url
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch


class WebViewVM(
    private val userAccountTemp: UserAccountTemp?,
) : ViewModel() {
    val loginState = MutableStateFlow<WebViewLoginState>(WebViewLoginState.None)
    val callbackUrlAndCookies =
        MutableSharedFlow<String>(extraBufferCapacity = 1)

    private var tunnel: Socks5ProxyTunnel? = null
    val tunnelPort: Int?
        get() = tunnel?.localPort

    init {
        platformInit()

        if (userAccountTemp != null) {
            viewModelScope.launch {
                callbackUrlAndCookies.collect { urlString ->
                    val url = Url(urlString)
                    val path = url.segments.lastOrNull() ?: return@collect
                    if (url.protocol.name != Stuff.DEEPLINK_SCHEME) return@collect

                    when (path) {
                        "lastfm" -> {
                            val token = url.parameters["token"] ?: return@collect
                            launch {
                                LastFm.authAndGetSession(
                                    userAccountTemp.copy(authKey = token),
                                ).let {
                                    loginFinished(it)
                                }
                            }
                        }

                        else -> return@collect
                    }
                    platformClear()
                    loginState.value = WebViewLoginState.Processing
                }
            }
        }
    }

    private fun loginFinished(result: Result<*>) {
        loginState.value =
            if (result.isSuccess)
                WebViewLoginState.Success
            else
                WebViewLoginState.Failed(
                    result.exceptionOrNull()?.redactedMessage ?: "Unknown error"
                )
    }

    fun webViewHelp() {
        loginState.value = WebViewLoginState.Unavailable
    }

    fun startProxyRelay(
        upstreamProxy: MainPrefs.ProxyPrefs,
    ): Int {
        tunnel?.close()

        // Need the local tunnel to strip auth
        val t = Socks5ProxyTunnel(
            upstreamHost = upstreamProxy.host,
            upstreamPort = upstreamProxy.port,
            username = upstreamProxy.user,
            password = upstreamProxy.pass,
            scope = viewModelScope,
        )
        val localPort = t.start()
        tunnel = t

        return localPort
    }

    override fun onCleared() {
        tunnel?.close()
        tunnel = null

        // clear cookies
        platformClear()
    }
}

expect fun WebViewVM.platformInit()

expect fun WebViewVM.platformClear()
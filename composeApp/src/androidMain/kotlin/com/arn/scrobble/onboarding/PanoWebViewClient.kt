package com.arn.scrobble.onboarding

import android.webkit.HttpAuthHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.arn.scrobble.api.Requesters
import com.arn.scrobble.pref.MainPrefs
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import io.ktor.http.Url
import kotlinx.coroutines.flow.MutableSharedFlow

class PanoWebViewClient(
    private val disableNavigation: Boolean,
) : WebViewClient() {
    private var firstLoadFinished = false
    lateinit var callbackUrlAndCookies: MutableSharedFlow<String>

    override fun shouldOverrideUrlLoading(
        webView: WebView,
        request: WebResourceRequest
    ): Boolean {
        val url = if (request.isForMainFrame)
            request.url?.toString()
        else
            null
        url ?: return false

        if (disableNavigation && firstLoadFinished ||
            Stuff.disallowedWebviewUrls.any { url.startsWith(it) }
        ) {
            PlatformStuff.openInBrowser(url)
            return true
        } else {
            val urlObj = Url(url)

            if (urlObj.protocol.name == Stuff.DEEPLINK_SCHEME && urlObj.segments.isNotEmpty()) {
                callbackUrlAndCookies.tryEmit(url)

                webView.loadUrl("about:blank")

                return true
            }
        }

        return false
    }

    override fun onReceivedError(
        webView: WebView,
        request: WebResourceRequest,
        error: WebResourceError?
    ) {
        if (request.isForMainFrame) {
            val msg = error?.description.toString()
            val htmlData =
                "<html><body><div align=\"center\">$msg</div></body></html>"
            webView.loadDataWithBaseURL("about:blank", htmlData, "text/html", "UTF-8", null)
        }

        super.onReceivedError(webView, request, error)
    }

    override fun onPageFinished(webView: WebView, url: String?) {
        firstLoadFinished = true
        super.onPageFinished(webView, url)
    }


    override fun onReceivedHttpAuthRequest(
        view: WebView?,
        handler: HttpAuthHandler?,
        host: String?,
        realm: String?
    ) {
        val proxy = Requesters.proxy.value

        if (
            handler != null &&
            proxy.type == MainPrefs.ProxyPrefs.Type.HTTP &&
            proxy.hasAuth &&
            host == proxy.host
        ) {
            handler.proceed(proxy.user, proxy.pass)
        } else {
            super.onReceivedHttpAuthRequest(view, handler, host, realm)
        }
    }
}
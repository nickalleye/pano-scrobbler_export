package com.arn.scrobble.onboarding

import com.arn.scrobble.api.AccountType
import com.arn.scrobble.api.Requesters
import com.arn.scrobble.api.UserAccountTemp
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import io.ktor.http.URLBuilder
import io.ktor.http.set

object LoginDestinations {
    fun route(accountType: AccountType): PanoRoute {
        if (accountType != AccountType.LASTFM)
            return PanoRoute.Onboarding

        val userAccountTemp = UserAccountTemp(AccountType.LASTFM, "")
        if (PlatformStuff.isTv)
            return PanoRoute.OobLastfmAuth(userAccountTemp)

        val urlBuilder = URLBuilder("https://www.last.fm/api/auth")
        urlBuilder.set {
            parameters.append("api_key", Requesters.lastfmUnauthedRequester.apiKey)
            parameters.append("cb", "${Stuff.DEEPLINK_SCHEME}://auth/lastfm")
        }

        return PanoRoute.WebView(
            url = urlBuilder.buildString(),
            userAccountTemp = userAccountTemp
        )
    }
}

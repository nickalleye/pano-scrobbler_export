package com.arn.scrobble.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arn.scrobble.api.Requesters
import com.arn.scrobble.api.UserAccountTemp
import com.arn.scrobble.api.lastfm.ApiException
import com.arn.scrobble.api.lastfm.LastFm
import com.arn.scrobble.utils.Stuff
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.UnknownHostException
import kotlin.time.Duration.Companion.seconds

class LoginViewModel : ViewModel() {
    private val _result = MutableSharedFlow<Result<Unit>>()
    val result = _result.asSharedFlow()

    private val _tokenResult = MutableStateFlow<Result<String>?>(null)
    val tokenResult = _tokenResult.asStateFlow()

    fun fetchToken(userAccountTemp: UserAccountTemp, apiKey: String, apiSecret: String) {
        if (_tokenResult.value != null) return

        viewModelScope.launch(Dispatchers.IO) {
            _tokenResult.value = Requesters.lastfmUnauthedRequester.getToken(
                userAccountTemp.apiRoot ?: Stuff.LASTFM_API_ROOT,
                apiKey,
                apiSecret,
            ).map { it.token }
        }
    }

    fun lastfmOobLogin(userAccountTemp: UserAccountTemp, token: String) {
        viewModelScope.launch {
            var timeout = System.currentTimeMillis() + 60_000L

            while (timeout > System.currentTimeMillis()) {
                val result = LastFm.authAndGetSession(userAccountTemp.copy(authKey = token))
                if (
                    result.isFailure &&
                    ((result.exceptionOrNull() as? ApiException)?.code == 14 ||
                        result.exceptionOrNull() is UnknownHostException)
                ) {
                    delay(8.seconds)
                    if (timeout <= System.currentTimeMillis())
                        _result.emit(Result.failure(IOException("Timeout waiting for authorization")))
                } else {
                    _result.emit(result.map { })
                    timeout = 0
                }
            }
        }
    }
}

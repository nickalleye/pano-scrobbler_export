package com.arn.scrobble.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arn.scrobble.api.Requesters
import com.arn.scrobble.api.UserAccountTemp
import com.arn.scrobble.ui.ErrorText
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.redactedMessage
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.retry


@Composable
fun OobLastfmLoginScreen(
    userAccountTemp: UserAccountTemp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = viewModel { LoginViewModel() },
) {
    var exception by remember { mutableStateOf<Throwable?>(null) }
    val tokenResult by viewModel.tokenResult.collectAsStateWithLifecycle(null)
    val token = remember(tokenResult) {
        tokenResult?.getOrElse {
            exception = it
            null
        }
    }
    val apiKey = Requesters.lastfmUnauthedRequester.apiKey
    val apiSecret = Requesters.lastfmUnauthedRequester.apiSecret
    val url = token?.let { "https://www.last.fm/api/auth?api_key=$apiKey&token=$it" }
    var browserOpened by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.fetchToken(
            userAccountTemp,
            apiKey,
            apiSecret
        )
    }

    LaunchedEffect(Unit) {
        viewModel.result.collect {
            exception = it.exceptionOrNull()

            if (it.isSuccess) {
                onBack()
            }
        }
    }

    LaunchedEffect(url) {
        if (!browserOpened && url != null) {
            browserOpened = true

            if (!PlatformStuff.isTv)
                PlatformStuff.openInBrowser(url)

            if (token != null) {
                viewModel.lastfmOobLogin(
                    userAccountTemp,
                    token,
                )
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
    ) {
        if (PlatformStuff.isTv && url != null) {
            QrCodeCanvas(
                url = url,
                modifier = Modifier.weight(0.8f),
            )
        }

        if (exception != null) {
            exception?.printStackTrace()
            ErrorText(exception?.redactedMessage)

            if (token != null) {
                OutlinedButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        viewModel.lastfmOobLogin(
                            userAccountTemp,
                            token,
                        )
                    }
                ) {
                    Text(
                        stringResource(Res.string.retry)
                    )
                }
            }
        } else
            CircularWavyProgressIndicator()
    }
}
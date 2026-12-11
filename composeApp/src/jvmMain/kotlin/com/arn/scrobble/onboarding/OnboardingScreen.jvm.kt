package com.arn.scrobble.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arn.scrobble.api.AccountType
import com.arn.scrobble.main.MainViewModel
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff.collectAsStateWithInitialValue
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.pref_login
import pano_scrobbler.composeapp.generated.resources.lastfm

@Composable
actual fun OnboardingScreen(
    onNavigate: (PanoRoute) -> Unit,
    onDone: () -> Unit,
    mainViewModel: MainViewModel,
    modifier: Modifier,
) {
    val isLoggedIn by PlatformStuff.mainPrefs.data.collectAsStateWithInitialValue {
        it.scrobbleAccounts.any { account -> account.type == AccountType.LASTFM }
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) onDone()
    }

    Column(modifier = modifier) {
        OnboardingTopRow(
            onNavigate = onNavigate,
            showProxySettings = true,
            modifier = Modifier
                .align(Alignment.End)
                .padding(bottom = 16.dp)
        )

        if (!isLoggedIn) {
            VerticalStepperItem(
                titleRes = Res.string.pref_login,
                description = stringResource(Res.string.lastfm),
                openAction = {},
                isDone = false,
                isExpanded = true,
                buttonsContent = {
                    ButtonStepperForLogin(
                        navigate = onNavigate,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }
    }
}

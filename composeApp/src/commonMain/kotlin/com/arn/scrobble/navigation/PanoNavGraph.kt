package com.arn.scrobble.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.entryProvider
import com.arn.scrobble.api.lastfm.LastfmPeriod
import com.arn.scrobble.billing.BillingScreen
import com.arn.scrobble.billing.BillingTroubleshootScreen
import com.arn.scrobble.charts.ChartsPagerScreen
import com.arn.scrobble.charts.RandomScreen
import com.arn.scrobble.help.HelpScreen
import com.arn.scrobble.help.PrivacyPolicyScreen
import com.arn.scrobble.info.InfoPagerScreen
import com.arn.scrobble.info.SimilarTracksScreen
import com.arn.scrobble.main.HomePagerScreen
import com.arn.scrobble.main.MainViewModel
import com.arn.scrobble.onboarding.OnboardingScreen
import com.arn.scrobble.onboarding.OobLastfmLoginScreen
import com.arn.scrobble.onboarding.WebViewScreen
import com.arn.scrobble.pref.DeleteAccountScreen
import com.arn.scrobble.pref.ExportScreen
import com.arn.scrobble.pref.ExportScrobblesScreen
import com.arn.scrobble.pref.ImportScreen
import com.arn.scrobble.pref.OssCreditsScreen
import com.arn.scrobble.pref.PrefsScreen
import com.arn.scrobble.pref.TranslatorsScreen
import com.arn.scrobble.recents.TrackHistoryScreen
import com.arn.scrobble.search.SearchScreen
import com.arn.scrobble.themes.ThemeChooserScreen
import com.arn.scrobble.ui.PanoPullToRefreshStateForTab
import com.arn.scrobble.ui.navBg
import com.arn.scrobble.ui.navColumn
import com.arn.scrobble.ui.navScrollableColumn
import com.arn.scrobble.ui.panoContentPadding
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.Stuff.collectAsStateWithInitialValue
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.delete_account
import pano_scrobbler.composeapp.generated.resources.faq
import pano_scrobbler.composeapp.generated.resources.help
import pano_scrobbler.composeapp.generated.resources.lastfm
import pano_scrobbler.composeapp.generated.resources.login_in_browser
import pano_scrobbler.composeapp.generated.resources.pref_export
import pano_scrobbler.composeapp.generated.resources.export_scrobbles
import pano_scrobbler.composeapp.generated.resources.pref_import
import pano_scrobbler.composeapp.generated.resources.pref_oss_credits
import pano_scrobbler.composeapp.generated.resources.pref_privacy_policy
import pano_scrobbler.composeapp.generated.resources.pref_themes
import pano_scrobbler.composeapp.generated.resources.pref_translate_credits
import pano_scrobbler.composeapp.generated.resources.random_text
import pano_scrobbler.composeapp.generated.resources.scan_qr
import pano_scrobbler.composeapp.generated.resources.search
import pano_scrobbler.composeapp.generated.resources.settings

object PanoNavGraph {
    fun panoNavEntryProvider(
        onSetTitle: (PanoRoute, String) -> Unit,
        getTabIdx: (PanoRoute.HasTabs, Int) -> Int,
        onSetTabIdx: (PanoRoute.HasTabs, Int) -> Unit,
        navigate: (PanoRoute) -> Unit,
        onSetOnboardingFinished: () -> Unit,
        goBack: () -> Unit,
        searchFieldState: TextFieldState,
        pullToRefreshState: () -> PullToRefreshState,
        onSetRefreshing: (PanoTab, PanoPullToRefreshStateForTab) -> Unit,
        onExpandModal: (PanoRoute.Modal.CanExpand) -> Unit,
        selectSubTabId: (Int) -> Unit,
        mainViewModel: MainViewModel,
    ) = entryProvider {

        @Composable
        fun onSetTitleString(route: PanoRoute, title: String) {
            LaunchedEffect(title) {
                onSetTitle(route, title)
            }
        }

        @Composable
        fun onSetTitleRes(route: PanoRoute, resId: StringResource) {
            onSetTitleString(route, stringResource(resId))
        }

        @Composable
        fun getTabData(route: PanoRoute.HasTabs): List<PanoTab> {
            val currentAccountType by PlatformStuff.mainPrefs.data
                .collectAsStateWithInitialValue { it.currentAccountType }

            return remember(currentAccountType) { route.getTabsList(currentAccountType) }
        }

        entry<PanoRoute.Blank> {
        }

        entry<PanoRoute.SelfHomePager> { route ->
            val currentUserSelf by PlatformStuff.mainPrefs.data
                .collectAsStateWithInitialValue { it.currentAccount?.user }

            val savedTab by PlatformStuff.mainPrefs.data.collectAsStateWithInitialValue { it.lastHomePagerTab }

            if (currentUserSelf != null) {
                HomePagerScreen(
                    user = currentUserSelf!!,
                    onSetTitle = { title -> onSetTitle(route, title) },
                    tabIdx = getTabIdx(
                        route,
                        if (route.digestTypeStr != null)
                            2 // charts tab
                        else
                            savedTab
                    ),
                    digestTimePeriod = route.digestTypeStr?.let { LastfmPeriod.valueOf(it) },
                    onSetTabIdx = { tab ->
                        onSetTabIdx(route, tab)
                    },
                    tabsList = getTabData(route),
                    onNavigate = navigate,
                    pullToRefreshState = pullToRefreshState(),
                    onSetRefreshing = onSetRefreshing,
                    mainViewModel = mainViewModel,
                    selectSubTabId = selectSubTabId,
                    modifier = Modifier.navBg()
                )
            }
        }

        entry<PanoRoute.OthersHomePager> { route ->
            HomePagerScreen(
                user = route.user,
                onSetTitle = { title -> onSetTitle(route, title) },
                tabIdx = getTabIdx(route, 0),
                digestTimePeriod = null,
                onSetTabIdx = { tab ->
                    onSetTabIdx(route, tab)
                },
                tabsList = getTabData(route),
                onNavigate = navigate,
                pullToRefreshState = pullToRefreshState(),
                onSetRefreshing = onSetRefreshing,
                mainViewModel = mainViewModel,
                selectSubTabId = selectSubTabId,
                modifier = Modifier.navBg()
            )
        }

        entry<PanoRoute.Random> { route ->

            onSetTitleRes(route, Res.string.random_text)
            RandomScreen(
                user = route.user,
                onNavigate = navigate,
                modifier = Modifier.navColumn().padding(panoContentPadding())
            )
        }

        entry<PanoRoute.OssCredits> { route ->

            onSetTitleRes(route, Res.string.pref_oss_credits)
            OssCreditsScreen(
                modifier = Modifier.navColumn()
            )
        }

        entry<PanoRoute.ThemeChooser> { route ->

            onSetTitleRes(route, Res.string.pref_themes)
            ThemeChooserScreen(
                onNavigateToBilling = { navigate(PanoRoute.Billing) },
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.DeleteAccount> { route ->

            onSetTitleRes(route, Res.string.delete_account)
            DeleteAccountScreen(
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.BillingTroubleshoot> { route ->

            onSetTitleRes(route, Res.string.help)
            BillingTroubleshootScreen(
                onBack = goBack,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.Billing> {
            BillingScreen(
                onBack = goBack,
                onNavigateToTroubleshoot = { navigate(PanoRoute.BillingTroubleshoot) },
                viewModel = mainViewModel,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.Prefs> { route ->

            onSetTitleRes(route, Res.string.settings)
            PrefsScreen(
                onNavigate = navigate,
                modifier = Modifier.navColumn()
            )
        }

        entry<PanoRoute.Translators> { route ->
            onSetTitleRes(route, Res.string.pref_translate_credits)
            TranslatorsScreen(
                modifier = Modifier.navColumn()
            )
        }

        entry<PanoRoute.Import> { route ->
            onSetTitleRes(route, Res.string.pref_import)
            ImportScreen(
                onBack = goBack,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.Export> { route ->
            onSetTitleRes(route, Res.string.pref_export)
            ExportScreen(
                onBack = goBack,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.ExportScrobbles> { route ->
            onSetTitleRes(route, Res.string.export_scrobbles)
            ExportScrobblesScreen(
                onBack = goBack,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.WebView> { route ->
            WebViewScreen(
                initialUrl = route.url,
                userAccountTemp = route.userAccountTemp,
                onSetTitle = { title -> onSetTitle(route, title) },
                onBack = goBack,
                onNavigate = navigate,
                modifier = Modifier.navColumn().padding(panoContentPadding())
                // webview has issues with nested scroll
            )
        }

        entry<PanoRoute.OobLastfmAuth> { route ->
            onSetTitleRes(
                route,
                if (PlatformStuff.isTv)
                    Res.string.scan_qr
                else
                    Res.string.login_in_browser
            )
            OobLastfmLoginScreen(
                userAccountTemp = route.userAccountTemp,
                onBack = goBack,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.Search> { route ->
            onSetTitleString(
                route,
                stringResource(Res.string.search) + ": " + stringResource(Res.string.lastfm)
            )

            SearchScreen(
                searchFieldState = searchFieldState,
                onNavigate = navigate,
                modifier = Modifier.navColumn()
            )
        }


        entry<PanoRoute.Onboarding> {
            OnboardingScreen(
                onNavigate = navigate,
                onDone = onSetOnboardingFinished,
                mainViewModel = mainViewModel,
                modifier = Modifier.navScrollableColumn()
            )
        }

        entry<PanoRoute.MusicEntryInfoPager> { route ->
            onSetTitleString(route, route.artist.name)

            InfoPagerScreen(
                artist = route.artist,
                user = route.user,
                appId = route.appId,
                tabIdx = getTabIdx(
                    route,
                    when (route.entryType) {
                        Stuff.TYPE_ARTISTS -> 0
                        Stuff.TYPE_ALBUMS -> 1
                        Stuff.TYPE_TRACKS -> 2
                        else -> 0
                    }
                ),
                onSetTabIdx = { tab ->
                    onSetTabIdx(route, tab)
                },
                tabsList = getTabData(route),
                onNavigate = navigate,
                modifier = Modifier.navColumn()
            )
        }


        entry<PanoRoute.ChartsPager> { route ->
            ChartsPagerScreen(
                user = route.user,
                tabIdx = getTabIdx(
                    route,
                    when (route.chartsType) {
                        Stuff.TYPE_ARTISTS -> 0
                        Stuff.TYPE_ALBUMS -> 1
                        Stuff.TYPE_TRACKS -> 2
                        else -> 0
                    }
                ),
                onSetTabIdx = { tab ->
                    onSetTabIdx(route, tab)
                },
                tabsList = getTabData(route),
                onNavigate = navigate,
                modifier = Modifier.navColumn()
            )
        }

        entry<PanoRoute.SimilarTracks> { route ->
            val entry = route.track
            val title = Stuff.formatBigHyphen(
                entry.artist.name,
                entry.name
            )

            onSetTitleString(route, title)

            SimilarTracksScreen(
                track = route.track,
                user = route.user,
                appId = route.appId,
                onNavigate = navigate,
                modifier = Modifier.navColumn()
            )
        }

        entry<PanoRoute.Help> { route ->
            onSetTitleRes(route, Res.string.faq)

            HelpScreen(
                searchFieldState = searchFieldState,
                searchTerm = route.searchTerm,
                modifier = Modifier.navColumn().padding(panoContentPadding())
            )
        }

        entry<PanoRoute.PrivacyPolicy> { route ->
            onSetTitleRes(route, Res.string.pref_privacy_policy)

            PrivacyPolicyScreen(
                modifier = Modifier.navColumn().padding(panoContentPadding())
            )
        }

        entry<PanoRoute.TrackHistory> { route ->
            val track = route.track
            val user = route.user

            TrackHistoryScreen(
                track = track,
                user = user,
                onSetTitle = { title -> onSetTitle(route, title) },
                onNavigate = navigate,
                modifier = Modifier.navColumn()
            )
        }

        panoModalNavGraph(
            onSetTitle = onSetTitle,
            navigate = navigate,
            goBack = goBack,
            onExpandModal = onExpandModal,
        )

        panoPlatformSpecificNavGraph(
            onSetTitle = onSetTitle,
            navigate = navigate,
            goBack = goBack,
        )
    }
}

package com.arn.scrobble.navigation

import androidx.navigation3.runtime.NavKey
import com.arn.scrobble.api.AccountType
import com.arn.scrobble.api.UserAccountTemp
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.api.lastfm.Album
import com.arn.scrobble.api.lastfm.Artist
import com.arn.scrobble.api.lastfm.Tag
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.charts.TimePeriod
import com.arn.scrobble.updates.UpdateAction
import kotlinx.serialization.Serializable
import pano_scrobbler.composeapp.generated.resources.Res

@Serializable
sealed interface PanoRoute : NavKey {

    @Serializable
    sealed interface DeepLinkable : PanoRoute

    @Serializable
    sealed interface HasSearch : PanoRoute

    @Serializable
    sealed interface SearchRequestsFocus : HasSearch

    sealed interface HasTabs : PanoRoute {
        fun getTabsList(accountType: AccountType): List<PanoTab>
    }

    sealed interface HasFab : PanoRoute {
        fun getFabData(): PanoFabData
    }

    sealed interface HasUser : PanoRoute {
        val user: UserCached?
    }

    sealed interface HasTimePeriods

    @Serializable
    data class SelfHomePager(val digestTypeStr: String? = null) :
        PanoRoute, DeepLinkable, HasTabs, HasUser {
        override val user = null

        override fun getTabsList(accountType: AccountType) = homePagerTabData(accountType)

    }

    @Serializable
    data class OthersHomePager(override val user: UserCached) : PanoRoute, HasTabs, HasUser {
        override fun getTabsList(accountType: AccountType) = homePagerTabData(accountType)

    }

    @Serializable
    data object OssCredits : PanoRoute

    @Serializable
    data object Prefs : PanoRoute, DeepLinkable, HasSearch

    @Serializable
    data object DeleteAccount : PanoRoute

    @Serializable
    data object Translators : PanoRoute

    @Serializable
    data object BillingTroubleshoot : PanoRoute

    @Serializable
    data object Billing : PanoRoute, DeepLinkable

    @Serializable
    data object Import : PanoRoute

    @Serializable
    data object Export : PanoRoute

    @Serializable
    data object ExportScrobbles : PanoRoute

    @Serializable
    data object ThemeChooser : PanoRoute

    @Serializable
    data object Onboarding : PanoRoute

    @Serializable
    data object Search : PanoRoute, DeepLinkable, HasSearch, SearchRequestsFocus

    @Serializable
    data class WebView(
        val url: String,
        val userAccountTemp: UserAccountTemp? = null,
    ) : PanoRoute

    @Serializable
    data class OobLastfmAuth(
        val userAccountTemp: UserAccountTemp,
    ) : PanoRoute

    @Serializable
    data class MusicEntryInfoPager(
        val artist: Artist,
        override val user: UserCached,
        val entryType: Int,
        val appId: String? = null,
    ) : PanoRoute, DeepLinkable, HasTabs, HasUser {

        override fun getTabsList(accountType: AccountType) = listOf(
            PanoTab.TopArtists,
            PanoTab.TopAlbums,
            PanoTab.TopTracks,
        )
    }

    @Serializable
    data class ChartsPager(
        override val user: UserCached,
        val chartsType: Int,
    ) : PanoRoute, HasTabs, HasUser, HasTimePeriods {

        override fun getTabsList(accountType: AccountType) = listOf(
            PanoTab.TopArtists,
            PanoTab.TopAlbums,
            PanoTab.TopTracks,
        )
    }

    @Serializable
    data class SimilarTracks(
        val track: Track,
        override val user: UserCached,
        val appId: String? = null,
    ) : PanoRoute, DeepLinkable, HasUser

    @Serializable
    data class Random(override val user: UserCached) : PanoRoute, HasUser, HasTimePeriods

    @Serializable
    data class TrackHistory(val track: Track, override val user: UserCached) : PanoRoute,
        DeepLinkable, HasUser


    @Serializable
    data class Help(val searchTerm: String = "") : PanoRoute, HasSearch

    @Serializable
    data object PrivacyPolicy : PanoRoute

    @Serializable
    data object Blank : PanoRoute

    @Serializable
    sealed interface Modal : PanoRoute {

        @Serializable
        sealed interface CanExpand : Modal {
            val isExpanded: Boolean
            fun copyExpanded(): Modal
        }

        @Serializable
        data class Changelog(val text: String) : Modal

        @Serializable
        data object ChartsLegend : Modal

        @Serializable
        data class UpdateAvailable(
            val updateAction: UpdateAction,
        ) : Modal


        @Serializable
        data object HiddenTags : Modal

        @Serializable
        data class TagInfo(
            val tag: Tag,
            override val isExpanded: Boolean = false
        ) : Modal, CanExpand {

            override fun copyExpanded() = copy(isExpanded = true)
        }

        @Serializable
        data class MusicEntryInfo(
            val artist: Artist? = null,
            val album: Album? = null,
            val track: Track? = null,
            val user: UserCached,
            val appId: String? = null,
            override val isExpanded: Boolean = false
        ) : Modal, DeepLinkable, CanExpand {
            override fun copyExpanded() = copy(isExpanded = true)
        }


        @Serializable
        data class ShowLink(val url: String) : Modal

        @Serializable
        data object ProxyPref : Modal

        @Serializable
        data class TimePicker(
            val initialHour: Int,
            val initialMinute: Int,
        ) : Modal

        @Serializable
        data class DateRangePicker(
            val selectedDateRange: Pair<Long, Long>?,
            val allowedRange: Pair<Long, Long>,
        ) : Modal

        @Serializable
        data class DatePicker(
            val selectedDate: Long?,
            val allowedRange: Pair<Long, Long>,
            val weeksOnly: Boolean,
        ) : Modal
    }

    fun homePagerTabData(accountType: AccountType): List<PanoTab> {
        return listOf(PanoTab.Scrobbles, PanoTab.Following, PanoTab.Charts)
    }

    fun isModal() = if (this is Modal.CanExpand)
        !isExpanded
    else
        this is Modal
}
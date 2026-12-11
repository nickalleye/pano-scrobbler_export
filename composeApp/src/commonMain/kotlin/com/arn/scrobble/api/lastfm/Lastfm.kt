package com.arn.scrobble.api.lastfm

import com.arn.scrobble.api.DrawerData
import com.arn.scrobble.api.Requesters
import com.arn.scrobble.api.Requesters.getPageResult
import com.arn.scrobble.api.Requesters.getResult
import com.arn.scrobble.api.Scrobblable
import com.arn.scrobble.api.Scrobblables
import com.arn.scrobble.api.UserAccountSerializable
import com.arn.scrobble.api.UserAccountTemp
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.api.UserCached.Companion.toUserCached
import com.arn.scrobble.api.cache.CacheStrategy
import com.arn.scrobble.charts.ListeningActivity
import com.arn.scrobble.charts.TimePeriod
import com.arn.scrobble.charts.TimePeriodsGenerator
import com.arn.scrobble.db.PanoDb
import com.arn.scrobble.db.SeenTrackAlbumAssociation
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.Stuff.cacheStrategy
import com.arn.scrobble.utils.Stuff.setMidnight
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.url
import io.ktor.http.Parameters
import io.ktor.http.parametersOf
import kotlinx.coroutines.launch
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Calendar
import java.util.TreeMap

open class LastFm(userAccount: UserAccountSerializable) : Scrobblable(userAccount) {
    protected open val apiKey = Requesters.lastfmUnauthedRequester.apiKey

    protected val apiRoot = userAccount.apiRoot ?: Stuff.LASTFM_API_ROOT

    protected val client get() = Requesters.genericKtorClient

    private val outerScope = Stuff.appScope

    private fun HttpRequestBuilder.commonReq() {
        url(apiRoot)
        parameter("format", "json")
        parameter("api_key", apiKey)
        parameter("sk", userAccount.authKey)
    }

    override suspend fun getRecents(
        page: Int,
        username: String,
        cached: Boolean,
        from: Long,
        to: Long,
        includeNowPlaying: Boolean,
        limit: Int,
    ): Result<PageResult<Track>> {
        val cacheStrategy = if (cached)
            CacheStrategy.CACHE_ONLY_INCLUDE_EXPIRED
        else
            CacheStrategy.NETWORK_ONLY
        val _from = if (to > 0 && from <= 0) 1 else (from / 1000)
        val _to =
            if (from > 0 && to <= 0) (System.currentTimeMillis() / 1000) else (to / 1000)

        return client.getPageResult<RecentTracksResponse, Track>(
            transform = { it.recenttracks },
        ) {
            parameter("method", "user.getRecentTracks")
            parameter("user", username)
            parameter("limit", limit)
            parameter("page", page)

            if (_from > 0 && _to > 0) {
                parameter("from", _from)
                parameter("to", _to)
            }

            parameter("extended", 1)
            cacheStrategy(cacheStrategy)
            commonReq()
        }.map {
            val pageResult = it.fixTracksPage(includeNowPlaying)
            // run cache hook
            if (userAccount.user.isSelf) {
                outerScope.launch {
                    PanoDb.db.getSeenEntitiesDao().saveRecentTracks(
                        pageResult.entries,
                        mayHaveAlbumArt = true,
                        savedLoved = true,
                        priority = SeenTrackAlbumAssociation.Priority.RECENT_TRACKS,
                    )
                }
            }
            pageResult
        }
    }


    override suspend fun getLoves(
        page: Int,
        username: String,
        cacheStrategy: CacheStrategy,
        limit: Int,
    ): Result<PageResult<Track>> {
        return client.getPageResult<LovedTracksResponse, Track>(transform = { it.lovedtracks }) {
            parameter("method", "user.getLovedTracks")
            parameter("user", username)
            parameter("limit", limit)
            parameter("page", page)
            parameter("extended", 1)
            cacheStrategy(cacheStrategy)
            commonReq()
        }.map {
            val pageResult = it.copy(entries = it.entries.map { it.copy(userloved = true) })

            // cache hook
            if (userAccount.user.isSelf)
                outerScope.launch {
                    PanoDb.db.getSeenEntitiesDao().saveLovedTracks(pageResult.entries)
                }

            pageResult
        }
    }

    override suspend fun getFriends(
        page: Int,
        username: String,
        cached: Boolean,
        limit: Int,
    ): Result<PageResult<User>> {
        val cacheStrategy = if (cached) CacheStrategy.CACHE_ONLY_INCLUDE_EXPIRED
        else CacheStrategy.NETWORK_ONLY

        return client.getPageResult<FriendsResponse, User>(transform = { it.friends }) {
            parameter("method", "user.getFriends")
            parameter("user", username)
            parameter("page", page)
            parameter("limit", limit)
            cacheStrategy(cacheStrategy)
            commonReq()
        }.recoverCatching {
            // {"message":"no such page","error":6}
            if (it is ApiException && it.code == 6) {
                PageResult(
                    PageAttr(
                        page = 1,
                        totalPages = 1,
                        total = 0,
                    ),
                    emptyList(),
                )
            } else throw it
        }
    }

    override suspend fun loadDrawerData(username: String): Result<DrawerData>? {
        return userGetInfo(username).map { user ->
            val cal = Calendar.getInstance()
            cal.setMidnight()

            val scrobblesToday = getRecents(
                username = username,
                page = 1,
                limit = 1,
                cached = false,
                from = cal.timeInMillis,
                to = System.currentTimeMillis()
            ).map {
                it.attr.total ?: 0
            }

            DrawerData(
                scrobblesToday = scrobblesToday.getOrDefault(0),
                scrobblesTotal = user.playcount ?: 0,
                artistCount = user.artist_count ?: 0,
                albumCount = user.album_count ?: 0,
                trackCount = user.track_count ?: 0,
                profilePicUrl = user.image?.medium,
                autoCorrectEnabled = user.corrections ?: false
            )
        }
    }

    override suspend fun getCharts(
        type: Int,
        timePeriod: TimePeriod,
        page: Int,
        username: String,
        cacheStrategy: CacheStrategy,
        limit: Int,
    ): Result<PageResult<out MusicEntry>> {

        fun HttpRequestBuilder.baseReq() {
            parameter("user", username)
            if (limit > 0)
                parameter("limit", limit)
            if (timePeriod.lastfmPeriod != null) {
                parameter("period", timePeriod.lastfmPeriod.value)
                parameter("page", page)
            } else {
                val fromStr = (timePeriod.start / 1000).toString()
                val toStr = (timePeriod.end / 1000).toString()

                parameter("from", fromStr)
                parameter("to", toStr)
            }
            cacheStrategy(cacheStrategy)
            commonReq()
        }

        val pr = if (timePeriod.lastfmPeriod != null) {
            when (type) {
                Stuff.TYPE_ARTISTS -> return client.getPageResult<TopArtistsResponse, Artist>(
                    transform = { it.topartists },
                ) {
                    parameter("method", "user.getTopArtists")
                    baseReq()
                }

                Stuff.TYPE_ALBUMS -> client.getPageResult<TopAlbumsResponse, Album>(
                    transform = {
                        // cache hook
                        outerScope.launch {
                            PanoDb.db.getSeenEntitiesDao().saveTopAlbumArts(it.topalbums.entries)
                        }

                        it.topalbums
                    },
                ) {
                    parameter("method", "user.getTopAlbums")
                    baseReq()
                }

                else -> client.getPageResult<TopTracksResponse, Track>(
                    transform = { it.toptracks },
                ) {
                    parameter("method", "user.getTopTracks")
                    baseReq()
                }
            }
        } else {
            when (type) {
                Stuff.TYPE_ARTISTS -> client.getResult<WeeklyArtistChartResponse> {
                    parameter("method", "user.getWeeklyArtistChart")
                    baseReq()
                }.map { it.weeklyartistchart.artist }

                Stuff.TYPE_ALBUMS -> client.getResult<WeeklyAlbumChartResponse> {
                    parameter("method", "user.getWeeklyAlbumChart")
                    baseReq()
                }.map { it.weeklyalbumchart.album }

                else -> client.getResult<WeeklyTrackChartResponse> {
                    parameter("method", "user.getWeeklyTrackChart")
                    baseReq()
                }.map { it.weeklytrackchart.track }
            }.map {
                PageResult(
                    PageAttr(
                        page = 1,
                        totalPages = 1,
                        total = it.size,
                    ),
                    it,
                )
            }
        }
        return pr
    }


    override suspend fun getListeningActivity(
        timePeriod: TimePeriod, user: UserCached?, cacheStrategy: CacheStrategy,
    ): ListeningActivity {
        val username = user?.name ?: userAccount.user.name
        val registeredTime = user?.registeredTime ?: userAccount.user.registeredTime

        val listeningActivity = TimePeriodsGenerator.forListeningActivity(
            timePeriod, registeredTime
        )

        val timePeriodsToCounts = listeningActivity.timePeriodsToCounts.mapValues { (it, _) ->
            if (it.start < System.currentTimeMillis()) {
                getRecents(
                    username = username,
                    from = it.start,
                    to = it.end,
                    page = 1,
                    limit = 1
                ).map { it.attr.totalPages }.getOrDefault(0)
            } else
                0
        }

        return listeningActivity.copy(timePeriodsToCounts = timePeriodsToCounts)
    }


    suspend fun getUserTagsFor(entry: MusicEntry) = client.getResult<TagsResponse> {
        when (entry) {
            is Artist -> {
                parameter("method", "artist.getTags")
                doubleEncodePlusParam("artist", entry.name)
            }

            is Album -> {
                parameter("method", "album.getTags")
                doubleEncodePlusParam("artist", entry.artist!!.name)
                doubleEncodePlusParam("album", entry.name)
            }

            is Track -> {
                parameter("method", "track.getTags")
                doubleEncodePlusParam("artist", entry.artist.name)
                doubleEncodePlusParam("track", entry.name)
            }
        }

        commonReq()
    }

    suspend fun userGetInfo(
        username: String,
    ) = client.getResult<UserGetInfoResponse> {
        parameter("method", "user.getInfo")
        parameter("user", username)
        commonReq()
    }.map { it.user }


    suspend fun userGetTopTags(
        username: String = userAccount.user.name,
        limit: Int? = null,
    ) = client.getResult<TagsResponse> {
        parameter("method", "user.getTopTags")
        parameter("user", username)
        parameter("limit", limit)
        commonReq()
    }

    suspend fun userGetTrackScrobbles(
        track: Track,
        page: Int? = null,
        username: String = userAccount.user.name,
        limit: Int? = null,
    ) =
        client.getPageResult<TrackScrobblesResponse, Track>(transform = { it.trackscrobbles }) {
            parameter("method", "user.getTrackScrobbles")
            // does not have the double encoding bug for some reason
            parameter("artist", track.artist.name)
            parameter("track", track.name)
            parameter("user", username)
            parameter("limit", limit)
            parameter("page", page)
            commonReq()
        }.map { it.fixTracksPage() }

    private fun PageResult<Track>.fixTracksPage(includeNowPlaying: Boolean = false): PageResult<Track> {
        val newEntries = entries.mapNotNull {
            if (!includeNowPlaying && it.isNowPlaying)
                null
            else if (it.album?.name == "")
                it.copy(album = null)
            else
            // copy the album art
                it.copyImageToAlbum()
        }

        return copy(entries = newEntries)
    }

    // lfm double encoding bug
    private fun HttpRequestBuilder.doubleEncodePlusParam(
        key: String,
        value: String?
    ) {
        parameter(key, value?.replace("+", "%2B"))
    }

    companion object {

        private fun String.md5(): String {
            val md = MessageDigest.getInstance("MD5")
            return BigInteger(1, md.digest(toByteArray())).toString(16).padStart(32, '0')
        }

        fun toFormParametersWithSig(
            params: Map<String, String?>, secret: String,
        ): Parameters {
            val paramsOrdered =
                TreeMap<String, String>(params.filter { !it.value.isNullOrEmpty() && it.key.lowercase() != "format" })
            val b = StringBuilder(100)

            paramsOrdered.forEach { (key, value) ->
                b.append(key)
                b.append(value)
            }

            b.append(secret)
            paramsOrdered["api_sig"] = b.toString().md5()
            paramsOrdered["format"] = "json"

            return parametersOf(paramsOrdered.mapValues { (k, v) -> listOf(v) })
        }

        suspend fun authAndGetSession(
            userAccountTemp: UserAccountTemp,
        ): Result<Session> {
            val apiKey = Requesters.lastfmUnauthedRequester.apiKey
            val apiSecret = Requesters.lastfmUnauthedRequester.apiSecret

            val apiRoot = userAccountTemp.apiRoot ?: Stuff.LASTFM_API_ROOT

            return Requesters.lastfmUnauthedRequester.getSession(
                apiRoot,
                apiKey,
                apiSecret,
                userAccountTemp.authKey
            ).mapCatching { session ->
                // get user info
                Requesters.genericKtorClient.getResult<UserGetInfoResponse> {
                    url(userAccountTemp.apiRoot ?: Stuff.LASTFM_API_ROOT)
                    parameter("method", "user.getInfo")
                    parameter("format", "json")
                    parameter("api_key", apiKey)
                    parameter("sk", session.key)
                    parameter("user", session.name)
                }
                    .map { it.user.toUserCached() }
                    .recover {
                        // if fetching user info fails, create a user with just the name
                        val username = session.name ?: "user"
                        UserCached(
                            username,
                            "$apiRoot/user/$username",
                            username,
                            "",
                            -1,
                        )
                    }
                    .onSuccess { user ->
                        // save account
                        val account = UserAccountSerializable(
                            userAccountTemp.type,
                            user,
                            session.key,
                            userAccountTemp.apiRoot,
                        )

                        Scrobblables.add(account)
                    }

                session
            }
        }
    }
}

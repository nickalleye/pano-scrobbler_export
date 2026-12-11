package com.arn.scrobble.recents

import androidx.paging.PagingSource
import androidx.paging.PagingState
import co.touchlab.kermit.Logger
import com.arn.scrobble.api.AccountType
import com.arn.scrobble.api.Scrobblables
import com.arn.scrobble.api.lastfm.LastFm
import com.arn.scrobble.api.lastfm.PageResult
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.utils.Stuff

class ScrobblesPagingSource(
    private val username: String,
    private val loadLovedTracks: Boolean,
    private val timeJumpMillis: Long?,
    private val track: Track?,
    private val cachedOnly: Boolean,
    private val onSetFirstScrobbleTime: (Long) -> Unit,
    private val onSetFirstPageLoadedTime: (Long?) -> Unit,
    private val onSetTotal: (Int?) -> Unit,
) : PagingSource<ScrobblesLoaderPage, Track>() {

    private val limit = Stuff.DEFAULT_PAGE_SIZE

    override suspend fun load(params: LoadParams<ScrobblesLoaderPage>): LoadResult<ScrobblesLoaderPage, Track> {
        val page = params.key?.page ?: 1
        val lastScrobbleTimestamp = params.key?.lastScrobbleTimestamp

        val includeNowPlaying = timeJumpMillis == null && page == 1
        val currentScrobblable = Scrobblables.current
        var firstRecentsPageLoadedTime: Long? = null

        val result = when {
            track != null -> {
                (currentScrobblable as? LastFm)
                    ?.userGetTrackScrobbles(track, page, username, limit)
            }

            loadLovedTracks -> {
                currentScrobblable?.getLoves(page, username)
            }

            else -> {
                Logger.d { "load page $page cached: $cachedOnly" }
                currentScrobblable?.getRecents(
                    page,
                    username,
                    cached = cachedOnly,
                    to = timeJumpMillis ?: -1,
                    includeNowPlaying = includeNowPlaying,
                    limit = limit
                ).also {
                    if (page == 1)
                        firstRecentsPageLoadedTime = System.currentTimeMillis()
                }
            }
        }

        onSetFirstPageLoadedTime(firstRecentsPageLoadedTime)

        return if (result?.isSuccess == true) {
            val pr = result.getOrThrow()
//            // all entries should be older than lastScrobbleTimestamp
//            val entries = if (lastScrobbleTimestamp != null)
//                pr.entries.filter { (it.date ?: 0) < lastScrobbleTimestamp }
//            else
//                pr.entries
            val entries = pr.entries


            val prevPage = if (pr.attr.page <= 1) null else pr.attr.page - 1
            val nextPage = if (pr.attr.totalPages <= pr.attr.page) null else pr.attr.page + 1
            val total = pr.attr.total

            if (currentScrobblable?.userAccount?.type == AccountType.LASTFM)
                onSetTotal(total)
            else
                onSetTotal(null)

            if (track != null) {
                val firstScrobbleTime = loadFirstScrobbleTime(track, pr, total ?: 0)
                firstScrobbleTime?.let { onSetFirstScrobbleTime(it) }
            }

            LoadResult.Page(
                data = entries,
                prevKey = prevPage?.let { ScrobblesLoaderPage(it, null) },
                nextKey = nextPage?.let { ScrobblesLoaderPage(it, entries.lastOrNull()?.date) },
                itemsAfter = if (nextPage == null) 0 else 2
            )
        } else {
            val exception = result?.exceptionOrNull() ?: IllegalStateException("Not logged in")
            if (cachedOnly)
                LoadResult.Page(emptyList(), null, null)
            else
                LoadResult.Error(exception)
        }
    }

    override fun getRefreshKey(state: PagingState<ScrobblesLoaderPage, Track>): ScrobblesLoaderPage {
        return ScrobblesLoaderPage(
            page = 1,
            lastScrobbleTimestamp = null
        )
    }

    private suspend fun loadFirstScrobbleTime(
        track: Track,
        pr: PageResult<Track>,
        total: Int,
    ): Long? {
        return if (total > pr.entries.size)
            (Scrobblables.current as? LastFm)
                ?.userGetTrackScrobbles(
                    track = track,
                    username = username,
                    page = total,
                    limit = 1,
                )
                ?.getOrNull()
                ?.entries
                ?.firstOrNull()
                ?.date
        else
            pr.entries.lastOrNull()?.date
    }

}
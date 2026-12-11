package com.arn.scrobble.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.insertSeparators
import androidx.paging.map
import com.arn.scrobble.api.AccountType
import com.arn.scrobble.api.Scrobblables
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.api.lastfm.LastFm
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.ui.generateKey
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.time.Duration.Companion.milliseconds

class ScrobblesVM(
    val user: UserCached,
    track: Track?,
) : ViewModel() {
    private val _input = MutableStateFlow<ScrobblesInput?>(null)
    private val _firstScrobbleTime = MutableStateFlow<Long?>(null)
    val firstScrobbleTime = _firstScrobbleTime.asStateFlow()
    private val _total = MutableStateFlow(track?.userplaycount)
    val total = _total.asStateFlow()
    private val _loadedCachedVersion = MutableStateFlow(false)
    private val _firstPageLoadedTime = MutableStateFlow<Long?>(null)
    val firstPageLoadedTime = _firstPageLoadedTime.asStateFlow()

    private val pagingConfig = PagingConfig(
        pageSize = Stuff.DEFAULT_PAGE_SIZE,
        enablePlaceholders = true,
        initialLoadSize = Stuff.DEFAULT_PAGE_SIZE,
        prefetchDistance = 4
    )

    val tracks = _input
        .filterNotNull()
        .combine(_loadedCachedVersion) { input, loadedCachedVersion ->
            input to if (user.isSelf && track == null) loadedCachedVersion else true
        }
        .flatMapLatest { (input, loadedCachedVersion) ->
            Pager(
                config = pagingConfig,
                pagingSourceFactory = {
                    ScrobblesPagingSource(
                        username = user.name,
                        loadLovedTracks = input.loadLoved,
                        timeJumpMillis = input.timeJumpMillis,
                        track = track,
                        cachedOnly = !loadedCachedVersion,
                        onSetFirstScrobbleTime = { _firstScrobbleTime.value = it },
                        onSetFirstPageLoadedTime = { _firstPageLoadedTime.value = it },
                        onSetTotal = {
                            _total.value = if (input.loadLoved || track != null) it else null
                        }
                    )
                }
            ).flow
                .cachedIn(viewModelScope)
                .map { pagingData ->
                    if (!_loadedCachedVersion.value) {
                        viewModelScope.launch {
                            delay(50.milliseconds)
                            _loadedCachedVersion.value = true
                        }
                    }

                    val keysSeen = mutableSetOf<String>()
                    val calendar = Calendar.getInstance()
                    val uniqueTracks: androidx.paging.PagingData<TrackWrapper> = pagingData
                        .map { item ->
                            val key = item.generateKey()
                            TrackWrapper.TrackItem(item, key) as TrackWrapper
                        }
                        .filter { item -> keysSeen.add(item.key) }

                    if (track == null && !input.loadLoved) {
                        uniqueTracks.insertSeparators { before, after ->
                            val beforeTrack = (before as? TrackWrapper.TrackItem)?.track
                            val afterTrack = (after as? TrackWrapper.TrackItem)?.track
                            if (beforeTrack?.date == null || afterTrack?.date == null) {
                                return@insertSeparators null
                            }

                            calendar.timeInMillis = beforeTrack.date
                            val beforeDay = calendar[Calendar.DAY_OF_YEAR]
                            calendar.timeInMillis = afterTrack.date
                            val afterDay = calendar[Calendar.DAY_OF_YEAR]

                            if (beforeDay != afterDay) {
                                TrackWrapper.SeparatorItem(
                                    afterTrack.date,
                                    "sep_${afterTrack.date}"
                                )
                            } else {
                                null
                            }
                        }
                    } else {
                        uniqueTracks
                    }
                }
        }
        .cachedIn(viewModelScope)

    init {
        if (user.isSelf) {
            viewModelScope.launch {
                fetchLovesForCacheIfNeeded()
            }
        }
    }

    fun setScrobblesInput(input: ScrobblesInput) {
        _input.value = input
    }

    private suspend fun fetchLovesForCacheIfNeeded() {
        val currentScrobblable = Scrobblables.current
        if (currentScrobblable?.userAccount?.type == AccountType.LASTFM &&
            !PlatformStuff.mainPrefs.data.map { it.lovesFetchedForCache }.first()
        ) {
            currentScrobblable.getLoves(1, limit = 1000)
                .onSuccess {
                    PlatformStuff.mainPrefs.updateData { it.copy(lovesFetchedForCache = true) }
                }
        }
    }
}

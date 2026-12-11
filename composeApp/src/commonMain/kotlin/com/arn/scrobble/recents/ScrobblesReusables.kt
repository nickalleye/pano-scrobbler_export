package com.arn.scrobble.recents

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.ui.ListLoadError
import com.arn.scrobble.ui.MusicEntryListItem
import com.arn.scrobble.ui.getMusicEntryPlaceholderItem
import com.arn.scrobble.ui.shimmerWindowBounds
import com.arn.scrobble.utils.Stuff

fun LazyListScope.scrobblesPlaceholdersAndErrors(
    tracks: LazyPagingItems<TrackWrapper>,
    onNavigate: (PanoRoute) -> Unit,
) {
    when {
        tracks.loadState.refresh is LoadState.Loading -> {
            items(10, key = { "shimmer_$it" }) {
                MusicEntryListItem(
                    entry = getMusicEntryPlaceholderItem(Stuff.TYPE_TRACKS),
                    forShimmer = true,
                    onEntryClick = {},
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .shimmerWindowBounds()
                )
            }
        }

        tracks.loadState.refresh is LoadState.Error ||
                tracks.loadState.append is LoadState.Error -> {
            val error = (tracks.loadState.refresh as? LoadState.Error)
                ?: (tracks.loadState.append as? LoadState.Error)
            if (error != null) {
                item {
                    ListLoadError(
                        modifier = Modifier.animateItem(),
                        throwable = error.error,
                        onRetry = { tracks.retry() }
                    )
                }
            }
        }
    }
}

fun LazyListScope.scrobblesListItems(
    tracks: LazyPagingItems<TrackWrapper>,
    user: UserCached,
    onNavigate: (PanoRoute) -> Unit,
) {
    items(
        tracks.itemCount,
        key = tracks.itemKey { it.key }
    ) { index ->
        when (val item = tracks[index]) {
            is TrackWrapper.SeparatorItem -> HorizontalDivider(
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 16.dp)
            )

            is TrackWrapper.TrackItem, null -> {
                val track = item?.track
                    ?: getMusicEntryPlaceholderItem(Stuff.TYPE_TRACKS) as Track
                MusicEntryListItem(
                    entry = track,
                    onEntryClick = {
                        onNavigate(
                            PanoRoute.Modal.MusicEntryInfo(
                                user = user,
                                track = track,
                                appId = null
                            )
                        )
                    },
                    forShimmer = item == null,
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .then(if (item == null) Modifier.shimmerWindowBounds() else Modifier)
                )
            }
        }
    }
}

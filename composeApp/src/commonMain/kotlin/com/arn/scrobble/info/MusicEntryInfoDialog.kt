package com.arn.scrobble.info

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.api.lastfm.Album
import com.arn.scrobble.api.lastfm.Artist
import com.arn.scrobble.api.lastfm.MusicEntry
import com.arn.scrobble.api.lastfm.Tag
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.billing.LocalLicenseValidState
import com.arn.scrobble.icons.AddPhotoAlternate
import com.arn.scrobble.icons.Album
import com.arn.scrobble.icons.BrokenImage
import com.arn.scrobble.icons.Close
import com.arn.scrobble.icons.ContentCopy
import com.arn.scrobble.icons.Favorite
import com.arn.scrobble.icons.FavoriteFilled
import com.arn.scrobble.icons.Icons
import com.arn.scrobble.icons.Mic
import com.arn.scrobble.icons.MusicNote
import com.arn.scrobble.icons.OpenInBrowser
import com.arn.scrobble.icons.Search
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.panoicons.PanoIcons
import com.arn.scrobble.panoicons.UserTag
import com.arn.scrobble.ui.EntriesRow
import com.arn.scrobble.ui.ExpandableHeaderItem
import com.arn.scrobble.ui.IconButtonWithTooltip
import com.arn.scrobble.ui.PanoOutlinedTextField
import com.arn.scrobble.ui.getMusicEntryPlaceholderItem
import com.arn.scrobble.ui.myTransparentCheckableItemColors
import com.arn.scrobble.ui.placeholderImageVectorPainter
import com.arn.scrobble.ui.placeholderPainter
import com.arn.scrobble.ui.shimmerWindowBounds
import com.arn.scrobble.utils.LocaleUtils.format
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.Stuff.collectAsStateWithInitialValue
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.add_photo
import pano_scrobbler.composeapp.generated.resources.album_art
import pano_scrobbler.composeapp.generated.resources.artist_image
import pano_scrobbler.composeapp.generated.resources.copy
import pano_scrobbler.composeapp.generated.resources.delete
import pano_scrobbler.composeapp.generated.resources.listeners
import pano_scrobbler.composeapp.generated.resources.love
import pano_scrobbler.composeapp.generated.resources.more_info
import pano_scrobbler.composeapp.generated.resources.my_tags
import pano_scrobbler.composeapp.generated.resources.not_found
import pano_scrobbler.composeapp.generated.resources.num_tracks
import pano_scrobbler.composeapp.generated.resources.scrobbles
import pano_scrobbler.composeapp.generated.resources.search
import pano_scrobbler.composeapp.generated.resources.similar_artists
import pano_scrobbler.composeapp.generated.resources.similar_tracks
import pano_scrobbler.composeapp.generated.resources.top_albums
import pano_scrobbler.composeapp.generated.resources.top_tracks
import pano_scrobbler.composeapp.generated.resources.unlove
import pano_scrobbler.composeapp.generated.resources.user_loved
import pano_scrobbler.composeapp.generated.resources.user_tags_hint

@Composable
fun MusicEntryInfoDialog(
    musicEntry: MusicEntry,
    appId: String?,
    user: UserCached,
    onNavigate: (PanoRoute) -> Unit,
    scrollState: ScrollState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InfoVM = viewModel { InfoVM(musicEntry, user.name) },
) {
    val infoMap by viewModel.infoMap.collectAsStateWithLifecycle()
    val infoLoaded by viewModel.infoLoaded.collectAsStateWithLifecycle()
    val allTypes = remember {
        arrayOf(
            Stuff.TYPE_TRACKS,
            Stuff.TYPE_ARTISTS,
            Stuff.TYPE_ALBUMS,
            Stuff.TYPE_ALBUM_ARTISTS,
        )
    }
    val wikiLangs by PlatformStuff.mainPrefs.data.collectAsStateWithInitialValue { it.wikiLangs }
    var selectedLang by rememberSaveable { mutableStateOf(wikiLangs.firstOrNull() ?: "en") }
    var expandedHeaderType by rememberSaveable { mutableIntStateOf(-1) }
    var expandedWikiType by rememberSaveable { mutableIntStateOf(-1) }
    val useLastfm = true
    val entries = remember(infoMap) {
        allTypes.mapNotNull { type ->
            val entry = infoMap?.get(type)
            if (entry != null) {
                type to entry
            } else {
                null
            }
        }
    }

    val onHorizontalEntryItemClick: (MusicEntry) -> Unit = {
        onNavigate(
            PanoRoute.Modal.MusicEntryInfo(
                track = it as? Track,
                album = it as? Album,
                artist = it as? Artist,
                appId = appId,
                user = user
            )
        )
    }

    Column(
        modifier = modifier
            .shimmerWindowBounds(!infoLoaded)
    ) {
        entries.forEachIndexed { index, (type, entry) ->
            ExpandableHeaderItem(
                text = entry.name,
                icon = getMusicEntryIcon(type),
                canExpand = !(!useLastfm && entry is Track),
                expanded = expandedHeaderType == type,
                onToggle = {
                    if (useLastfm || entry !is Track) {
                        expandedHeaderType = if (expandedHeaderType == type) -1 else type
                    }
                    onExpand()
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            InfoActionsRow(
                entry = entry,
                appId = appId,
                onNavigate = onNavigate,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            InfoTags(
                tags = entry.tags?.tag ?: emptyList(),
                onTagClick = {
                    onNavigate(
                        PanoRoute.Modal.TagInfo(it)
                    )
                },
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            AnimatedVisibility(expandedHeaderType == type) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (entry is Album || entry is Artist) {
                        if (entry is Album) {
                            if (entry.tracks?.track != null) {
                                InfoTrackList(
                                    tracks = entry.tracks.track,
                                    onTrackClick = {
                                        onNavigate(
                                            PanoRoute.Modal.MusicEntryInfo(
                                                track = it,
                                                appId = appId,
                                                user = user
                                            )
                                        )
                                    },
                                )
                            }
                        } else if (entry is Artist && useLastfm) {
                            ArtistMisc(
                                entry,
                                isAlbumArtist = type == Stuff.TYPE_ALBUM_ARTISTS,
                                onHeaderClick = { t ->
                                    onNavigate(
                                        PanoRoute.MusicEntryInfoPager(
                                            artist = entry.copy(wiki = null),
                                            appId = appId,
                                            user = user,
                                            entryType = t
                                        )
                                    )
                                },
                                onItemClick = onHorizontalEntryItemClick
                            )
                        }

                    } else if (entry is Track && useLastfm) {
                        SimilarTracks(
                            entry,
                            onHeaderClick = {
                                onNavigate(
                                    PanoRoute.SimilarTracks(
                                        track = entry.copy(wiki = null),
                                        appId = appId,
                                        user = user
                                    )
                                )
                            },
                            onItemClick = onHorizontalEntryItemClick
                        )
                    }
                }
            }

            if (entry.playcount != null || entry.listeners != null || !infoLoaded) {
                InfoCountsForMusicEntry(
                    entry = entry,
                    user = user,
                    onNavigate = onNavigate,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }

            if (useLastfm && infoLoaded) {
                InfoWikiText(
                    text = entry.wiki?.content.orEmpty(),
                    maxLinesWhenCollapsed = 3,
                    expanded = expandedWikiType == type,
                    onExpandToggle = {
                        expandedWikiType = if (expandedWikiType == type) -1 else type
                    },
                    wikiLangs = wikiLangs,
                    selectedLang = selectedLang,
                    onSelectedLang = {
                        selectedLang = it
                        viewModel.setLang(it)
                    },
                    scrollState = scrollState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                )
            }

            if (index < entries.size - 1) {
                Spacer(
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun InfoCountsForMusicEntry(
    entry: MusicEntry,
    user: UserCached?,
    onNavigate: (PanoRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoCounts(
        countPairs = listOfNotNull(
            if (entry.userplaycount != null) {
                "" to entry.userplaycount
            } else {
                null
            },
            stringResource(Res.string.listeners) to entry.listeners,
            stringResource(Res.string.scrobbles) to entry.playcount,
        ),
        avatarUrl = user?.largeImage.takeIf { it?.isNotEmpty() == true },
        avatarName = user?.name,
        onClickFirstItem = if (user != null && (entry.userplaycount ?: 0) > 0 && entry is Track) {
            {
                onNavigate(
                    PanoRoute.TrackHistory(
                        track = entry.copy(wiki = null),
                        user = user
                    )
                )
            }
        } else if (user != null && (entry.userplaycount ?: 0) > 0 && !PlatformStuff.isTv) {
            {
                entry.url
                    ?.replace("/music/", "/user/${user.name}/library/music/")
                    ?.let {
                        PlatformStuff.openInBrowser(it)
                    }
            }
        } else
            null,
        modifier = modifier
    )
}

@Composable
private fun InfoActionsRow(
    entry: MusicEntry,
    appId: String?,
    onNavigate: (PanoRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val isLicenseValid = LocalLicenseValidState.current
    val searchInSource by
    PlatformStuff.mainPrefs.data.collectAsStateWithInitialValue { it.searchInSource && isLicenseValid }

    Row(modifier = modifier.fillMaxWidth()) {
        IconButtonWithTooltip(
            onClick = {
                scope.launch {
                    PlatformStuff.launchSearchIntent(entry, appId.takeIf { searchInSource })
                }
            },
            icon = Icons.Search,
            contentDescription = stringResource(Res.string.search),
        )

        if (!PlatformStuff.isTv) {
            IconButtonWithTooltip(
                onClick = {
                    val text = when (entry) {
                        is Track -> entry.artist.name + " " + entry.name
                        is Album -> entry.artist?.name.orEmpty() + " " + entry.name
                        is Artist -> entry.name
                    }
                    PlatformStuff.copyToClipboard(text)
                },
                icon = Icons.ContentCopy,
                contentDescription = stringResource(Res.string.copy),
            )
        }

        if (entry.url != null && !PlatformStuff.isTv) {
            IconButtonWithTooltip(
                onClick = {
                    PlatformStuff.openInBrowser(entry.url!!)
                },
                icon = Icons.OpenInBrowser,
                contentDescription = stringResource(Res.string.more_info),
            )
        }

        Spacer(
            modifier = Modifier.weight(1f)
        )

        if (entry is Track && entry.duration != null && entry.duration > 0) {
            Text(
                text = Stuff.humanReadableDuration(entry.duration),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
            )
        }
    }
}

@Composable
private fun ColumnScope.InfoTags(
    tags: List<Tag>,
    onTagClick: (Tag) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tags.isEmpty()) {
        return
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        tags.forEach { tag ->
            InputChip(
                selected = false,
                label = {
                    Text(
                        text = tag.name,
                    )
                },
                shapes = InputChipDefaults.shapes(),
                onClick = { onTagClick(tag) }
            )
        }

    }
}

@Composable
private fun TrackListTrack(
    idx: Int,
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListItem(
        onClick = onClick,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.myTransparentCheckableItemColors(),
        modifier = modifier,
        leadingContent = {
            Text(
                text = "${idx + 1}.",
            )
        },
        trailingContent = {
            Text(
                text = track.duration?.let { Stuff.humanReadableDuration(it) } ?: "",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    ) {
        Text(
            text = track.name,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ColumnScope.SimilarTracks(
    entry: Track,
    onHeaderClick: () -> Unit,
    onItemClick: (MusicEntry) -> Unit,
    viewModel: SimilarTracksVM = viewModel { SimilarTracksVM(entry) },
) {
    val similarTracks = viewModel.similarTracks.collectAsLazyPagingItems()
    EntriesRow(
        title = stringResource(Res.string.similar_tracks),
        entries = similarTracks,
        fetchAlbumImageIfMissing = true,
        showArtists = true,
        headerIcon = Icons.MusicNote,
        emptyStringRes = Res.string.not_found,
        placeholderItem = remember {
            getMusicEntryPlaceholderItem(Stuff.TYPE_TRACKS)
        },
        onHeaderClick = onHeaderClick,
        onItemClick = onItemClick,
    )
}

@Composable
private fun ColumnScope.ArtistMisc(
    entry: Artist,
    isAlbumArtist: Boolean,
    onHeaderClick: (type: Int) -> Unit,
    onItemClick: (MusicEntry) -> Unit,
    viewModel: ArtistMiscVM = viewModel(key = "ArtistMiscVM|$isAlbumArtist") { ArtistMiscVM(entry) },
) {
    val artistTopTracks = viewModel.topTracks.collectAsLazyPagingItems()
    val artistTopAlbums = viewModel.topAlbums.collectAsLazyPagingItems()
    val similarArtists = viewModel.similarArtists.collectAsLazyPagingItems()

    EntriesRow(
        title = stringResource(Res.string.top_tracks),
        entries = artistTopTracks,
        fetchAlbumImageIfMissing = true,
        showArtists = false,
        headerIcon = Icons.MusicNote,
        emptyStringRes = Res.string.not_found,
        placeholderItem = remember {
            getMusicEntryPlaceholderItem(Stuff.TYPE_TRACKS)
        },
        onHeaderClick = {
            onHeaderClick(Stuff.TYPE_TRACKS)
        },
        onItemClick = onItemClick,
    )

    EntriesRow(
        title = stringResource(Res.string.top_albums),
        entries = artistTopAlbums,
        fetchAlbumImageIfMissing = false,
        showArtists = false,
        headerIcon = Icons.Album,
        placeholderItem = remember {
            getMusicEntryPlaceholderItem(Stuff.TYPE_ALBUMS)
        },
        emptyStringRes = Res.string.not_found,
        onHeaderClick = {
            onHeaderClick(Stuff.TYPE_ALBUMS)
        },
        onItemClick = onItemClick,
    )

    EntriesRow(
        title = stringResource(Res.string.similar_artists),
        entries = similarArtists,
        fetchAlbumImageIfMissing = false,
        showArtists = true,
        headerIcon = Icons.Mic,
        emptyStringRes = Res.string.not_found,
        placeholderItem = remember {
            getMusicEntryPlaceholderItem(Stuff.TYPE_ARTISTS, showScrobbleCount = false)
        },
        onHeaderClick = {
            onHeaderClick(Stuff.TYPE_ARTISTS)
        },
        onItemClick = onItemClick,
    )
}

@Composable
private fun InfoTrackList(
    tracks: List<Track>,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tracks.isEmpty()) {
        return
    }

    val totalDuration = remember(tracks) { tracks.sumOf { it.duration ?: 0 } }
    val durationsMissing = remember(tracks) { tracks.any { it.duration == null } }
    val durationsString = remember(tracks) {
        totalDuration.takeIf { it > 0 }
            ?.let { Stuff.humanReadableDuration(it) + if (durationsMissing) "+" else "" }
    }

    Column(
        modifier = modifier.padding(horizontal = 24.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 24.dp)
        ) {
            Text(
                text = pluralStringResource(
                    Res.plurals.num_tracks,
                    tracks.size,
                    tracks.size.format()
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            if (durationsString != null)
                Text(
                    text = durationsString,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
        }

        tracks.take(50) // limit to avoid too many non-lazy composables
            .forEachIndexed { i, track ->
                TrackListTrack(
                    idx = i,
                    track = track,
                    onClick = { onTrackClick(track) },
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .requiredHeightIn(min = 48.dp),
                )
            }
    }
}
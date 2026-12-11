package com.arn.scrobble.recents

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.icons.Cake
import com.arn.scrobble.icons.Icons
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.ui.PanoLazyColumn
import com.arn.scrobble.ui.myTransparentCheckableItemColors
import com.arn.scrobble.utils.LocaleUtils.format
import com.arn.scrobble.utils.PanoTimeFormatter
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.first_scrobbled_on
import pano_scrobbler.composeapp.generated.resources.num_scrobbles_noti
import pano_scrobbler.composeapp.generated.resources.time_just_now

@Composable
fun TrackHistoryScreen(
    user: UserCached,
    track: Track,
    onSetTitle: (String) -> Unit,
    onNavigate: (PanoRoute) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScrobblesVM = viewModel { ScrobblesVM(user, track) },
) {
    val listState = rememberLazyListState()
    val tracks = viewModel.tracks.collectAsLazyPagingItems()
    val firstScrobbleTime by viewModel.firstScrobbleTime.collectAsStateWithLifecycle()
    val total by viewModel.total.collectAsStateWithLifecycle()

    LaunchedEffect(total) {
        val title = getPluralString(Res.plurals.num_scrobbles_noti, total ?: 0, (total ?: 0).format())
        onSetTitle(title)
    }

    LaunchedEffect(Unit) {
        viewModel.setScrobblesInput(ScrobblesInput())
    }

    BoxWithConstraints(modifier = modifier) {
        val isLandscape = maxWidth * 0.7f > maxHeight
        val listMaxHeight = maxHeight

        PanoLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            if (firstScrobbleTime != null) {
                item("first_scrobble_time") {
                    ListItem(
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Cake,
                                contentDescription = null,
                            )
                        },
                        colors = ListItemDefaults.myTransparentCheckableItemColors(),
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.first_scrobbled_on,
                                PanoTimeFormatter.relative(
                                    firstScrobbleTime!!,
                                    stringResource(Res.string.time_just_now)
                                )
                            ),
                        )
                    }
                }
            }

            scrobblesListItems(
                tracks = tracks,
                user = user,
                onNavigate = onNavigate,
            )

            scrobblesPlaceholdersAndErrors(tracks = tracks, onNavigate = onNavigate)
        }
    }
}
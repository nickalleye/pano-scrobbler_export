package com.arn.scrobble.recents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.result.ResultEffect
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.arn.scrobble.api.UserCached
import com.arn.scrobble.billing.LocalLicenseValidState
import com.arn.scrobble.charts.TimePeriodType
import com.arn.scrobble.charts.TimePeriodsGenerator
import com.arn.scrobble.charts.getPeriodTypeIcon
import com.arn.scrobble.charts.getPeriodTypePluralRes
import com.arn.scrobble.icons.Icons
import com.arn.scrobble.icons.Today
import com.arn.scrobble.main.PanoPullToRefresh
import com.arn.scrobble.navigation.DatePickerResult
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.navigation.PanoTab
import com.arn.scrobble.navigation.PullToRefreshResult
import com.arn.scrobble.navigation.SubTabClickedResult
import com.arn.scrobble.ui.AutoRefreshEffect
import com.arn.scrobble.ui.PanoDropdownMenu
import com.arn.scrobble.ui.PanoLazyColumn
import com.arn.scrobble.ui.PanoPullToRefreshStateForTab
import com.arn.scrobble.ui.emptyText
import com.arn.scrobble.utils.LocaleUtils.format
import com.arn.scrobble.utils.PanoTimeFormatter
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.Stuff.collectAsStateWithInitialValue
import com.arn.scrobble.utils.Stuff.timeToLocal
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.charts_custom
import pano_scrobbler.composeapp.generated.resources.loved
import pano_scrobbler.composeapp.generated.resources.no_scrobbles
import pano_scrobbler.composeapp.generated.resources.recents
import kotlin.time.Duration.Companion.seconds

@Composable
fun ScrobblesScreen(
    user: UserCached,
    pullToRefreshState: PullToRefreshState,
    onSetRefreshing: (PanoPullToRefreshStateForTab) -> Unit,
    onNavigate: (PanoRoute) -> Unit,
    onTitleChange: (String) -> Unit,
    selectSubTabId: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScrobblesVM = viewModel(key = user.key<ScrobblesVM>()) { ScrobblesVM(user, null) },
) {
    val listState = rememberLazyListState()
    var selectedType by rememberSaveable { mutableStateOf(PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES) }
    var timeJumpMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var timeJumpMenuShown by rememberSaveable { mutableStateOf(false) }
    var scrollToTopOnLoad by rememberSaveable { mutableStateOf(true) }
    val tracks = viewModel.tracks.collectAsLazyPagingItems()
    val firstPageLoadedTime by viewModel.firstPageLoadedTime.collectAsStateWithLifecycle()
    val total by viewModel.total.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(user, selectedType, timeJumpMillis, total) {
        when (selectedType) {
            PanoTab.Scrobbles.ScrobblesSubTabType.LOVED -> {
                viewModel.setScrobblesInput(ScrobblesInput(loadLoved = true))
                onTitleChange(
                    getString(Res.string.loved) +
                            (total?.let { ": ${it.format()}" } ?: "")
                )
                selectSubTabId(selectedType.ordinal)
            }

            PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES -> {
                viewModel.setScrobblesInput(ScrobblesInput(timeJumpMillis = timeJumpMillis))
                onTitleChange(
                    timeJumpMillis?.let(PanoTimeFormatter::day)
                        ?: getString(Res.string.recents)
                )
                selectSubTabId(selectedType.ordinal)
            }

            else -> Unit
        }
    }

    LifecycleResumeEffect(tracks.loadState) {
        onSetRefreshing(
            if (tracks.loadState.refresh is LoadState.Loading)
                PanoPullToRefreshStateForTab.Refreshing
            else
                PanoPullToRefreshStateForTab.NotRefreshing
        )

        if (tracks.loadState.isIdle && scrollToTopOnLoad) {
            scrollToTopOnLoad = false
            scope.launch { listState.animateScrollToItem(0) }
        }

        onPauseOrDispose { onSetRefreshing(PanoPullToRefreshStateForTab.Disabled) }
    }

    ResultEffect<PullToRefreshResult> {
        if (it.tab == PanoTab.Scrobbles || it.tab == PanoTab.ScrobblesNoSubtabs) {
            if (tracks.loadState.refresh !is LoadState.Loading) tracks.refresh()
        }
    }

    AutoRefreshEffect(
        firstPageLoadedTime = firstPageLoadedTime,
        interval = Stuff.RECENTS_REFRESH_INTERVAL_S.seconds,
        doRefresh = {
            if (selectedType == PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES &&
                listState.firstVisibleItemIndex < 4
            ) {
                tracks.refresh()
                true
            } else {
                false
            }
        },
        lazyPagingItems = tracks,
    )

    ResultEffect<SubTabClickedResult> { result ->
        when (result.id) {
            PanoTab.Scrobbles.ScrobblesSubTabType.REFRESH.ordinal -> {
                if (tracks.loadState.refresh !is LoadState.Loading) {
                    tracks.refresh()
                    scrollToTopOnLoad = true
                }
            }

            PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES.ordinal -> {
                if (selectedType != PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES) {
                    timeJumpMillis = null
                    selectedType = PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES
                    scrollToTopOnLoad = true
                } else {
                    timeJumpMenuShown = true
                }
            }

            PanoTab.Scrobbles.ScrobblesSubTabType.LOVED.ordinal -> {
                selectedType = PanoTab.Scrobbles.ScrobblesSubTabType.LOVED
                timeJumpMillis = null
                scrollToTopOnLoad = true
            }

            PanoTab.Scrobbles.ScrobblesSubTabType.RANDOM.ordinal -> onNavigate(PanoRoute.Random(user))
        }
    }

    ResultEffect<DatePickerResult> { result ->
        selectedType = PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES
        timeJumpMillis = result.timeUtc.timeToLocal().plus((24 * 60 * 60 - 1) * 1000)
        scrollToTopOnLoad = true
    }

    PanoPullToRefresh(
        isRefreshing = tracks.loadState.refresh is LoadState.Loading,
        state = pullToRefreshState,
    ) {
        if (timeJumpMenuShown) {
            Box(
                modifier = Modifier.align { size, space, direction ->
                    val factor = if (direction == LayoutDirection.Ltr) 1 else 3
                    IntOffset(space.width * factor / 4, 0)
                }
            ) {
                TimeJumpMenu(
                    timeJumpMillis = timeJumpMillis,
                    registeredTime = user.registeredTime,
                    onNavigate = onNavigate,
                    onDismiss = { timeJumpMenuShown = false },
                    onTimeJumpSelected = {
                        selectedType = PanoTab.Scrobbles.ScrobblesSubTabType.SCROBBLES
                        timeJumpMillis = it
                        scrollToTopOnLoad = true
                    },
                )
            }
        }

        PanoLazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            if (tracks.loadState.refresh is LoadState.NotLoading && tracks.itemCount == 0) {
                emptyText { stringResource(Res.string.no_scrobbles) }
            }
            scrobblesListItems(tracks = tracks, user = user, onNavigate = onNavigate)
            scrobblesPlaceholdersAndErrors(tracks = tracks, onNavigate = onNavigate)
        }
    }
}

@Composable
private fun TimeJumpMenu(
    timeJumpMillis: Long?,
    registeredTime: Long,
    onDismiss: () -> Unit,
    onTimeJumpSelected: (Long?) -> Unit,
    onNavigate: (PanoRoute) -> Unit,
) {
    val firstDayOfWeek by PlatformStuff.mainPrefs.data.collectAsStateWithInitialValue { it.firstDayOfWeek }
    val timeJumpEntries = remember(registeredTime, timeJumpMillis) {
        TimePeriodsGenerator(
            registeredTime,
            timeJumpMillis ?: System.currentTimeMillis(),
            firstDayOfWeek
        ).recentsTimeJumps
    }

    PanoDropdownMenu(expanded = true, onDismissRequest = onDismiss) {
        item(
            enabled = timeJumpMillis != null,
            onClick = {
                onTimeJumpSelected(null)
                onDismiss()
            },
            leadingIcon = { Icon(Icons.Today, contentDescription = null) },
            text = { Text(text = stringResource(Res.string.recents)) }
        )

        val minWidth = 112.dp / 2 - DividerDefaults.Thickness
        timeJumpEntries.forEach { entry ->
            custom {
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DropdownMenuItem(
                        enabled = entry.minus1 != null,
                        shape = MenuDefaults.middleItemShape,
                        onClick = {
                            onTimeJumpSelected(entry.minus1)
                            onDismiss()
                        },
                        text = {
                            Text(
                                pluralStringResource(
                                    getPeriodTypePluralRes(entry.type),
                                    -1,
                                    "-1"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )

                    VerticalDivider()

                    DropdownMenuItem(
                        enabled = entry.plus1 != null,
                        shape = MenuDefaults.middleItemShape,
                        onClick = {
                            onTimeJumpSelected(entry.plus1)
                            onDismiss()
                        },
                        text = {
                            Text(
                                pluralStringResource(
                                    getPeriodTypePluralRes(entry.type),
                                    1,
                                    "+1"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(
            onClick = {
                onNavigate(
                    PanoRoute.Modal.DatePicker(
                        selectedDate = timeJumpMillis,
                        allowedRange = registeredTime to System.currentTimeMillis(),
                        weeksOnly = false,
                    )
                )
                onDismiss()
            },
            leadingIcon = { Icon(getPeriodTypeIcon(TimePeriodType.CUSTOM), contentDescription = null) },
            text = { Text(text = stringResource(Res.string.charts_custom)) }
        )
    }
}

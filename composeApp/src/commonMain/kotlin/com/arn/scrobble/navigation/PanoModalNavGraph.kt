package com.arn.scrobble.navigation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.result.LocalResultEventBus
import com.arn.scrobble.charts.ChartsLegendDialog
import com.arn.scrobble.charts.DateDialog
import com.arn.scrobble.charts.DateRangeDialog
import com.arn.scrobble.charts.HiddenTagsDialog
import com.arn.scrobble.charts.TimeDialog
import com.arn.scrobble.info.MusicEntryInfoDialog
import com.arn.scrobble.info.TagInfoDialog
import com.arn.scrobble.onboarding.ShowLinkDialog
import com.arn.scrobble.pref.ProxyPrefDialog
import com.arn.scrobble.ui.navModal
import com.arn.scrobble.ui.verticalOverscanPadding
import com.arn.scrobble.updates.ChangelogDialog
import com.arn.scrobble.updates.UpdateAvailableDialog
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res

fun EntryProviderScope<PanoRoute>.panoModalNavGraph(
    onSetTitle: (PanoRoute, String) -> Unit,
    navigate: (PanoRoute) -> Unit,
    goBack: () -> Unit,
    onExpandModal: (PanoRoute.Modal.CanExpand) -> Unit,
) {
    modalEntry<PanoRoute.Modal.Changelog> { route ->
        ChangelogDialog(
            text = route.text,
            modifier = Modifier.navModal()
        )
    }

    modalEntry<PanoRoute.Modal.ChartsLegend> {
        ChartsLegendDialog(
            modifier = Modifier.navModal()
        )
    }

    modalEntry<PanoRoute.Modal.UpdateAvailable> { route ->
        UpdateAvailableDialog(
            updateAction = route.updateAction,
            modifier = Modifier.navModal()
        )
    }

    modalEntry<PanoRoute.Modal.HiddenTags> {
        HiddenTagsDialog(
            modifier = Modifier.navModal()
        )
    }

    modalEntry<PanoRoute.Modal.MusicEntryInfo> { route ->
        val scrollState = rememberScrollState()
        MusicEntryInfoDialog(
            musicEntry = route.artist ?: route.album ?: route.track!!,
            appId = route.appId,
            user = route.user,
            onNavigate = navigate,
            scrollState = scrollState,
            onExpand = { onExpandModal(route) },
            modifier = Modifier.navModal(scrollState, expanded = route.isExpanded, sides = false)
        )
    }

    modalEntry<PanoRoute.Modal.TagInfo> { route ->
        if (route.isExpanded)
            onSetTitle(route, route.tag.name)

        val scrollState = rememberScrollState()
        TagInfoDialog(
            tag = route.tag,
            isExpanded = route.isExpanded,
            onExpand = { onExpandModal(route) },
            scrollState = scrollState,
            modifier = Modifier.navModal(scrollState, expanded = route.isExpanded)
        )
    }

    modalEntry<PanoRoute.Modal.ShowLink> { route ->
        ShowLinkDialog(
            url = route.url,
            modifier = Modifier.navModal(),
        )
    }

    modalEntry<PanoRoute.Modal.ProxyPref> {
        ProxyPrefDialog(
            modifier = Modifier.navModal(),
        )
    }

    entry<PanoRoute.Modal.TimePicker>(
        metadata = BottomSheetSceneStrategy.bottomSheetNoGestures()
    ) { route ->
        val resultBus = LocalResultEventBus.current

        TimeDialog(
            h = route.initialHour,
            m = route.initialMinute,
            onTimeSelected = {
                resultBus.sendResult(it)
                goBack()
            },
            modifier = Modifier
                .fillMaxWidth()
        )
    }

    entry<PanoRoute.Modal.DateRangePicker>(
        metadata = BottomSheetSceneStrategy.bottomSheetNoGestures()
    ) { route ->
        val resultBus = LocalResultEventBus.current

        DateRangeDialog(
            selectedDateRange = route.selectedDateRange,
            allowedRange = route.allowedRange,
            onDateRangeSelected = {
                resultBus.sendResult(it)
                goBack()
            },
            modifier = Modifier
                .fillMaxWidth()
        )
    }

    entry<PanoRoute.Modal.DatePicker>(
        metadata = BottomSheetSceneStrategy.bottomSheetNoGestures()
    ) { route ->
        val resultBus = LocalResultEventBus.current

        DateDialog(
            selectedDate = route.selectedDate,
            allowedRange = route.allowedRange,
            weeksOnly = route.weeksOnly,
            onDateSelected = {
                resultBus.sendResult(it)
                goBack()
            },
            modifier = Modifier
                .fillMaxWidth()
        )
    }
}

inline fun <reified K : PanoRoute.Modal> EntryProviderScope<PanoRoute>.modalEntry(
    noinline content: @Composable (K) -> Unit,
) {
    entry<K>(
        metadata = { route ->
            if (route.isModal()) {
                BottomSheetSceneStrategy.bottomSheet()
            } else {
                emptyMap()
            }
        },
        clazzContentKey = { route ->
            if (route is PanoRoute.Modal.CanExpand) {
                route.copyExpanded().toString()
            } else {
                route.toString()
            }
        },
        content = content
    )
}

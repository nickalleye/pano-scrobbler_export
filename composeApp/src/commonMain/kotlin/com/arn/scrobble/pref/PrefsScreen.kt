package com.arn.scrobble.pref

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arn.scrobble.icons.Icons
import com.arn.scrobble.icons.Info
import com.arn.scrobble.icons.MoreHoriz
import com.arn.scrobble.icons.MusicNote
import com.arn.scrobble.navigation.PanoRoute
import com.arn.scrobble.ui.PanoLazyColumn
import com.arn.scrobble.ui.SimpleHeaderItem
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.export_scrobbles
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_desc
import pano_scrobbler.composeapp.generated.resources.faq
import pano_scrobbler.composeapp.generated.resources.pref_about
import pano_scrobbler.composeapp.generated.resources.pref_oss_credits
import pano_scrobbler.composeapp.generated.resources.pref_privacy_policy
import pano_scrobbler.composeapp.generated.resources.pref_themes

@Composable
fun PrefsScreen(
    onNavigate: (PanoRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    PanoLazyColumn(modifier = modifier) {
        item {
            SimpleHeaderItem(
                text = stringResource(Res.string.export_scrobbles),
                icon = Icons.MusicNote,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            ListItem(
                modifier = Modifier.clickable { onNavigate(PanoRoute.ExportScrobbles) },
                headlineContent = { Text(stringResource(Res.string.export_scrobbles)) },
                supportingContent = { Text(stringResource(Res.string.export_scrobbles_desc)) },
            )
        }

        item {
            SimpleHeaderItem(
                text = stringResource(Res.string.pref_themes),
                icon = Icons.MoreHoriz,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            ListItem(
                modifier = Modifier.clickable { onNavigate(PanoRoute.ThemeChooser) },
                headlineContent = { Text(stringResource(Res.string.pref_themes)) },
            )
        }

        item {
            SimpleHeaderItem(
                text = stringResource(Res.string.pref_about),
                icon = Icons.Info,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            ListItem(
                modifier = Modifier.clickable { onNavigate(PanoRoute.Help()) },
                headlineContent = { Text(stringResource(Res.string.faq)) },
            )
        }
        item {
            ListItem(
                modifier = Modifier.clickable { onNavigate(PanoRoute.PrivacyPolicy) },
                headlineContent = { Text(stringResource(Res.string.pref_privacy_policy)) },
            )
        }
        item {
            ListItem(
                modifier = Modifier.clickable { onNavigate(PanoRoute.OssCredits) },
                headlineContent = { Text(stringResource(Res.string.pref_oss_credits)) },
            )
        }
    }
}

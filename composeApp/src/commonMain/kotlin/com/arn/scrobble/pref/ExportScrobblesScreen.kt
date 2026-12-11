package com.arn.scrobble.pref

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arn.scrobble.ui.ErrorText
import com.arn.scrobble.ui.FilePicker
import com.arn.scrobble.ui.FilePickerMode
import com.arn.scrobble.ui.FileType
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.redactedMessage
import org.jetbrains.compose.resources.stringResource
import pano_scrobbler.composeapp.generated.resources.Res
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_action
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_desc
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_file_name
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_loading
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_progress
import pano_scrobbler.composeapp.generated.resources.export_scrobbles_writing

@Composable
fun ExportScrobblesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExportScrobblesVM = viewModel { ExportScrobblesVM() },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filePickerShown by remember { mutableStateOf(false) }
    val exportFileName =
        stringResource(Res.string.export_scrobbles_file_name, Stuff.getFileNameDateSuffix())

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(Res.string.export_scrobbles_desc),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(16.dp))

        when (val exportState = state) {
            ScrobblesExportState.Idle -> {
                Button(onClick = { filePickerShown = true }) {
                    Text(stringResource(Res.string.export_scrobbles_action))
                }
            }

            is ScrobblesExportState.Loading -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (exportState.page != null && exportState.totalPages != null)
                        stringResource(
                            Res.string.export_scrobbles_progress,
                            exportState.page,
                            exportState.totalPages,
                            exportState.tracksLoaded,
                        )
                    else
                        stringResource(Res.string.export_scrobbles_loading)
                )
            }

            is ScrobblesExportState.Writing -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(
                        Res.string.export_scrobbles_writing,
                        exportState.tracksLoaded,
                    )
                )
            }

            is ScrobblesExportState.Failure -> {
                ErrorText(errorText = exportState.error.redactedMessage)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { filePickerShown = true }) {
                    Text(stringResource(Res.string.export_scrobbles_action))
                }
            }

            ScrobblesExportState.Success -> Unit
        }
    }

    FilePicker(
        show = filePickerShown,
        mode = FilePickerMode.Save(exportFileName),
        type = FileType.JSON,
        onDismiss = { filePickerShown = false },
    ) {
        filePickerShown = false
        viewModel.exportToFile(it)
    }

    LaunchedEffect(state) {
        if (state == ScrobblesExportState.Success)
            onBack()
    }
}

package com.arn.scrobble.pref

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.arn.scrobble.api.Scrobblable
import com.arn.scrobble.api.Scrobblables
import com.arn.scrobble.api.lastfm.PageResult
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.utils.PlatformFile
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException

sealed interface ScrobblesExportState {
    data object Idle : ScrobblesExportState
    data class Loading(
        val page: Int?,
        val totalPages: Int?,
        val tracksLoaded: Int,
    ) : ScrobblesExportState

    data class Writing(val tracksLoaded: Int) : ScrobblesExportState
    data class Failure(val error: Throwable) : ScrobblesExportState
    data object Success : ScrobblesExportState
}

class ExportScrobblesVM : ViewModel() {
    private val _state = MutableStateFlow<ScrobblesExportState>(ScrobblesExportState.Idle)
    val state = _state.asStateFlow()

    private val json = Json {
        explicitNulls = false
        encodeDefaults = true
    }

    fun exportToFile(platformFile: PlatformFile) {
        if (_state.value is ScrobblesExportState.Loading ||
            _state.value is ScrobblesExportState.Writing
        ) return

        _state.value = ScrobblesExportState.Loading(null, null, 0)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val scrobblable = Scrobblables.current
                    ?: throw IOException("Not logged in")
                PlatformStuff.cacheDir.mkdirs()
                val tempFile = File.createTempFile(
                    "scrobbles_export_",
                    ".json",
                    PlatformStuff.cacheDir,
                )
                try {
                    var tracksLoaded = 0
                    tempFile.outputStream().buffered().use { output ->
                        output.write("[\n".encodeToByteArray())
                        var isFirstTrack = true
                        fetchRecentScrobbles(
                            scrobblable = scrobblable,
                            onProgress = { page, totalPages, loaded ->
                                _state.value =
                                    ScrobblesExportState.Loading(page, totalPages, loaded)
                            },
                            onPage = { tracks ->
                                tracks.forEach { track ->
                                    if (!isFirstTrack)
                                        output.write(",\n".encodeToByteArray())
                                    output.write(
                                        json.encodeToString(Track.serializer(), track)
                                            .encodeToByteArray()
                                    )
                                    isFirstTrack = false
                                    tracksLoaded++
                                }
                            },
                        )
                        if (!isFirstTrack)
                            output.write('\n'.code)
                        output.write(']'.code)
                    }

                    _state.value = ScrobblesExportState.Writing(tracksLoaded)
                    var outputOpened = false
                    platformFile.overwrite { output ->
                        outputOpened = true
                        tempFile.inputStream().buffered().use { input ->
                            input.copyTo(output)
                        }
                    }
                    if (!outputOpened)
                        throw IOException("Could not open the selected file for writing")
                } finally {
                    if (tempFile.exists() && !tempFile.delete())
                        Logger.w { "Could not delete temporary scrobble export file" }
                }

                _state.value = ScrobblesExportState.Success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e(e) { "Scrobble export failed" }
                _state.value = ScrobblesExportState.Failure(e)
            }
        }
    }
}

internal suspend fun fetchRecentScrobbles(
    fetchPage: suspend (Int) -> Result<PageResult<Track>>,
    onPage: (List<Track>) -> Unit,
    onProgress: (page: Int, totalPages: Int, tracksLoaded: Int) -> Unit = { _, _, _ -> },
): Int {
    var tracksLoaded = 0
    var expectedPages = 1
    var page = 1

    while (page <= expectedPages) {
        val pageResult = fetchPage(page).getOrThrow()

        if (pageResult.attr.page != page)
            throw IOException("Received page ${pageResult.attr.page} while requesting page $page")

        if (page == 1) {
            expectedPages = maxOf(1, pageResult.attr.totalPages)
        } else if (pageResult.attr.totalPages < expectedPages) {
            throw IOException("The scrobble page count changed during export")
        } else {
            expectedPages = pageResult.attr.totalPages
        }

        val tracks = pageResult.entries.filterNot { it.isNowPlaying }
        onPage(tracks)
        tracksLoaded += tracks.size
        onProgress(page, expectedPages, tracksLoaded)

        if (page < expectedPages && pageResult.entries.isEmpty())
            throw IOException("Received an empty page before the end of the scrobble history")

        page++
    }

    return tracksLoaded
}

private suspend fun fetchRecentScrobbles(
    scrobblable: Scrobblable,
    onPage: (List<Track>) -> Unit,
    onProgress: (page: Int, totalPages: Int, tracksLoaded: Int) -> Unit,
): Int =
    fetchRecentScrobbles(
        fetchPage = { page ->
            scrobblable.getRecents(
                page = page,
                cached = false,
                includeNowPlaying = false,
                limit = Stuff.DEFAULT_PAGE_SIZE,
            )
        },
        onPage = onPage,
        onProgress = onProgress,
    )

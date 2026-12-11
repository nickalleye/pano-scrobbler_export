package com.arn.scrobble.pref

import com.arn.scrobble.api.lastfm.Artist
import com.arn.scrobble.api.lastfm.PageAttr
import com.arn.scrobble.api.lastfm.PageResult
import com.arn.scrobble.api.lastfm.Track
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ExportScrobblesTest {
    @Test
    fun fetchesPagesInOrderAndExcludesNowPlaying() = runBlocking {
        val requestedPages = mutableListOf<Int>()
        val tracks = mutableListOf<Track>()
        val count = fetchRecentScrobbles(
            fetchPage = { page ->
                requestedPages += page
                Result.success(
                    PageResult(
                        attr = PageAttr(page, 2, 2),
                        entries = when (page) {
                            1 -> listOf(track("first"), track("now playing", isNowPlaying = true))
                            else -> listOf(track("second"))
                        },
                    )
                )
            },
            onPage = { tracks += it },
        )

        assertEquals(listOf(1, 2), requestedPages)
        assertEquals(2, count)
        assertEquals(listOf("first", "second"), tracks.map { it.name })
    }

    @Test
    fun propagatesPageFailureInsteadOfReturningPartialHistory() = runBlocking {
        val requestedPages = mutableListOf<Int>()

        val error = assertFailsWith<IOException> {
            fetchRecentScrobbles(
                fetchPage = { page ->
                    requestedPages += page
                    if (page == 1) {
                        Result.success(
                            PageResult(
                                attr = PageAttr(1, 2, 2),
                                entries = listOf(track("first")),
                            )
                        )
                    } else {
                        Result.failure(IOException("network failed"))
                    }
                },
                onPage = {},
            )
        }

        assertEquals("network failed", error.message)
        assertEquals(listOf(1, 2), requestedPages)
    }

    private fun track(name: String, isNowPlaying: Boolean = false) =
        Track(name = name, album = null, artist = Artist(name = "artist"), isNowPlaying = isNowPlaying)
}

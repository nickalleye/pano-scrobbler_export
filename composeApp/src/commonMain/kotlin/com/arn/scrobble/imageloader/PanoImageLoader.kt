package com.arn.scrobble.imageloader

import coil3.ComponentRegistry
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import coil3.size.Precision
import com.arn.scrobble.api.Requesters
import com.arn.scrobble.utils.PlatformStuff
import java.io.File

object PanoImageLoader {
    private var inited = false
    const val CACHE_DIR_NAME = "coil"

    fun newImageLoader(
        context: PlatformContext,
    ): ImageLoader {
        inited = true
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    // Set the max size to 25% of the app's available memory.
                    .maxSizePercent(context, percent = 0.25)
                    .build()
            }
            .components {
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { Requesters.baseKtorClient },
                        concurrentRequestStrategy = { DeDupeConcurrentRequestStrategy() }
                    )
                )
                additionalComponents()
            }
            // Show a short crossfade when loading images asynchronously.
            .crossfade(true)
            .precision(Precision.INEXACT)
            .additionalOptions()
            .diskCache {
                DiskCache.Builder()
                    .directory(File(PlatformStuff.cacheDir, CACHE_DIR_NAME))
                    .maxSizeBytes(50 * 1024 * 1024) // 50MB
                    .build()
            }
            .build()
    }

    fun invalidate() {
        if (inited) {
            SingletonImageLoader.setUnsafe { newImageLoader(it) }
        }
    }
}

expect fun ComponentRegistry.Builder.additionalComponents(): ComponentRegistry.Builder

expect fun ImageLoader.Builder.additionalOptions(): ImageLoader.Builder
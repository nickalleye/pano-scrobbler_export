package com.arn.scrobble.utils

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object PanoTrayUtils {
    data class TrayData(
        val tooltip: String,
        val menuItemIds: List<String>,
        val menuItemTexts: List<String>,
    )

    private val _onTrayMenuItemClicked =
        MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 1)
    val onTrayMenuItemClicked = _onTrayMenuItemClicked.asSharedFlow()

    fun onTrayMenuItemClickedFn(id: String) {
        _onTrayMenuItemClicked.tryEmit(id)
    }

    enum class ItemId {
        Open,
        Settings,
        Update,
        Exit
    }
}
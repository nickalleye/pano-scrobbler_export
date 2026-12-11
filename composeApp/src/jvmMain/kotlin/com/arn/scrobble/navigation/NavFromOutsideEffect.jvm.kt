package com.arn.scrobble.navigation

import androidx.compose.runtime.Composable

@Composable
actual fun NavFromOutsideEffect(
    onNavigate: (PanoRoute) -> Unit,
    isAndroidDialogActivity: Boolean,
) = Unit

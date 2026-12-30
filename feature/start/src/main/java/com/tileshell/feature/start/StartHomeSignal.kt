package com.tileshell.feature.start

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Counts "take me home" requests (the dock's Start button, the Home key). Each
 * Start page keeps its own scroll position, so the pages watch this to go back
 * to the top; the pager is moved by [StartViewModel.homeRequests].
 */
internal object StartHomeSignal {
    var count by mutableIntStateOf(0)
}

@Composable
internal fun ScrollPagesToTopOnHome(pages: List<ScrollState>) {
    // Only requests made after this was first shown count.
    val atStart = remember { StartHomeSignal.count }
    LaunchedEffect(StartHomeSignal.count) {
        if (StartHomeSignal.count == atStart) return@LaunchedEffect
        // The first page is the one being shown, so it scrolls; the others just reset.
        pages.drop(1).forEach { it.scrollTo(0) }
        pages.firstOrNull()?.animateScrollTo(0)
    }
}

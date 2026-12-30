package com.tileshell.core.design

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/** Room the dock takes at the bottom when it is always showing: lists scroll clear of it. */
val LocalDockInset = compositionLocalOf { 0.dp }

package com.sovereign.safari

import java.util.UUID

/**
 * Represents a single browser tab and its state.
 */
data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "https://www.google.com",
    val title: String = "New Tab",
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val progress: Int = 0,
    val isDesktopMode: Boolean = false
)

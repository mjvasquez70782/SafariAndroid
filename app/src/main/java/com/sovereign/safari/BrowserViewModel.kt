package com.sovereign.safari

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sovereign.safari.data.local.HistoryEntry
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.net.URLEncoder

private const val TAG = "SafariBrowser"

class BrowserViewModel : ViewModel() {
    private val database = SafariApplication.database
    private val preferences = SafariApplication.preferences

    private val _tabs = MutableStateFlow<List<BrowserTab>>(listOf(BrowserTab()))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _selectedTabId = MutableStateFlow(_tabs.value[0].id)
    val selectedTabId: StateFlow<String> = _selectedTabId.asStateFlow()

    val currentTab: StateFlow<BrowserTab?> = combine(tabs, selectedTabId) { tabs, id ->
        tabs.find { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.Lazily, _tabs.value[0])

    private val _navigationEvents = MutableSharedFlow<NavigationEvent>(extraBufferCapacity = 1)
    val navigationEvents: SharedFlow<NavigationEvent> = _navigationEvents.asSharedFlow()

    // History and Bookmarks
    val history = database.browserDao().getAllHistory().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val bookmarks = database.browserDao().getAllBookmarks().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Settings
    val homepage = preferences.homepage.stateIn(viewModelScope, SharingStarted.Lazily, "https://www.google.com")
    val searchEngine = preferences.searchEngine.stateIn(viewModelScope, SharingStarted.Lazily, "Google")

    private val _isLocationPermissionGranted = MutableStateFlow(false)
    val isLocationPermissionGranted: StateFlow<Boolean> = _isLocationPermissionGranted.asStateFlow()

    fun setLocationPermissionGranted(granted: Boolean) {
        _isLocationPermissionGranted.value = granted
    }

    fun createNewTab(url: String? = null) {
        val newTab = BrowserTab(url = url ?: homepage.value)
        _tabs.value = _tabs.value + newTab
        _selectedTabId.value = newTab.id
        Log.d(TAG, "ViewModel: Created new tab ${newTab.id}")
    }

    fun selectTab(id: String) {
        if (_tabs.value.any { it.id == id }) {
            _selectedTabId.value = id
        }
    }

    fun closeTab(id: String) {
        val currentTabs = _tabs.value
        if (currentTabs.size <= 1) {
            val newTab = BrowserTab(url = homepage.value)
            _tabs.value = listOf(newTab)
            _selectedTabId.value = newTab.id
            return
        }

        val index = currentTabs.indexOfFirst { it.id == id }
        val newList = currentTabs.filter { it.id != id }
        _tabs.value = newList
        
        if (_selectedTabId.value == id) {
            val nextTab = if (index < newList.size) newList[index] else newList.last()
            _selectedTabId.value = nextTab.id
        }
    }

    fun toggleDesktopMode() {
        val tabId = selectedTabId.value
        updateTab(tabId) { it.copy(isDesktopMode = !it.isDesktopMode) }
        _navigationEvents.tryEmit(NavigationEvent(tabId, NavigationAction.Reload))
    }

    fun navigateTo(input: String) {
        if (input.isBlank()) return

        val url = when {
            // Support common non-http schemes
            input.startsWith("intent://") || 
            input.startsWith("geo:") || 
            input.startsWith("tel:") || 
            input.startsWith("mailto:") -> input
            
            isValidUrl(input) -> {
                if (!input.contains("://")) "https://$input" else input
            }
            else -> {
                // Heuristic: If it has numbers and spaces, it's likely an address search
                val isAddress = input.any { it.isDigit() } && input.contains(" ")
                val baseUrl = if (isAddress) {
                    "https://www.google.com/maps/search/"
                } else {
                    when (searchEngine.value) {
                        "DuckDuckGo" -> "https://duckduckgo.com/?q="
                        "Bing" -> "https://www.bing.com/search?q="
                        "Yahoo" -> "https://search.yahoo.com/search?p="
                        else -> "https://www.google.com/search?q="
                    }
                }
                "$baseUrl${URLEncoder.encode(input, "UTF-8")}"
            }
        }
        
        _navigationEvents.tryEmit(NavigationEvent(selectedTabId.value, NavigationAction.LoadUrl(url)))
    }

    private fun isValidUrl(input: String): Boolean {
        val cleanInput = input.trim().lowercase()
        return (cleanInput.contains(".") && !cleanInput.contains(" ")) || cleanInput.startsWith("localhost")
    }

    fun goBack() { _navigationEvents.tryEmit(NavigationEvent(selectedTabId.value, NavigationAction.GoBack)) }
    fun goForward() { _navigationEvents.tryEmit(NavigationEvent(selectedTabId.value, NavigationAction.GoForward)) }
    fun reload() { _navigationEvents.tryEmit(NavigationEvent(selectedTabId.value, NavigationAction.Reload)) }

    fun onPageStarted(tabId: String, url: String) {
        updateTab(tabId) { it.copy(url = url, isLoading = true, title = "Loading...") }
    }

    fun onPageFinished(tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
        val finalTitle = title?.takeIf { it.isNotBlank() } ?: Uri.parse(url).host ?: url
        updateTab(tabId) { 
            it.copy(
                url = url, 
                title = finalTitle, 
                isLoading = false, 
                canGoBack = canGoBack, 
                canGoForward = canGoForward,
                progress = 100
            ) 
        }

        viewModelScope.launch {
            if (!url.contains("google.com/sorry") && url.startsWith("http")) {
                database.browserDao().insertHistory(HistoryEntry(url = url, title = finalTitle))
            }
        }
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        updateTab(tabId) { it.copy(progress = progress) }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.value = _tabs.value.map {
            if (it.id == tabId) transform(it) else it
        }
    }

    fun updateSearchEngine(engine: String) {
        viewModelScope.launch { preferences.updateSearchEngine(engine) }
    }
}

data class NavigationEvent(val tabId: String, val action: NavigationAction)

sealed class NavigationAction {
    data class LoadUrl(val url: String) : NavigationAction()
    object GoBack : NavigationAction()
    object GoForward : NavigationAction()
    object Reload : NavigationAction()
}

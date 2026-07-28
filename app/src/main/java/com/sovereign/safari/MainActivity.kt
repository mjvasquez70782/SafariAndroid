package com.sovereign.safari

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.wpewebkit.wpeview.*
import com.sovereign.safari.ui.components.MenuAction
import com.sovereign.safari.ui.components.SafariMenu
import com.sovereign.safari.ui.settings.SettingsScreen
import com.sovereign.safari.ui.tabs.TabSwitcherScreen
import kotlinx.coroutines.flow.collectLatest

private const val TAG = "SafariBrowser"

class MainActivity : ComponentActivity(), LocationListener {
    private val viewModel: BrowserViewModel by viewModels()
    private val viewCache = mutableMapOf<String, WPEView>()
    
    private var locationManager: LocationManager? = null
    private var lastLocation = mutableStateOf<Location?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        setContent {
            val context = LocalContext.current
            
            val locationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                val granted = permissions.values.all { it }
                viewModel.setLocationPermissionGranted(granted)
                if (granted) startLocationUpdates()
            }

            LaunchedEffect(Unit) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    locationPermissionLauncher.launch(arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ))
                } else {
                    viewModel.setLocationPermissionGranted(true)
                    startLocationUpdates()
                }
            }

            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showSettings by remember { mutableStateOf(false) }
                    var showTabSwitcher by remember { mutableStateOf(false) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        BrowserMainScreen(
                            viewModel = viewModel,
                            viewCache = viewCache,
                            lastLocation = lastLocation.value,
                            onOpenSettings = { showSettings = true },
                            onOpenTabs = { showTabSwitcher = true }
                        )

                        if (showTabSwitcher) {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                TabSwitcherScreen(
                                    viewModel = viewModel,
                                    onClose = { showTabSwitcher = false }
                                )
                            }
                            BackHandler { showTabSwitcher = false }
                        }

                        if (showSettings) {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { showSettings = false }
                                )
                            }
                            BackHandler { showSettings = false }
                        }
                    }
                }
            }
        }
    }

    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        try {
            locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000L, 10f, this)
            locationManager?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 10f, this)
            val lastKnown = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER) 
                ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (lastKnown != null) lastLocation.value = lastKnown
        } catch (e: Exception) { Log.e(TAG, "Location Error", e) }
    }

    override fun onLocationChanged(location: Location) {
        lastLocation.value = location
    }

    override fun onDestroy() {
        super.onDestroy()
        locationManager?.removeUpdates(this)
        viewCache.values.forEach { it.destroy() }
        viewCache.clear()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMainScreen(
    viewModel: BrowserViewModel,
    viewCache: MutableMap<String, WPEView>,
    lastLocation: Location?,
    onOpenSettings: () -> Unit,
    onOpenTabs: () -> Unit
) {
    val currentTab by viewModel.currentTab.collectAsState()
    val tabs by viewModel.tabs.collectAsState()
    var showMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            currentTab?.let { tab ->
                BrowserTopBar(
                    url = tab.url,
                    title = tab.title,
                    onNavigate = { viewModel.navigateTo(it) },
                    onRefresh = { viewModel.reload() }
                )
            }
        },
        bottomBar = {
            currentTab?.let { tab ->
                BrowserBottomBar(
                    canGoBack = tab.canGoBack,
                    canGoForward = tab.canGoForward,
                    tabCount = tabs.size,
                    onBack = { viewModel.goBack() },
                    onForward = { viewModel.goForward() },
                    onShowMenu = { showMenu = true },
                    onShowTabs = onOpenTabs
                )
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            currentTab?.let { tab ->
                key(tab.id) {
                    BrowserTabContent(tab.id, tab.isDesktopMode, lastLocation, viewModel, viewCache)
                }
                
                if (tab.isLoading) {
                    LinearProgressIndicator(
                        progress = { tab.progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (showMenu) {
            SafariMenu(
                onDismiss = { showMenu = false },
                onAction = { action ->
                    showMenu = false
                    when (action) {
                        is MenuAction.Settings -> onOpenSettings()
                        is MenuAction.Reload -> viewModel.reload()
                        is MenuAction.GoBack -> viewModel.goBack()
                        is MenuAction.GoForward -> viewModel.goForward()
                        is MenuAction.NewTab -> viewModel.createNewTab()
                        is MenuAction.DesktopSite -> viewModel.toggleDesktopMode()
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserTopBar(
    url: String,
    title: String,
    onNavigate: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var textFieldValue by remember(url) { mutableStateOf(url) }
    var isFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    TopAppBar(
        title = {
            TextField(
                value = if (isFocused) textFieldValue else title,
                onValueChange = { if (isFocused) textFieldValue = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { 
                        isFocused = it.isFocused
                        if (it.isFocused) textFieldValue = url
                    },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    onNavigate(textFieldValue)
                    focusManager.clearFocus()
                }),
                placeholder = { Text("Search or enter URL") }
            )
        },
        actions = {
            IconButton(onClick = onRefresh) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_refresh),
                    contentDescription = "Refresh",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    )
}

@Composable
fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onShowMenu: () -> Unit,
    onShowTabs: () -> Unit
) {
    BottomAppBar {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceAround
        ) {
            IconButton(onClick = onBack, enabled = canGoBack) {
                Icon(painterResource(id = R.drawable.ic_back), contentDescription = "Back", modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = onForward, enabled = canGoForward) {
                Icon(painterResource(id = R.drawable.ic_forward), contentDescription = "Forward", modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = onShowMenu) {
                Icon(painterResource(id = R.drawable.ic_menu), contentDescription = "Menu", modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = onShowTabs) {
                BadgedBox(badge = { Badge { Text("$tabCount") } }) {
                    Icon(painterResource(id = R.drawable.ic_tabs), contentDescription = "Tabs", modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
fun BrowserTabContent(
    tabId: String,
    isDesktopMode: Boolean,
    lastLocation: Location?,
    viewModel: BrowserViewModel,
    viewCache: MutableMap<String, WPEView>
) {
    val context = LocalContext.current
    // Safari 17.6 UA is used to avoid "Instant Redirect" loops/bugs on Maps sites caused by Safari 18's aggressive app-handoff logic on iOS 18
    val mobileUA = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1"
    val desktopUA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Safari/605.1.15"

    LaunchedEffect(lastLocation) {
        lastLocation?.let { loc ->
            viewCache[tabId]?.evaluateJavascript(
                "window.__safari_lat = ${loc.latitude}; window.__safari_lon = ${loc.longitude}; window.__safari_acc = ${loc.accuracy};", null
            )
        }
    }

    LaunchedEffect(isDesktopMode) {
        viewCache[tabId]?.let { view ->
            val currentUA = if (isDesktopMode) desktopUA else mobileUA
            if (view.settings.userAgentString != currentUA) {
                Log.d(TAG, "Updating User Agent to: $currentUA")
                view.settings.setUserAgentString(currentUA)
                view.reload()
            }
        }
    }

    LaunchedEffect(tabId) {
        viewModel.navigationEvents.collectLatest { event ->
            if (event.tabId == tabId) {
                val view = viewCache[tabId]
                when (val action = event.action) {
                    is NavigationAction.LoadUrl -> view?.loadUrl(action.url)
                    is NavigationAction.GoBack -> view?.goBack()
                    is NavigationAction.GoForward -> view?.goForward()
                    is NavigationAction.Reload -> view?.reload()
                }
            }
        }
    }

    AndroidView(
        factory = { _ ->
            val existingView = viewCache[tabId]
            if (existingView != null) {
                (existingView.parent as? ViewGroup)?.removeView(existingView)
                existingView
            } else {
                WPEView(SafariApplication.wpeContext).apply {
                    // WPE 2.50+ manages its own hardware composition layer
                    
                    settings.apply {
                        setUserAgentString(if (isDesktopMode) desktopUA else mobileUA)
                        setMediaPlaybackRequiresUserGesture(false)
                        setDeveloperExtrasEnabled(true)
                        
                        // SECURITY: Re-enable standard web security protections
                        setDisableWebSecurity(false)
                        setAllowUniversalAccessFromFileURLs(false)
                        setAllowFileAccessFromFileURLs(false)
                    }

                    setWPEChromeClient(object : WPEChromeClient {
                        override fun onProgressChanged(view: WPEView, progress: Int) {
                            viewModel.onProgressChanged(tabId, progress)
                        }
                    })

                    setWPEViewClient(object : WPEViewClient() {
                        val fullShim = """
                            (function() {
                                if (window.__safari_booted) return;
                                window.__safari_booted = true;
                                
                                // Identity Shims
                                try {
                                    const isDesktop = ${isDesktopMode};
                                    Object.defineProperty(navigator, 'vendor', { get: () => 'Apple Computer, Inc.' });
                                    Object.defineProperty(navigator, 'platform', { get: () => isDesktop ? 'MacIntel' : 'iPhone' });
                                    Object.defineProperty(navigator, 'maxTouchPoints', { get: () => isDesktop ? 0 : 5 });
                                    Object.defineProperty(navigator, 'webdriver', { get: () => false });
                                } catch(e) {}

                                // GPS Bridge
                                const geo = {
                                    getCurrentPosition: function(s, e, o) {
                                        if (window.__safari_lat) {
                                            s({
                                                coords: {
                                                    latitude: window.__safari_lat,
                                                    longitude: window.__safari_lon,
                                                    accuracy: window.__safari_acc,
                                                    altitude: 0, altitudeAccuracy: 0, heading: 0, speed: 0
                                                },
                                                timestamp: Date.now()
                                            });
                                        } else { 
                                            // Fallback to approximate location if GPS isn't ready
                                            e({ code: 3, message: "Position acquisition timed out" }); 
                                        }
                                    },
                                    watchPosition: function(s, e, o) {
                                        this.getCurrentPosition(s, e, o);
                                        return setInterval(() => this.getCurrentPosition(s, e, o), 3000);
                                    },
                                    clearWatch: function(id) { clearInterval(id); }
                                };
                                
                                try {
                                    Object.defineProperty(navigator, 'geolocation', { value: geo, writable: false });
                                } catch(e) {}

                                // Rendering Shim (Viewport & Text)
                                var meta = document.querySelector('meta[name="viewport"]') || document.createElement('meta');
                                meta.name = 'viewport';
                                meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes';
                                if (!meta.parentNode) document.head.appendChild(meta);
                                document.documentElement.style.webkitTextSizeAdjust = 'auto';
                                
                            })();
                        """.trimIndent()

                        override fun onPageStarted(view: WPEView, url: String) {
                            // Block or delegate custom schemes (Maps, Phone, etc.)
                            if (!url.startsWith("http") && !url.startsWith("about:")) {
                                view.post {
                                    try {
                                        view.stopLoading()
                                        val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                                        val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                                        
                                        if (resolveInfo != null) {
                                            Log.d(TAG, "Delegating URL to external app: $url")
                                            context.startActivity(intent)
                                        } else {
                                            Log.w(TAG, "No app found to handle URL: $url")
                                        }
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Failed to parse/start intent for: $url", e)
                                    }
                                }
                            } else {
                                viewModel.onPageStarted(tabId, url)
                            }
                        }

                        override fun onPageFinished(view: WPEView, url: String) {
                            view.evaluateJavascript(fullShim, null)
                            viewModel.onPageFinished(tabId, url, view.title, view.canGoBack(), view.canGoForward())
                        }
                    })
                    
                    val initialUrl = viewModel.tabs.value.find { it.id == tabId }?.url ?: "https://www.google.com"
                    loadUrl(initialUrl)
                    viewCache[tabId] = this
                }
            }
        },
        update = { /* Moved to LaunchedEffect to avoid recursion loops during progress updates */ },
        modifier = Modifier.fillMaxSize()
    )
}

package com.sovereign.safari

import android.system.Os
import java.io.File
import androidx.room.Room
import org.wpewebkit.WPEApplication
import org.wpewebkit.wpeview.WPEContext
import org.wpewebkit.wpeview.WPEView
import org.wpewebkit.wpeview.WPECookieManager
import com.sovereign.safari.data.local.BrowserDatabase
import com.sovereign.safari.data.local.UserPreferences

class SafariApplication : WPEApplication() {
    
    companion object {
        val wpeContext: WPEContext by lazy {
            WPEContext(instance).apply {
                cookieManager.cookieAcceptPolicy = WPECookieManager.CookieAcceptPolicy.AcceptAlways
            }
        }

        val database: BrowserDatabase by lazy {
            Room.databaseBuilder(
                instance.applicationContext,
                BrowserDatabase::class.java,
                "browser_database"
            ).build()
        }
        
        val preferences: UserPreferences by lazy {
            UserPreferences(instance)
        }

        private lateinit var instance: SafariApplication
    }

    override fun onCreate() {
        val processName = getProcessName()
        android.util.Log.d("SafariApplication", "onCreate for process: $processName")

        // 1. Setup Fontconfig and Rendering environment
        setupEnvironment()

        // Manual library loading...
        // We load them individually to handle potential JNI_ERR from libraries already loaded by WPEApplication.
        listOf(
            "c++_shared",
            "gstreamer-1.0",
            "WPEAndroidCommon",
            "WPEWebKit-2.0",
            "WPEBackend-android",
            "WPEAndroidRuntime",
            "WPEAndroidService"
        ).forEach { lib ->
            try {
                System.loadLibrary(lib)
                android.util.Log.d("SafariApplication", "Successfully loaded $lib")
            } catch (e: UnsatisfiedLinkError) {
                if (e.message?.contains("JNI_ERR") == true) {
                    android.util.Log.w("SafariApplication", "$lib already initialized or failed with JNI_ERR")
                } else {
                    android.util.Log.e("SafariApplication", "Error loading $lib: ${e.message}")
                }
            }
        }

        super.onCreate()
        instance = this
        
        val name = getProcessName()
        if (!name.contains(":")) {
            try {
                WPEView.enableRemoteInspector(9222, false)
            } catch (e: Exception) {}
        }
    }

    private fun setupEnvironment() {
        try {
            // Stability & Rendering Fixes
            // WPE_SKIA_CPU=1 is safer for Android stability and fixes text bunching issues.
            Os.setenv("WPE_SKIA_CPU", "1", true)
            // WEBKIT_FORCE_COMPOSITING_MODE=0 helps avoid hardware buffer sync errors on some GPUs.
            Os.setenv("WEBKIT_FORCE_COMPOSITING_MODE", "0", true)
            
            // Disable problematic disk cache features that trigger SELinux hardlink denials
            Os.setenv("WEBKIT_DISK_CACHE_SET_MAX_SIZE", "0", true)
            Os.setenv("WPE_DISK_CACHE_DIR", File(cacheDir, "wpe_disk_cache").absolutePath, true)

            // XDG environment variables ensure writable locations
            Os.setenv("XDG_CACHE_HOME", cacheDir.absolutePath, true)
            Os.setenv("XDG_DATA_HOME", filesDir.absolutePath, true)
            Os.setenv("XDG_CONFIG_HOME", filesDir.absolutePath, true)
            
            // WebGL 2.0 Support (Still request GLES 3.0)
            Os.setenv("WPE_GLES_VERSION", "3", true)
            
            // Extract and patch fontconfig assets
            val fontDir = File(filesDir, "fontconfig")
            if (!fontDir.exists()) fontDir.mkdirs()

            // Extract custom fonts if they exist in assets/fonts
            try {
                assets.list("fonts")?.forEach { fontFile ->
                    val dest = File(fontDir, fontFile)
                    if (!dest.exists()) {
                        assets.open("fonts/$fontFile").use { input ->
                            dest.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                        android.util.Log.d("SafariApplication", "Extracted font: $fontFile")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("SafariApplication", "No assets/fonts directory found")
            }
            
            val fontsConf = File(fontDir, "fonts.conf")
            val fontCache = File(cacheDir, "fontconfig")
            if (!fontCache.exists()) fontCache.mkdirs()

            // Read the template from assets and replace @@CACHE_DIR@@ and @@FONT_DIR@@
            val template = assets.open("fontconfig/fonts.conf").bufferedReader().use { it.readText() }
            val patched = template
                .replace("@@CACHE_DIR@@", fontCache.absolutePath)
                .replace("@@FONT_DIR@@", fontDir.absolutePath)
            
            fontsConf.writeText(patched)
            
            // Set FONTCONFIG_FILE to fix "squares xed out" (font discovery)
            Os.setenv("FONTCONFIG_FILE", fontsConf.absolutePath, true)
            android.util.Log.d("SafariApplication", "Fontconfig patched: ${fontsConf.absolutePath} with cache ${fontCache.absolutePath}")
            android.util.Log.d("SafariApplication", "Environment set: FONTCONFIG_FILE=${fontsConf.absolutePath}, XDG_CACHE_HOME=${cacheDir.absolutePath}")
        } catch (e: Exception) {
            android.util.Log.e("SafariApplication", "Failed to setup environment", e)
        }
    }
}

package com.sovereign.safari.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_preferences")

class UserPreferences(private val context: Context) {

    companion object {
        val HOMEPAGE = stringPreferencesKey("homepage")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val TAB_LAYOUT_COMPACT = booleanPreferencesKey("tab_layout_compact")
        val AUTOFILL_ENABLED = booleanPreferencesKey("autofill_enabled")
        val BLOCK_THIRD_PARTY_COOKIES = booleanPreferencesKey("block_third_party_cookies")
    }

    val homepage: Flow<String> = context.dataStore.data.map { it[HOMEPAGE] ?: "https://www.google.com" }
    val searchEngine: Flow<String> = context.dataStore.data.map { it[SEARCH_ENGINE] ?: "Google" }
    val isTabLayoutCompact: Flow<Boolean> = context.dataStore.data.map { it[TAB_LAYOUT_COMPACT] ?: false }
    val isAutoFillEnabled: Flow<Boolean> = context.dataStore.data.map { it[AUTOFILL_ENABLED] ?: true }
    val blockThirdPartyCookies: Flow<Boolean> = context.dataStore.data.map { it[BLOCK_THIRD_PARTY_COOKIES] ?: false }

    suspend fun updateHomepage(url: String) {
        context.dataStore.edit { it[HOMEPAGE] = url }
    }

    suspend fun updateSearchEngine(engine: String) {
        context.dataStore.edit { it[SEARCH_ENGINE] = engine }
    }

    suspend fun setTabLayoutCompact(compact: Boolean) {
        context.dataStore.edit { it[TAB_LAYOUT_COMPACT] = compact }
    }
}

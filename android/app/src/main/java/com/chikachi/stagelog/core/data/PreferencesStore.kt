package com.chikachi.stagelog.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "stagelog_settings")

@Singleton
class PreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color_enabled")
    private val advancedMaterialKey = booleanPreferencesKey("advanced_material_enabled")
    private val languageKey = stringPreferencesKey("language_code")

    val themeMode: Flow<StageLogThemeMode> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        StageLogThemeMode.entries.firstOrNull { it.id == raw } ?: StageLogThemeMode.CLASSIC
    }

    val dynamicColorEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[dynamicColorKey] ?: true
    }

    val advancedMaterialEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[advancedMaterialKey] ?: true
    }

    val languageCode: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[languageKey] ?: "zh"
    }

    suspend fun setThemeMode(mode: StageLogThemeMode) {
        context.settingsDataStore.edit { it[themeKey] = mode.id }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[dynamicColorKey] = enabled }
    }

    suspend fun setAdvancedMaterialEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[advancedMaterialKey] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.settingsDataStore.edit { it[languageKey] = code }
    }
}

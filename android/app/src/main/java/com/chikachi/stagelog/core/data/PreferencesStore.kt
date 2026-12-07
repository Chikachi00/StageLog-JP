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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
    private val profileNicknameKey = stringPreferencesKey("profile_nickname")
    private val profileBioKey = stringPreferencesKey("profile_bio")
    private val profileAvatarPathKey = stringPreferencesKey("profile_avatar_path")
    private val appIconStyleKey = stringPreferencesKey("app_icon_style")
    private val venueIconsJsonKey = stringPreferencesKey("venue_icons_json")

    val themeMode: Flow<StageLogThemeMode> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        StageLogThemeMode.entries.firstOrNull { it.id == raw } ?: StageLogThemeMode.CLASSIC
    }

    val dynamicColorEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[dynamicColorKey] ?: false
    }

    val advancedMaterialEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[advancedMaterialKey] ?: true
    }

    val languageCode: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[languageKey] ?: "zh"
    }

    val profileNickname: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[profileNicknameKey]?.takeIf { it.isNotBlank() } ?: "StageLog 旅人"
    }

    val profileBio: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[profileBioKey] ?: "这位旅人选择保持神秘"
    }

    val profileAvatarPath: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[profileAvatarPathKey].orEmpty()
    }

    val appIconStyle: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[appIconStyleKey]?.takeIf { it.isNotBlank() } ?: "classic"
    }

    val venueIcons: Flow<Map<String, String>> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[venueIconsJsonKey]
        if (raw.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching { Json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
        }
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

    suspend fun setProfile(nickname: String, bio: String) {
        context.settingsDataStore.edit {
            it[profileNicknameKey] = nickname.trim().ifBlank { "StageLog 旅人" }
            it[profileBioKey] = bio.trim().ifBlank { "这位旅人选择保持神秘" }
        }
    }

    suspend fun setProfileAvatarPath(path: String) {
        context.settingsDataStore.edit { it[profileAvatarPathKey] = path }
    }

    suspend fun setAppIconStyle(styleId: String) {
        context.settingsDataStore.edit { it[appIconStyleKey] = styleId }
    }

    suspend fun setVenueIcon(venueId: String, icon: String?) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[venueIconsJsonKey]?.let { raw ->
                runCatching { Json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
            }.orEmpty().toMutableMap()
            if (icon.isNullOrBlank()) {
                current.remove(venueId)
            } else {
                current[venueId] = icon.trim()
            }
            prefs[venueIconsJsonKey] = Json.encodeToString(current)
        }
    }

    suspend fun setAllVenueIcons(icons: Map<String, String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[venueIconsJsonKey] = Json.encodeToString(icons)
        }
    }
}

package com.chikachi.stagelog.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.PreferencesStore
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.network.AuthUserState
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.core.repository.EventRepository
import com.chikachi.stagelog.core.repository.TicketRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

data class SettingsUiState(
    val dynamicColorEnabled: Boolean = false,
    val advancedMaterialEnabled: Boolean = true,
    val themeMode: StageLogThemeMode = StageLogThemeMode.CLASSIC,
    val languageCode: String = "zh",
    val profileNickname: String = "StageLog 旅人",
    val profileBio: String = "这位旅人选择保持神秘",
    val profileAvatarPath: String = "",
    val totalEvents: Int = 0,
    val thisYearEvents: Int = 0,
    val upcomingEvents: Int = 0,
    val uniqueArtists: Int = 0,
    val uniqueVenues: Int = 0,
    val uniqueCities: Int = 0,
    val topCities: List<Pair<String, Int>> = emptyList(),
    val authState: AuthUserState = AuthUserState(isConfigured = false),
    val isBusy: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesStore: PreferencesStore,
    private val supabaseService: SupabaseService,
    private val eventRepository: EventRepository,
    private val ticketRepository: TicketRepository,
) : ViewModel() {
    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    private data class AppearancePrefs(
        val dynamicColor: Boolean,
        val advancedMaterial: Boolean,
        val theme: StageLogThemeMode,
        val lang: String,
    )

    private data class ProfilePrefs(
        val nickname: String,
        val bio: String,
        val avatarPath: String,
    )

    private data class ProfileStats(
        val totalEvents: Int,
        val thisYearEvents: Int,
        val upcomingEvents: Int,
        val uniqueArtists: Int,
        val uniqueVenues: Int,
        val uniqueCities: Int,
        val topCities: List<Pair<String, Int>>,
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            preferencesStore.dynamicColorEnabled,
            preferencesStore.advancedMaterialEnabled,
            preferencesStore.themeMode,
            preferencesStore.languageCode,
        ) { dynamicColor, advancedMaterial, theme, lang ->
            AppearancePrefs(dynamicColor, advancedMaterial, theme, lang)
        },
        combine(
            preferencesStore.profileNickname,
            preferencesStore.profileBio,
            preferencesStore.profileAvatarPath,
        ) { nickname, bio, avatarPath ->
            ProfilePrefs(nickname, bio, avatarPath)
        },
        combine(
            eventRepository.events,
            supabaseService.authState,
            isBusy,
            message,
        ) { events, auth, busy, msg ->
            val today = LocalDate.now().toString()
            val thisYearPrefix = LocalDate.now().year.toString()
            val cityCounts = events
                .mapNotNull { it.city.trim().takeIf(String::isNotBlank) }
                .groupingBy { it }
                .eachCount()
            val stats = ProfileStats(
                totalEvents = events.size,
                thisYearEvents = events.count { it.date.startsWith(thisYearPrefix) },
                upcomingEvents = events.count { it.date >= today },
                uniqueArtists = events.mapNotNull { it.artist.trim().takeIf(String::isNotBlank) }.toSet().size,
                uniqueVenues = events.mapNotNull { it.venueName.trim().takeIf(String::isNotBlank) }.toSet().size,
                uniqueCities = cityCounts.size,
                topCities = cityCounts.entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .map { it.key to it.value },
            )
            Triple(stats, auth, busy to msg)
        },
    ) { prefs, profile, (stats, auth, busyMsg) ->
        SettingsUiState(
            dynamicColorEnabled = prefs.dynamicColor,
            advancedMaterialEnabled = prefs.advancedMaterial,
            themeMode = prefs.theme,
            languageCode = prefs.lang,
            profileNickname = profile.nickname,
            profileBio = profile.bio,
            profileAvatarPath = profile.avatarPath,
            totalEvents = stats.totalEvents,
            thisYearEvents = stats.thisYearEvents,
            upcomingEvents = stats.upcomingEvents,
            uniqueArtists = stats.uniqueArtists,
            uniqueVenues = stats.uniqueVenues,
            uniqueCities = stats.uniqueCities,
            topCities = stats.topCities,
            authState = auth,
            isBusy = busyMsg.first,
            message = busyMsg.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setDynamicColorEnabled(enabled)
        }
    }

    fun setAdvancedMaterialEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAdvancedMaterialEnabled(enabled)
        }
    }

    fun setThemeMode(mode: StageLogThemeMode) {
        viewModelScope.launch {
            preferencesStore.setThemeMode(mode)
        }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch {
            preferencesStore.setLanguageCode(code)
        }
    }

    fun updateProfile(nickname: String, bio: String) {
        viewModelScope.launch {
            preferencesStore.setProfile(nickname, bio)
            message.value = "个人资料已更新"
        }
    }

    fun saveAvatarFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    // Clean up previous avatar files
                    appContext.filesDir.listFiles { file ->
                        file.name.startsWith("profile_avatar_")
                    }?.forEach { it.delete() }

                    val dest = File(appContext.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    dest.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                preferencesStore.setProfileAvatarPath(savedPath)
                message.value = "头像已更新"
            } else {
                message.value = "头像读取失败，请重试"
            }
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            isBusy.value = true
            message.value = null
            supabaseService.signInWithGoogle()
                .onSuccess {
                    message.value = "正在跳转 Google 授权，完成后将自动返回应用"
                }
                .onFailure { err ->
                    message.value = "Google 登录拉起失败：${err.message ?: "请检查网络或 Supabase Google Provider 配置"}"
                }
            isBusy.value = false
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            message.value = "请输入邮箱和密码"
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            message.value = null
            val res = supabaseService.signInWithPassword(email, password)
            if (res.isSuccess) {
                val eventsSync = eventRepository.syncFromCloud().getOrDefault(0)
                val ticketsSync = ticketRepository.syncFromCloud().getOrDefault(0)
                message.value = "登录成功，已同步 $eventsSync 条参战记录与 $ticketsSync 条票务记录"
            } else {
                message.value = "登录失败：${res.exceptionOrNull()?.message ?: "请检查账号密码"}"
            }
            isBusy.value = false
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            isBusy.value = true
            val eventsRes = eventRepository.syncFromCloud()
            val ticketsRes = ticketRepository.syncFromCloud()
            message.value = if (eventsRes.isSuccess && ticketsRes.isSuccess) {
                "同步完成：${eventsRes.getOrDefault(0)} 条参战 · ${ticketsRes.getOrDefault(0)} 条票务"
            } else {
                "同步失败：${eventsRes.exceptionOrNull()?.message ?: ticketsRes.exceptionOrNull()?.message}"
            }
            isBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            isBusy.value = true
            supabaseService.signOut()
            message.value = "已退出登录，当前为本地离线模式"
            isBusy.value = false
        }
    }
}

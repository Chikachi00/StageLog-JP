package com.chikachi.stagelog.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.PreferencesStore
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.network.AuthUserState
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.core.repository.EventRepository
import com.chikachi.stagelog.core.repository.TicketRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val dynamicColorEnabled: Boolean = true,
    val advancedMaterialEnabled: Boolean = true,
    val themeMode: StageLogThemeMode = StageLogThemeMode.CLASSIC,
    val languageCode: String = "zh",
    val authState: AuthUserState = AuthUserState(isConfigured = false),
    val isBusy: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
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

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            preferencesStore.dynamicColorEnabled,
            preferencesStore.advancedMaterialEnabled,
            preferencesStore.themeMode,
            preferencesStore.languageCode,
        ) { dynamicColor, advancedMaterial, theme, lang ->
            AppearancePrefs(dynamicColor, advancedMaterial, theme, lang)
        },
        supabaseService.authState,
        isBusy,
        message,
    ) { prefs, auth, busy, msg ->
        SettingsUiState(
            dynamicColorEnabled = prefs.dynamicColor,
            advancedMaterialEnabled = prefs.advancedMaterial,
            themeMode = prefs.theme,
            languageCode = prefs.lang,
            authState = auth,
            isBusy = busy,
            message = msg,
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

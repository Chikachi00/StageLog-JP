package com.chikachi.stagelog.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.PreferencesStore
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.network.AuthUserState
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.core.repository.EventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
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
) : ViewModel() {
    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesStore.themeMode,
        preferencesStore.languageCode,
        supabaseService.authState,
        isBusy,
        message,
    ) { theme, lang, auth, busy, msg ->
        SettingsUiState(
            themeMode = theme,
            languageCode = lang,
            authState = auth,
            isBusy = busy,
            message = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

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
                val sync = eventRepository.syncFromCloud()
                message.value = sync.fold(
                    onSuccess = { "登录成功，已同步 $it 条云端记录" },
                    onFailure = { "登录成功，但拉取云端记录失败：${it.message}" },
                )
            } else {
                message.value = "登录失败：${res.exceptionOrNull()?.message ?: "请检查账号密码"}"
            }
            isBusy.value = false
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            isBusy.value = true
            val res = eventRepository.syncFromCloud()
            message.value = res.fold(
                onSuccess = { "同步完成，云端共 $it 条参战记录" },
                onFailure = { "同步失败：${it.message}" },
            )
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

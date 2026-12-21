package com.chikachi.stagelog.feature.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.BuildConfig
import com.chikachi.stagelog.core.data.PreferencesStore
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.TicketApplication
import com.chikachi.stagelog.core.network.AppUpdateManager
import com.chikachi.stagelog.core.network.AppVersionInfo
import com.chikachi.stagelog.core.network.AuthUserState
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.core.repository.EventRepository
import com.chikachi.stagelog.core.repository.TicketRepository
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

object AppIconSwitcher {
    private val aliasByIcon = mapOf(
        "classic" to "com.chikachi.stagelog.MainActivityClassic",
        "sakura" to "com.chikachi.stagelog.MainActivitySakura",
        "ocean" to "com.chikachi.stagelog.MainActivityOcean",
        "night" to "com.chikachi.stagelog.MainActivityNight",
    )

    fun applyIfNeeded(context: Context, iconId: String) {
        val targetAlias = aliasByIcon[iconId] ?: return
        runCatching {
            val pm = context.packageManager
            val targetCn = ComponentName(context, targetAlias)
            val currentTargetState = pm.getComponentEnabledSetting(targetCn)
            val isTargetAlreadyEnabled = currentTargetState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (currentTargetState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && iconId == "classic")

            val othersToDisable = aliasByIcon.entries
                .filter { it.value != targetAlias }
                .map { (id, cls) -> id to ComponentName(context, cls) }
                .filter { (id, cn) ->
                    val st = pm.getComponentEnabledSetting(cn)
                    st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                        (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && id == "classic")
                }

            if (isTargetAlreadyEnabled && othersToDisable.isEmpty()) return

            if (!isTargetAlreadyEnabled) {
                pm.setComponentEnabledSetting(
                    targetCn,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            othersToDisable.forEach { (_, cn) ->
                pm.setComponentEnabledSetting(
                    cn,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: AppVersionInfo? = null,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApk: File? = null,
    val errorMessage: String? = null,
)

data class PendingSyncConflict(
    val cloudEvents: List<EventRecord>,
    val cloudTickets: List<TicketApplication>,
    val localOnlyEventCount: Int,
    val localOnlyTicketCount: Int,
)

data class SettingsUiState(
    val dynamicColorEnabled: Boolean = false,
    val advancedMaterialEnabled: Boolean = true,
    val themeMode: StageLogThemeMode = StageLogThemeMode.CLASSIC,
    val appIconId: String = "classic",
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
    val pendingSyncConflict: PendingSyncConflict? = null,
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
    private val pendingSyncConflict = MutableStateFlow<PendingSyncConflict?>(null)
    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()
    private var lastSilentSyncAtMs = 0L

    private data class AppearancePrefs(
        val dynamicColor: Boolean,
        val advancedMaterial: Boolean,
        val theme: StageLogThemeMode,
        val appIconId: String,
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

    private data class SyncBundle(
        val stats: ProfileStats,
        val auth: AuthUserState,
        val busy: Boolean,
        val msg: String?,
        val conflict: PendingSyncConflict?,
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            preferencesStore.dynamicColorEnabled,
            preferencesStore.advancedMaterialEnabled,
            preferencesStore.themeMode,
            preferencesStore.appIconStyle,
            preferencesStore.languageCode,
        ) { dynamicColor, advancedMaterial, theme, iconId, lang ->
            AppearancePrefs(dynamicColor, advancedMaterial, theme, iconId, lang)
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
            pendingSyncConflict,
        ) { events, auth, busy, msg, conflict ->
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
            SyncBundle(stats, auth, busy, msg, conflict)
        },
    ) { prefs, profile, bundle ->
        SettingsUiState(
            dynamicColorEnabled = prefs.dynamicColor,
            advancedMaterialEnabled = prefs.advancedMaterial,
            themeMode = prefs.theme,
            appIconId = prefs.appIconId,
            languageCode = prefs.lang,
            profileNickname = profile.nickname,
            profileBio = profile.bio,
            profileAvatarPath = profile.avatarPath,
            totalEvents = bundle.stats.totalEvents,
            thisYearEvents = bundle.stats.thisYearEvents,
            upcomingEvents = bundle.stats.upcomingEvents,
            uniqueArtists = bundle.stats.uniqueArtists,
            uniqueVenues = bundle.stats.uniqueVenues,
            uniqueCities = bundle.stats.uniqueCities,
            topCities = bundle.stats.topCities,
            authState = bundle.auth,
            isBusy = bundle.busy,
            message = bundle.msg,
            pendingSyncConflict = bundle.conflict,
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

    fun setAppIcon(iconId: String) {
        viewModelScope.launch {
            preferencesStore.setAppIconStyle(iconId)
            message.value = "已选定桌面图标，退回桌面后自动切换"
        }
    }

    fun updateProfile(nickname: String, bio: String) {
        viewModelScope.launch {
            preferencesStore.setProfile(nickname, bio)
            val synced = if (supabaseService.currentUserId() != null) {
                val r1 = supabaseService.upsertCloudProfile(displayName = nickname.trim()).isSuccess
                val r2 = supabaseService.updateCloudUserMetadata(bio = bio.trim()).isSuccess
                r1 || r2
            } else {
                false
            }
            message.value = if (synced) "个人资料已更新并同步云端" else "个人资料已更新"
        }
    }

    fun saveAvatarFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // Clean up previous avatar files
                    appContext.filesDir.listFiles { file ->
                        file.name.startsWith("profile_avatar_")
                    }?.forEach { it.delete() }

                    val dest = File(appContext.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null

                    val dataUrl = encodeAvatarFileToDataUrl(dest)
                    dest.absolutePath to dataUrl
                }.getOrNull()
            }
            if (result != null) {
                val (savedPath, dataUrl) = result
                preferencesStore.setProfileAvatarPath(savedPath)
                val synced = if (dataUrl != null && supabaseService.currentUserId() != null) {
                    supabaseService.upsertCloudProfile(avatarUrl = dataUrl).isSuccess
                } else {
                    false
                }
                message.value = if (synced) "头像已更新并同步至云端" else "头像已更新"
            } else {
                message.value = "头像读取失败，请重试"
            }
        }
    }

    private fun encodeAvatarFileToDataUrl(file: File, targetSize: Int = 256): String? = runCatching {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
        val minSide = minOf(raw.width, raw.height).coerceAtLeast(1)
        val x = (raw.width - minSide) / 2
        val y = (raw.height - minSide) / 2
        val cropped = Bitmap.createBitmap(raw, x, y, minSide, minSide)
        val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (scaled !== cropped) scaled.recycle()
        if (cropped !== raw) cropped.recycle()
        raw.recycle()
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    private suspend fun syncCloudProfile() {
        if (supabaseService.currentUserId() == null) return
        val cloud = supabaseService.fetchCloudProfile().getOrNull()
        val localNick = preferencesStore.profileNickname.first()
        val localBio = preferencesStore.profileBio.first()
        val localAvatarPath = preferencesStore.profileAvatarPath.first()
        val localAvatarFile = localAvatarPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }

        // 1) Nickname bi-directional sync
        val cloudNick = cloud?.displayName?.trim().orEmpty()
        if (cloudNick.isNotBlank() && (localNick == "StageLog 旅人" || localNick != cloudNick)) {
            preferencesStore.setProfile(cloudNick, localBio)
        } else if (cloudNick.isBlank() && localNick != "StageLog 旅人") {
            supabaseService.upsertCloudProfile(displayName = localNick)
        }

        // 2) Avatar bi-directional sync
        val cloudAvatar = cloud?.avatarUrl?.trim().orEmpty()
        if (cloudAvatar.startsWith("data:image/") && cloudAvatar.contains("base64,")) {
            val decodedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val b64 = cloudAvatar.substringAfter("base64,")
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    val dest = File(appContext.filesDir, "profile_avatar_cloud_${b64.hashCode()}.jpg")
                    if (!dest.exists()) {
                        appContext.filesDir.listFiles { f -> f.name.startsWith("profile_avatar_") }
                            ?.forEach { it.delete() }
                        dest.writeBytes(bytes)
                    }
                    dest.absolutePath
                }.getOrNull()
            }
            if (decodedPath != null && decodedPath != localAvatarPath) {
                preferencesStore.setProfileAvatarPath(decodedPath)
            }
        } else if (cloudAvatar.isBlank() && localAvatarFile != null) {
            val dataUrl = withContext(Dispatchers.IO) { encodeAvatarFileToDataUrl(localAvatarFile) }
            if (dataUrl != null) {
                supabaseService.upsertCloudProfile(avatarUrl = dataUrl)
            }
        }

        // 3) Bio & Custom Map Pin Icons bi-directional sync via Supabase Auth user_metadata
        val metaRes = supabaseService.fetchCloudUserMetadata().getOrNull()
        if (metaRes != null) {
            val (cloudBio, cloudIcons) = metaRes
            val latestNick = preferencesStore.profileNickname.first()
            val trimmedCloudBio = cloudBio?.trim().orEmpty()
            val defaultBio = "这位旅人选择保持神秘"
            if (trimmedCloudBio.isNotBlank() && trimmedCloudBio != localBio) {
                preferencesStore.setProfile(latestNick, trimmedCloudBio)
            } else if (trimmedCloudBio.isBlank() && localBio.isNotBlank() && localBio != defaultBio) {
                supabaseService.updateCloudUserMetadata(bio = localBio)
            }

            val localIcons = preferencesStore.venueIcons.first()
            if (cloudIcons.isNotEmpty() || localIcons.isNotEmpty()) {
                val merged = localIcons + cloudIcons
                if (merged != localIcons) {
                    preferencesStore.setAllVenueIcons(merged)
                }
                if (merged != cloudIcons) {
                    supabaseService.updateCloudUserMetadata(venueIcons = merged)
                }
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
            message.value = null
            val eventsRes = eventRepository.fetchCloudEvents()
            val ticketsRes = ticketRepository.fetchCloudTickets()
            if (eventsRes.isFailure || ticketsRes.isFailure) {
                message.value = "同步失败：${eventsRes.exceptionOrNull()?.message ?: ticketsRes.exceptionOrNull()?.message}"
                isBusy.value = false
                return@launch
            }
            val cloudEvents = eventsRes.getOrDefault(emptyList())
            val cloudTickets = ticketsRes.getOrDefault(emptyList())
            val localOnlyEvents = eventRepository.countLocalOnlyRealEvents(cloudEvents.map { it.id }.toSet())
            val localOnlyTickets = ticketRepository.countLocalOnlyRealTickets(cloudTickets.map { it.id }.toSet())

            if (localOnlyEvents > 0 || localOnlyTickets > 0) {
                pendingSyncConflict.value = PendingSyncConflict(
                    cloudEvents = cloudEvents,
                    cloudTickets = cloudTickets,
                    localOnlyEventCount = localOnlyEvents,
                    localOnlyTicketCount = localOnlyTickets,
                )
            } else {
                val eCount = eventRepository.applyCloudOverwrite(cloudEvents)
                val tCount = ticketRepository.applyCloudOverwrite(cloudTickets)
                syncCloudProfile()
                message.value = "已以云端为准同步：$eCount 条参战 · $tCount 条票务"
            }
            isBusy.value = false
        }
    }

    fun resolveSyncConflict(overwriteLocal: Boolean) {
        val conflict = pendingSyncConflict.value ?: return
        pendingSyncConflict.value = null
        viewModelScope.launch {
            isBusy.value = true
            val eCount = if (overwriteLocal) {
                eventRepository.applyCloudOverwrite(conflict.cloudEvents)
            } else {
                eventRepository.applyCloudMergeUpload(conflict.cloudEvents)
            }
            val tCount = if (overwriteLocal) {
                ticketRepository.applyCloudOverwrite(conflict.cloudTickets)
            } else {
                ticketRepository.applyCloudMergeUpload(conflict.cloudTickets)
            }
            message.value = if (overwriteLocal) {
                "已以云端为准覆盖本地：$eCount 条参战 · $tCount 条票务"
            } else {
                "已合并上传并同步：$eCount 条参战 · $tCount 条票务"
            }
            isBusy.value = false
        }
    }

    fun dismissSyncConflict() {
        pendingSyncConflict.value = null
    }

    /**
     * Lightweight background refresh triggered on app resume or while active in foreground.
     * Applies cloud deletions/additions immediately when there are no conflicting local-only records.
     */
    fun silentCloudRefresh(force: Boolean = false) {
        if (!supabaseService.isConfigured || supabaseService.currentUserId() == null) return
        if (isBusy.value || pendingSyncConflict.value != null) return
        val now = System.currentTimeMillis()
        if (!force && now - lastSilentSyncAtMs < 6_000L) return
        lastSilentSyncAtMs = now

        viewModelScope.launch {
            val eventsRes = eventRepository.fetchCloudEvents()
            if (eventsRes.isSuccess) {
                val cloudEvents = eventsRes.getOrDefault(emptyList())
                val localOnly = eventRepository.countLocalOnlyRealEvents(cloudEvents.map { it.id }.toSet())
                if (localOnly == 0) {
                    eventRepository.applyCloudOverwrite(cloudEvents)
                }
            }
            val ticketsRes = ticketRepository.fetchCloudTickets()
            if (ticketsRes.isSuccess) {
                val cloudTickets = ticketsRes.getOrDefault(emptyList())
                val localOnly = ticketRepository.countLocalOnlyRealTickets(cloudTickets.map { it.id }.toSet())
                if (localOnly == 0) {
                    ticketRepository.applyCloudOverwrite(cloudTickets)
                }
            }
            syncCloudProfile()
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

    fun checkForUpdate(silent: Boolean = false) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        viewModelScope.launch {
            _updateState.update { it.copy(isChecking = true, errorMessage = null) }
            val result = AppUpdateManager.fetchLatestVersion()
            result.fold(
                onSuccess = { remote ->
                    val hasNewer = AppUpdateManager.isNewerVersion(
                        remote = remote,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                    )
                    if (hasNewer) {
                        _updateState.update {
                            it.copy(
                                isChecking = false,
                                availableUpdate = remote,
                                downloadedApk = null,
                                errorMessage = null,
                            )
                        }
                    } else {
                        _updateState.update { it.copy(isChecking = false) }
                        if (!silent) {
                            message.value = "当前已是最新版本 v${BuildConfig.VERSION_NAME}"
                        }
                    }
                },
                onFailure = { err ->
                    _updateState.update { it.copy(isChecking = false) }
                    if (!silent) {
                        message.value = "检查更新失败：${err.message ?: "请检查网络"}"
                    }
                },
            )
        }
    }

    fun startUpdateDownload() {
        val info = _updateState.value.availableUpdate ?: return
        if (_updateState.value.isDownloading) return
        val targetUrl = info.downloadUrl.ifBlank { info.releasePageUrl }
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isDownloading = true,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    errorMessage = null,
                )
            }
            val res = AppUpdateManager.downloadApk(
                context = appContext,
                downloadUrl = targetUrl,
                onProgress = { downloaded, total ->
                    _updateState.update {
                        it.copy(downloadedBytes = downloaded, totalBytes = total)
                    }
                },
            )
            res.fold(
                onSuccess = { apkFile ->
                    _updateState.update {
                        it.copy(isDownloading = false, downloadedApk = apkFile, errorMessage = null)
                    }
                    AppUpdateManager.launchSystemInstaller(appContext, apkFile).onFailure { err ->
                        _updateState.update {
                            it.copy(errorMessage = "拉起安装器失败：${err.message ?: "请允许安装未知应用"}")
                        }
                    }
                },
                onFailure = { err ->
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            errorMessage = err.message ?: "下载失败，可尝试浏览器下载",
                        )
                    }
                },
            )
        }
    }

    fun installDownloadedApk() {
        val apk = _updateState.value.downloadedApk ?: return
        AppUpdateManager.launchSystemInstaller(appContext, apk).onFailure { err ->
            _updateState.update {
                it.copy(errorMessage = "拉起安装器失败：${err.message ?: "请允许安装未知应用"}")
            }
        }
    }

    fun dismissUpdateDialog() {
        if (_updateState.value.isDownloading) return
        _updateState.update { it.copy(availableUpdate = null, errorMessage = null) }
    }
}

package com.chikachi.stagelog.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.network.AuthUserState
import java.io.File

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onToggleAdvancedMaterial: (Boolean) -> Unit = {},
    onSelectTheme: (StageLogThemeMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onUpdateProfile: (String, String) -> Unit = { _, _ -> },
    onPickAvatarUri: (Uri) -> Unit = {},
    onSignIn: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }
    var draftNickname by rememberSaveable(state.profileNickname) { mutableStateOf(state.profileNickname) }
    var draftBio by rememberSaveable(state.profileBio) { mutableStateOf(state.profileBio) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickAvatarUri(uri)
        }
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "编辑个人资料",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftNickname,
                        onValueChange = { draftNickname = it },
                        label = { Text("昵称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = draftBio,
                        onValueChange = { draftBio = it },
                        label = { Text("个性签名") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(draftNickname, draftBio)
                        showProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentInk,
                    ),
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("取消", color = colors.muted)
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Minimalist Profile Header (Avatar + Editable Nickname + Stats + Bio)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clickable {
                            avatarPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceSubtle,
                        border = BorderStroke(0.8.dp, colors.line),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val avatarFile = state.profileAvatarPath.takeIf { it.isNotBlank() }?.let(::File)
                        if (avatarFile != null && avatarFile.exists()) {
                            AsyncImage(
                                model = avatarFile,
                                contentDescription = "Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = state.profileNickname.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.ink,
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(0.8.dp, colors.line),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Change avatar",
                                tint = colors.ink,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable {
                            draftNickname = state.profileNickname
                            draftBio = state.profileBio
                            showProfileDialog = true
                        },
                    ) {
                        Text(
                            text = state.profileNickname,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
                            color = colors.ink,
                        )
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit profile",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = if (state.authState.isSignedIn) {
                            state.authState.email ?: "Supabase 云端档案"
                        } else {
                            "本地参战档案 · 点击头像可更换"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }
            }

            // Inline Stats Strip (like 84 打卡 · 11 作品 · 2 地区)
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                ProfileStatInline(value = state.totalEvents.toString(), label = "参战")
                ProfileStatInline(value = state.uniqueArtists.toString(), label = "艺人")
                ProfileStatInline(value = state.uniqueVenues.toString(), label = "会场")
            }

            Text(
                text = state.profileBio,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.clickable {
                    draftNickname = state.profileNickname
                    draftBio = state.profileBio
                    showProfileDialog = true
                },
            )
        }

        if (!state.message.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.accentSoft,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f)),
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.ink,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Cloud Sync & Account Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "SUPABASE 云同步",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                )
                if (!state.authState.isConfigured) {
                    Text(
                        text = "当前为纯本地离线模式（Room 数据库）。配置根目录 .env.local 后即可登录并与网页版实时互通。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                } else if (state.authState.isSignedIn) {
                    Text(
                        text = "已登录：${state.authState.email ?: "Supabase User"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = "与 StageLog JP 网页版共用同一数据库，新增和编辑会自动双向同步。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !state.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentInk,
                            ),
                        ) {
                            Text(if (state.isBusy) "同步中..." else "立即同步云端")
                        }
                        OutlinedButton(onClick = onSignOut, enabled = !state.isBusy) {
                            Text("退出登录")
                        }
                    }
                } else {
                    Text(
                        text = "使用网页版相同的 Supabase 账号登录，自动同步你的参战记录与会场。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("邮箱") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Button(
                        onClick = { onSignIn(email, password) },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk,
                        ),
                    ) {
                        Text(if (state.isBusy) "登录中..." else "登录并同步")
                    }
                }
            }
        }

        // Appearance: Dynamic Color + Manual Color Scheme Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "外观与动态配色",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "动态颜色（Material You）",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                        Text(
                            text = "默认自动适配系统壁纸与深浅色（Android 12+）",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                        )
                    }
                    Switch(
                        checked = state.dynamicColorEnabled,
                        onCheckedChange = onToggleDynamicColor,
                    )
                }

                HorizontalDivider(color = colors.line)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "高级材质（实时毛玻璃）",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                        Text(
                            text = "GPU 实时背景模糊、微磨砂质感与玻璃高光描边",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                        )
                    }
                    Switch(
                        checked = state.advancedMaterialEnabled,
                        onCheckedChange = onToggleAdvancedMaterial,
                    )
                }

                HorizontalDivider(color = colors.line)

                val manualEnabled = !state.dynamicColorEnabled
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "手动配色方案",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (manualEnabled) colors.ink else colors.muted,
                    )
                    Text(
                        text = if (manualEnabled) "已启用" else "关闭动态颜色后可选",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (manualEnabled) colors.accent else colors.muted,
                    )
                }

                val themeEntries = listOf(
                    Triple(StageLogThemeMode.CLASSIC, "Classic 暖米纸", Color(0xFFC84B31)),
                    Triple(StageLogThemeMode.SAKURA, "Sakura 樱绯红", Color(0xFFD94A76)),
                    Triple(StageLogThemeMode.OCEAN, "Ocean 碧海青", Color(0xFF0F768E)),
                    Triple(StageLogThemeMode.NIGHT, "Night 黑胶暗色", Color(0xFFE8A84C)),
                )
                Column(
                    modifier = Modifier.alpha(if (manualEnabled) 1f else 0.42f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    themeEntries.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { (mode, label, dotColor) ->
                                val selected = manualEnabled && state.themeMode == mode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = manualEnabled) { onSelectTheme(mode) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) colors.accentSoft else colors.surfaceSubtle,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.accent else colors.line,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = colors.ink,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Language Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "语言 / LANGUAGE",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.languageCode == "zh",
                        onClick = { onSelectLanguage("zh") },
                        label = { Text("简体中文") },
                    )
                    FilterChip(
                        selected = state.languageCode == "en",
                        onClick = { onSelectLanguage("en") },
                        label = { Text("English") },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ProfileStatInline(
    value: String,
    label: String,
) {
    val colors = LocalStageLogColors.current
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = colors.ink,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.muted,
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Settings Dynamic On")
@Composable
fun SettingsDynamicOnPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            SettingsScreen(
                state = SettingsUiState(
                    dynamicColorEnabled = true,
                    themeMode = StageLogThemeMode.CLASSIC,
                    authState = AuthUserState(
                        isConfigured = true,
                        isSignedIn = true,
                        email = "chikachi@stagelog.jp",
                    ),
                ),
                onToggleDynamicColor = {},
                onSelectTheme = {},
                onSelectLanguage = {},
                onSignIn = { _, _ -> },
                onSyncNow = {},
                onSignOut = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Settings Manual Sakura")
@Composable
fun SettingsScreenPreview() {
    StageLogTheme(mode = StageLogThemeMode.SAKURA) {
        Surface(color = LocalStageLogColors.current.canvas) {
            SettingsScreen(
                state = SettingsUiState(
                    dynamicColorEnabled = false,
                    themeMode = StageLogThemeMode.SAKURA,
                    authState = AuthUserState(
                        isConfigured = true,
                        isSignedIn = true,
                        email = "chikachi@stagelog.jp",
                    ),
                ),
                onToggleDynamicColor = {},
                onSelectTheme = {},
                onSelectLanguage = {},
                onSignIn = { _, _ -> },
                onSyncNow = {},
                onSignOut = {},
            )
        }
    }
}

package com.chikachi.stagelog.feature.settings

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.LocalStageLogStrings
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.network.AuthUserState

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onToggleAdvancedMaterial: (Boolean) -> Unit = {},
    onSelectTheme: (StageLogThemeMode) -> Unit,
    onSelectAppIcon: (String) -> Unit = {},
    onSelectLanguage: (String) -> Unit,
    onSignInWithGoogle: () -> Unit = {},
    onSignIn: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onResolveSyncConflict: (Boolean) -> Unit = {},
    onDismissSyncConflict: () -> Unit = {},
    onSignOut: () -> Unit,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showEmailSignIn by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {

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
                    text = strings.cloudSyncTitle,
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
                        text = "${strings.signedInPrefix}${state.authState.email ?: "Supabase User"}",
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
                            Text(if (state.isBusy) strings.syncing else strings.syncNow)
                        }
                        OutlinedButton(onClick = onSignOut, enabled = !state.isBusy) {
                            Text(strings.signOut)
                        }
                    }
                } else {
                    Text(
                        text = "推荐直接使用 Google 账号登录，免记密码且自动关联同邮箱网页版数据。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                    Button(
                        onClick = onSignInWithGoogle,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk,
                        ),
                    ) {
                        Text(if (state.isBusy) strings.syncing else strings.signInWithGoogle)
                    }

                    TextButton(
                        onClick = { showEmailSignIn = !showEmailSignIn },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = if (showEmailSignIn) "收起邮箱登录" else "使用其他方式（邮箱密码登录）",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                        )
                    }

                    if (showEmailSignIn) {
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
                        OutlinedButton(
                            onClick = { onSignIn(email, password) },
                            enabled = !state.isBusy && email.isNotBlank() && password.length >= 6,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (state.isBusy) "登录中..." else "邮箱登录并同步")
                        }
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
                    text = strings.appearanceTitle,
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
                            text = strings.dynamicColorTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                        Text(
                            text = strings.dynamicColorDesc,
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
                            text = strings.advancedMaterialTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                        Text(
                            text = strings.advancedMaterialDesc,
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
                        text = strings.manualThemeTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (manualEnabled) colors.ink else colors.muted,
                    )
                    Text(
                        text = if (manualEnabled) strings.enabledLabel else strings.manualThemeHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (manualEnabled) colors.accent else colors.muted,
                    )
                }

                val themeEntries = listOf(
                    Triple(StageLogThemeMode.CLASSIC, strings.themeClassic, Color(0xFFE04B6E)),
                    Triple(StageLogThemeMode.SAKURA, strings.themeSakura, Color(0xFFD94A76)),
                    Triple(StageLogThemeMode.OCEAN, strings.themeOcean, Color(0xFF0F768E)),
                    Triple(StageLogThemeMode.NIGHT, strings.themeNight, Color(0xFFE8A84C)),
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

        // App Launcher Icon Picker Card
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.appIconTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                    Text(
                        text = strings.appIconHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                    )
                }
                val iconOptions = listOf(
                    Triple("classic", strings.iconClassic, Color(0xFFFFFFFF) to Color(0xFFE04B6E)),
                    Triple("sakura", strings.iconSakura, Color(0xFFFFEBF1) to Color(0xFFD9436A)),
                    Triple("ocean", strings.iconOcean, Color(0xFF0D6E7A) to Color(0xFFFFFFFF)),
                    Triple("night", strings.iconNight, Color(0xFF141519) to Color(0xFFF2B84B)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    iconOptions.forEach { (id, label, palette) ->
                        val (bg, fg) = palette
                        val selected = state.appIconId == id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectAppIcon(id) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = bg,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 0.8.dp,
                                    color = if (selected) colors.accent else colors.line,
                                ),
                                shadowElevation = if (selected) 3.dp else 0.dp,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = fg,
                                        modifier = Modifier.size(width = 26.dp, height = 18.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "✦",
                                                color = bg,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) colors.accent else colors.muted,
                                maxLines = 1,
                            )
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
                    text = strings.languageTitle,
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
                        selected = state.languageCode == "ja",
                        onClick = { onSelectLanguage("ja") },
                        label = { Text("日本語") },
                    )
                    FilterChip(
                        selected = state.languageCode == "en",
                        onClick = { onSelectLanguage("en") },
                        label = { Text("English") },
                    )
                }
            }
        }

        // App Version & In-App Update Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "应用版本与更新",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                    Text(
                        text = "StageLog JP v${com.chikachi.stagelog.BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = "Build ${com.chikachi.stagelog.BuildConfig.VERSION_CODE} · 支持站内直下更新",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }
                OutlinedButton(
                    onClick = onCheckForUpdate,
                    enabled = !isCheckingUpdate,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (isCheckingUpdate) "检查中…" else "检查更新")
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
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

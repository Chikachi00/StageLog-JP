package com.chikachi.stagelog.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.LocalStageLogStrings
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.network.AuthUserState
import java.io.File

@Composable
fun ProfileScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onPickAvatarUri: (Uri) -> Unit,
    onOpenSharePoster: () -> Unit,
    onOpenExplore: () -> Unit,
    onSyncOrOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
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

    Scaffold(
        modifier = modifier,
        containerColor = colors.canvas,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.ink,
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = colors.ink,
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Avatar + Nickname + ID/Email
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(74.dp)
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
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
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
                            state.authState.email ?: "Supabase"
                        } else {
                            strings.offlineProfile
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }
            }

            // Inline Stats Strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                ProfileInlineCount(value = state.totalEvents.toString(), label = strings.statEvents)
                ProfileInlineCount(value = state.uniqueArtists.toString(), label = strings.statArtists)
                ProfileInlineCount(value = state.uniqueVenues.toString(), label = strings.statVenues)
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

            // Dual Quick-Action Cards (like Reference Screenshot #3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = onOpenSharePoster,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(0.8.dp, colors.line),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.sharePoster,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.ink,
                        )
                        Surface(
                            shape = CircleShape,
                            color = colors.accentSoft,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                Surface(
                    onClick = onSyncOrOpenSettings,
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(0.8.dp, colors.line),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                state.isBusy -> strings.syncing
                                state.authState.isSignedIn -> strings.syncCloudNow
                                else -> strings.signInCloud
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.isBusy) colors.accent else colors.ink,
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (state.isBusy) colors.accentSoft else colors.surfaceSubtle,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (state.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.accent,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudSync,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Footprint Summary Card (like Reference "巡礼足迹")
            Surface(
                onClick = onOpenExplore,
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(0.8.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.footprintSection,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = state.uniqueCities.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                            color = colors.ink,
                        )
                        Text(
                            text = "座城市 · ${state.uniqueVenues} 所会场",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }

                    if (state.topCities.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.topCities.forEach { (city, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = city,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.muted,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "记录第一场 Live 后，这里会统计你最常去的演出城市。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                    }
                }
            }

            // Activity Overview Card (like Reference 3-column stats card)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(0.8.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "年度与行程概览",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ProfileMetricColumn(value = state.thisYearEvents.toString(), label = "今年参战")
                        ProfileMetricColumn(value = state.upcomingEvents.toString(), label = "未来预记录")
                        ProfileMetricColumn(value = state.uniqueCities.toString(), label = "解锁城市")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProfileInlineCount(
    value: String,
    label: String,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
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

@Composable
private fun ProfileMetricColumn(
    value: String,
    label: String,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
            color = colors.ink,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.muted,
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Profile Pure White")
@Composable
fun ProfileScreenPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        ProfileScreen(
            state = SettingsUiState(
                profileNickname = "くるす",
                profileBio = "这位旅人选择保持神秘",
                totalEvents = 18,
                thisYearEvents = 6,
                upcomingEvents = 2,
                uniqueArtists = 9,
                uniqueVenues = 11,
                uniqueCities = 4,
                topCities = listOf("Tokyo" to 11, "Yokohama" to 4, "Osaka" to 3),
                authState = AuthUserState(
                    isConfigured = true,
                    isSignedIn = true,
                    email = "chikachi@stagelog.jp",
                ),
            ),
            onBack = {},
            onOpenSettings = {},
            onUpdateProfile = { _, _ -> },
            onPickAvatarUri = {},
            onOpenSharePoster = {},
            onOpenExplore = {},
            onSyncOrOpenSettings = {},
        )
    }
}

package com.chikachi.stagelog.feature.tickets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.TicketPlatform
import com.chikachi.stagelog.core.model.TicketStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketEditorScreen(
    state: TicketEditorUiState,
    onBack: () -> Unit,
    onUpdate: ((TicketEditorUiState) -> TicketEditorUiState) -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalStageLogColors.current

    Scaffold(
        containerColor = colors.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.canvas,
                    titleContentColor = colors.ink,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = if (state.editingId == null) "新增抽选轮次" else "编辑抽选轮次",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = state.errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            TicketEditorSection("公演与抽选轮次") {
                OutlinedTextField(
                    value = state.eventTitle,
                    onValueChange = { v -> onUpdate { it.copy(eventTitle = v) } },
                    label = { Text("公演名称 *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.artist,
                    onValueChange = { v -> onUpdate { it.copy(artist = v) } },
                    label = { Text("艺人 *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.venueName,
                        onValueChange = { v -> onUpdate { it.copy(venueName = v) } },
                        label = { Text("会场") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.eventDate,
                        onValueChange = { v -> onUpdate { it.copy(eventDate = v) } },
                        label = { Text("公演日") },
                        placeholder = { Text("2026-06-22") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = state.roundName,
                    onValueChange = { v -> onUpdate { it.copy(roundName = v) } },
                    label = { Text("轮次名称") },
                    placeholder = { Text("例：FC 一次抽选 / BD 最速先行") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Text("票务平台", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TicketPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = state.platform == platform,
                            onClick = { onUpdate { it.copy(platform = platform) } },
                            label = { Text(platform.label) },
                        )
                    }
                }

                Text("抽选状态", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        TicketStatus.PLANNED,
                        TicketStatus.WAITING_RESULT,
                        TicketStatus.WON,
                        TicketStatus.PAID,
                        TicketStatus.LOST,
                    ).forEach { status ->
                        FilterChip(
                            selected = state.status == status,
                            onClick = { onUpdate { it.copy(status = status) } },
                            label = { Text(status.label) },
                        )
                    }
                }
            }

            TicketEditorSection("关键日期（自动排期系统提醒）") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.resultDate,
                        onValueChange = { v -> onUpdate { it.copy(resultDate = v) } },
                        label = { Text("开奖日") },
                        placeholder = { Text("YYYY-MM-DD") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.paymentDeadline,
                        onValueChange = { v -> onUpdate { it.copy(paymentDeadline = v) } },
                        label = { Text("付款截止日") },
                        placeholder = { Text("YYYY-MM-DD") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
            }

            TicketEditorSection("张数与手动汇率折算") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.appliedQuantity,
                        onValueChange = { v -> onUpdate { it.copy(appliedQuantity = v) } },
                        label = { Text("申请张数") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.wonQuantity,
                        onValueChange = { v -> onUpdate { it.copy(wonQuantity = v) } },
                        label = { Text("中选张数") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.paidQuantity,
                        onValueChange = { v -> onUpdate { it.copy(paidQuantity = v) } },
                        label = { Text("付款张数") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.amountOriginal,
                        onValueChange = { v -> onUpdate { it.copy(amountOriginal = v) } },
                        label = { Text("原币金额 (${state.currency})") },
                        placeholder = { Text("24660") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.exchangeRate,
                        onValueChange = { v -> onUpdate { it.copy(exchangeRate = v) } },
                        label = { Text("折算汇率") },
                        placeholder = { Text("0.048") },
                        modifier = Modifier.weight(0.9f),
                        singleLine = true,
                    )
                }
                Text(
                    text = "折合展示金额：¥${"%.2f".format(state.previewCnyAmount())} CNY",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                )
            }

            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentInk,
                ),
            ) {
                Text(if (state.isSaving) "保存中..." else "保存抽选轮次")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TicketEditorSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalStageLogColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = colors.accent)
            content()
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Ticket Editor")
@Composable
fun TicketEditorScreenPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        TicketEditorScreen(
            state = TicketEditorUiState(
                eventTitle = "Aqours Finale LoveLive! ~Eikyuu Stage~ Day 2",
                artist = "Aqours",
                venueName = "Belluna Dome",
                eventDate = "2026-06-22",
                roundName = "FC 一次抽选",
                status = TicketStatus.WON,
                resultDate = "2026-04-12",
                paymentDeadline = "2026-12-10",
                appliedQuantity = "2",
                wonQuantity = "2",
                amountOriginal = "24660",
                exchangeRate = "0.048",
            ),
            onBack = {},
            onUpdate = {},
            onSave = {},
        )
    }
}

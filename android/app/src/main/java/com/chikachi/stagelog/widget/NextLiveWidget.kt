package com.chikachi.stagelog.widget

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth as glanceFillMaxWidth
import androidx.glance.layout.height as glanceHeight
import androidx.glance.layout.padding as glancePadding
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle as GlanceTextStyle
import androidx.glance.unit.ColorProvider
import androidx.room.Room
import com.chikachi.stagelog.MainActivity
import com.chikachi.stagelog.core.database.StageLogDatabase
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class NextLiveWidgetData(
    val title: String,
    val artist: String,
    val venueName: String,
    val date: String,
    val startTime: String = "",
    val daysRemaining: Long?,
    val thisYearCount: Int,
)

class NextLiveWidget : GlanceAppWidget() {
    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching { NextLiveWidget().updateAll(context.applicationContext) }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetData = loadWidgetData(context)

        provideContent {
            NextLiveGlanceContent(widgetData)
        }
    }

    private suspend fun loadWidgetData(context: Context): NextLiveWidgetData {
        val db = Room.databaseBuilder(
            context.applicationContext,
            StageLogDatabase::class.java,
            "stagelog_jp.db",
        ).fallbackToDestructiveMigration().build()

        return try {
            val all = db.eventDao().observeAll().first()
            val today = LocalDate.now()
            val thisYear = today.year.toString()
            val thisYearCount = all.count { it.date.startsWith(thisYear) }

            val upcoming = all
                .mapNotNull { entity ->
                    val parsed = runCatching { LocalDate.parse(entity.date) }.getOrNull() ?: return@mapNotNull null
                    val days = ChronoUnit.DAYS.between(today, parsed)
                    if (days >= 0) entity to days else null
                }
                .minByOrNull { it.second }

            if (upcoming != null) {
                val (entity, days) = upcoming
                NextLiveWidgetData(
                    title = entity.title,
                    artist = entity.artist,
                    venueName = entity.venueName,
                    date = entity.date,
                    startTime = entity.startTime.ifBlank { entity.doorsOpenTime },
                    daysRemaining = days,
                    thisYearCount = thisYearCount,
                )
            } else {
                NextLiveWidgetData(
                    title = "暂无待参战演出",
                    artist = "点击打开 StageLog JP 记录下一场 Live",
                    venueName = "今年已参战 $thisYearCount 场",
                    date = today.toString(),
                    startTime = "",
                    daysRemaining = null,
                    thisYearCount = thisYearCount,
                )
            }
        } finally {
            db.close()
        }
    }
}

@Composable
private fun NextLiveGlanceContent(data: NextLiveWidgetData) {
    GlanceColumn(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(ColorProvider(Color(0xFFF7F6F2)))
            .clickable(actionStartActivity<MainActivity>())
            .glancePadding(14.dp),
    ) {
        GlanceRow(modifier = GlanceModifier.glanceFillMaxWidth()) {
            GlanceText(
                text = "NEXT LIVE",
                style = GlanceTextStyle(
                    color = ColorProvider(Color(0xFFC84B31)),
                    fontSize = 11.sp,
                    fontWeight = GlanceFontWeight.Bold,
                ),
            )
            GlanceSpacer(modifier = GlanceModifier.defaultWeight())
            val countdownBadge = when (val d = data.daysRemaining) {
                null -> "今年 ${data.thisYearCount} 场"
                0L -> "就是今天!"
                1L -> "明天开演!"
                else -> "还有 $d 天"
            }
            GlanceText(
                text = countdownBadge,
                style = GlanceTextStyle(
                    color = ColorProvider(Color(0xFFC84B31)),
                    fontSize = 13.sp,
                    fontWeight = GlanceFontWeight.Bold,
                ),
            )
        }
        GlanceSpacer(modifier = GlanceModifier.glanceHeight(6.dp))
        GlanceText(
            text = data.title,
            maxLines = 2,
            style = GlanceTextStyle(
                color = ColorProvider(Color(0xFF1C1917)),
                fontSize = 15.sp,
                fontWeight = GlanceFontWeight.Bold,
            ),
        )
        GlanceSpacer(modifier = GlanceModifier.glanceHeight(4.dp))
        GlanceText(
            text = "${data.artist} · ${data.venueName}",
            maxLines = 1,
            style = GlanceTextStyle(
                color = ColorProvider(Color(0xFF57534E)),
                fontSize = 12.sp,
            ),
        )
        GlanceSpacer(modifier = GlanceModifier.defaultWeight())
        val timePart = if (data.startTime.isNotBlank()) " ${data.startTime} 开演" else ""
        GlanceText(
            text = "${data.date}$timePart · 今年累计 ${data.thisYearCount} 场",
            style = GlanceTextStyle(
                color = ColorProvider(Color(0xFF57534E)),
                fontSize = 11.sp,
            ),
        )
    }
}

class NextLiveWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextLiveWidget()
}

@Preview(showBackground = true, widthDp = 340, heightDp = 186, name = "Home Widget Countdown")
@Composable
fun NextLiveWidgetCardPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        val colors = LocalStageLogColors.current
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "NEXT LIVE · STAGELOG JP",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentSoft,
                    ) {
                        Text(
                            text = "D-14",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = "Aqours Finale LoveLive! ~Eikyuu Stage~ Day 2",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 2,
                )
                Text(
                    text = "Aqours · Belluna Dome",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "2026-06-22 · OPEN 15:00 · 今年已参战 5 场",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                )
            }
        }
    }
}

package com.chikachi.stagelog.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chikachi.stagelog.MainActivity
import com.chikachi.stagelog.core.model.TicketApplication
import com.chikachi.stagelog.core.model.TicketStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

const val TICKET_REMINDER_CHANNEL_ID = "stagelog_ticket_deadlines"

class TicketReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: return Result.success()
        val body = inputData.getString(KEY_BODY) ?: return Result.success()
        val notificationId = inputData.getInt(KEY_NOTIFICATION_ID, title.hashCode())

        ensureChannel(applicationContext)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, TICKET_REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_NOTIFICATION_ID = "notification_id"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    TICKET_REMINDER_CHANNEL_ID,
                    "票务截止日与开奖提醒",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "抽选开奖日、付款截止日与发券日自动提醒"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}

@Singleton
class TicketReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun scheduleForTicket(ticket: TicketApplication) {
        val status = ticket.statusEnum()
        if (status == TicketStatus.LOST || status == TicketStatus.CANCELLED || status == TicketStatus.ATTENDED) {
            cancelForTicket(ticket.id)
            return
        }

        if (ticket.paymentDeadline.isNotBlank() && status == TicketStatus.WON) {
            enqueueReminder(
                uniqueName = "ticket_pay_${ticket.id}",
                targetDate = ticket.paymentDeadline,
                title = "付款截止提醒：${ticket.eventTitle}",
                body = "${ticket.roundName.ifBlank { ticket.roundTypeEnum().label }} 付款截止日 ${ticket.paymentDeadline}，请及时完成付款。",
            )
        }

        if (ticket.resultDate.isNotBlank() && (status == TicketStatus.APPLIED || status == TicketStatus.WAITING_RESULT)) {
            enqueueReminder(
                uniqueName = "ticket_result_${ticket.id}",
                targetDate = ticket.resultDate,
                title = "抽选开奖日：${ticket.eventTitle}",
                body = "${ticket.platformEnum().label} · ${ticket.roundName.ifBlank { ticket.roundTypeEnum().label }} 今日开奖（${ticket.resultDate}）！",
            )
        }
    }

    fun cancelForTicket(ticketId: String) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork("ticket_pay_$ticketId")
        wm.cancelUniqueWork("ticket_result_$ticketId")
    }

    private fun enqueueReminder(
        uniqueName: String,
        targetDate: String,
        title: String,
        body: String,
    ) {
        val parsed = runCatching { LocalDate.parse(targetDate) }.getOrNull() ?: return
        val triggerEpochMs = parsed.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val delayMs = triggerEpochMs - System.currentTimeMillis()
        if (delayMs <= 0L) return

        val data = Data.Builder()
            .putString(TicketReminderWorker.KEY_TITLE, title)
            .putString(TicketReminderWorker.KEY_BODY, body)
            .putInt(TicketReminderWorker.KEY_NOTIFICATION_ID, uniqueName.hashCode())
            .build()

        val request = OneTimeWorkRequestBuilder<TicketReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}

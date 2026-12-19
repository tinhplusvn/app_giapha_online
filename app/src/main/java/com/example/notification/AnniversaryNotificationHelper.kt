package com.example.notification

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.UpcomingAnniversary
import com.example.lunar.SolarDate
import com.example.lunar.VietnameseLunarCalendar
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object AnniversaryNotificationHelper {
    const val CHANNEL_ID = "giapha_anniversary_channel"
    private const val PREFS_NAME = "giapha_reminders_prefs"
    private const val KEY_ITEMS_JSON = "scheduled_items_json"
    private const val KEY_DAYS_BEFORE = "reminder_days_before"
    private const val KEY_ENABLED = "reminders_enabled"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Thông báo ngày giỗ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Nhắc lịch giỗ tổ tiên theo âm lịch Việt Nam"
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotificationNow(
        context: Context,
        title: String,
        body: String,
        notificationId: Int = (System.currentTimeMillis() and 0x7FFF).toInt()
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) {
            Log.w("GiaPhaNotif", "POST_NOTIFICATIONS permission not granted")
            return false
        }
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (e: SecurityException) {
            Log.w("GiaPhaNotif", "SecurityException posting notification: ${e.message}")
            false
        }
    }

    fun syncReminders(
        context: Context,
        anniversaries: List<UpcomingAnniversary>,
        notificationsEnabled: Boolean,
        daysBefore: Int
    ) {
        ensureChannel(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val array = JSONArray()
        anniversaries.filter { it.person.reminderEnabled }.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.person.id)
                put("name", item.person.fullName)
                put("day", item.person.deathLunarDay ?: 1L)
                put("month", item.person.deathLunarMonth ?: 1L)
            }
            array.put(obj)
        }
        prefs.edit()
            .putString(KEY_ITEMS_JSON, array.toString())
            .putInt(KEY_DAYS_BEFORE, daysBefore)
            .putBoolean(KEY_ENABLED, notificationsEnabled)
            .apply()

        rescheduleFromPrefs(context)
    }

    fun rescheduleFromPrefs(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val daysBefore = prefs.getInt(KEY_DAYS_BEFORE, 3)
        val jsonStr = prefs.getString(KEY_ITEMS_JSON, "[]") ?: "[]"
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val items = try {
            JSONArray(jsonStr)
        } catch (_: Exception) {
            JSONArray()
        }

        // Cancel old slots (up to 64)
        for (idx in 0 until 64) {
            val pending = PendingIntent.getBroadcast(
                context,
                9000 + idx,
                Intent(context, AnniversaryAlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }

        if (!enabled) return

        val nowMillis = System.currentTimeMillis()
        val count = minOf(items.length(), 64)
        for (idx in 0 until count) {
            val obj = items.optJSONObject(idx) ?: continue
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
            val lunarDay = obj.optInt("day", 1)
            val lunarMonth = obj.optInt("month", 1)
            val (nextSolar, _) = VietnameseLunarCalendar.nextAnniversaryOccurrence(lunarDay, lunarMonth)

            val triggerCal = nextSolar.toCalendarStartOfDay().apply {
                add(Calendar.DAY_OF_YEAR, -daysBefore)
                set(Calendar.HOUR_OF_DAY, 7)
                set(Calendar.MINUTE, 30)
            }
            if (triggerCal.timeInMillis <= nowMillis) {
                // If reminder window passed for today, skip until next cycle
                continue
            }

            val dayLabel = if (daysBefore == 0) "Hôm nay" else "Còn $daysBefore ngày nữa"
            val title = "Nhắc ngày giỗ: $name"
            val body = "$dayLabel là giỗ $name (${"%02d/%02d ÂL".format(lunarDay, lunarMonth)} — Dương lịch ${nextSolar.formatShort()})."
            val intent = Intent(context, AnniversaryAlarmReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_NOTIFICATION_ID, 9000 + idx)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                9000 + idx,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerCal.timeInMillis,
                    pendingIntent
                )
            } catch (e: Exception) {
                Log.w("GiaPhaNotif", "Unable to schedule alarm: ${e.message}")
            }
        }
    }

    fun addAnniversaryToCalendar(context: Context, item: UpcomingAnniversary) {
        val startMillis = item.nextSolarDate.toCalendarStartOfDay().apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
        val endMillis = startMillis + 2 * 60 * 60 * 1000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Ngày giỗ ${item.person.fullName}")
            putExtra(
                CalendarContract.Events.DESCRIPTION,
                "Giỗ ${item.person.fullName} — ${item.person.lunarAnniversaryLabel()} (Dương lịch ${item.nextSolarDate.formatShort()})"
            )
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w("GiaPhaNotif", "No calendar app available: ${e.message}")
        }
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "Chia sẻ") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        try {
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        } catch (e: Exception) {
            Log.w("GiaPhaNotif", "Unable to share text: ${e.message}")
        }
    }

    fun dialPhone(context: Context, phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w("GiaPhaNotif", "Unable to dial phone: ${e.message}")
        }
    }

    fun formatShareAnniversaryMessage(clanName: String, item: UpcomingAnniversary): String {
        val todayLunar = VietnameseLunarCalendar.convertSolar2Lunar(SolarDate.today())
        return buildString {
            appendLine("Kính báo gia tộc $clanName,")
            appendLine()
            appendLine("Ngày giỗ: ${item.person.fullName}")
            if (!item.person.roleLabel.isNullOrBlank()) {
                appendLine("Vai vế: ${item.person.roleLabel} (Đời ${item.person.generation})")
            }
            appendLine("Âm lịch: ${item.person.lunarAnniversaryLabel()}")
            appendLine("Dương lịch năm nay: ${item.nextSolarDate.formatShort()} (${item.countdownLabel()})")
            appendLine()
            appendLine("(Hôm nay: ${todayLunar.formatShort()}) — Kính mời con cháu cùng tưởng nhớ và thu xếp về dự.")
        }
    }
}

class AnniversaryAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(AnniversaryNotificationHelper.EXTRA_TITLE)
            ?: "Nhắc lịch ngày giỗ"
        val body = intent.getStringExtra(AnniversaryNotificationHelper.EXTRA_BODY)
            ?: "Sắp đến ngày giỗ tổ tiên trong gia phả."
        val notifId = intent.getIntExtra(AnniversaryNotificationHelper.EXTRA_NOTIFICATION_ID, 9000)
        AnniversaryNotificationHelper.showNotificationNow(context, title, body, notifId)
    }
}

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AnniversaryNotificationHelper.rescheduleFromPrefs(context)
        }
    }
}

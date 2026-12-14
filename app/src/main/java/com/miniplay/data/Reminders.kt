package com.miniplay.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.miniplay.MainActivity
import com.miniplay.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * YEREL BİLDİRİMLER (internet gerekmez)
 *  - Her gün 19:00: günlük ödül / görevler bekliyorsa hatırlatır
 *  - Her gün 20:30: seri tehlikedeyse uyarır
 *  - Hafta sonu 21:55: "Altın Saat 5 dakika sonra!"
 * Uygulama her açıldığında ve telefon yeniden başladığında zamanlanır. Ayarlardan kapatılabilir.
 */
object Reminders {
    private const val CHANNEL = "miniplay_reminders"
    private const val ACTION = "com.miniplay.REMINDER"
    private fun prefs(c: Context) = c.getSharedPreferences(SaveFiles.MAIN, Context.MODE_PRIVATE)

    fun enabled(c: Context) = prefs(c).getBoolean("notif_enabled", true)
    fun setEnabled(c: Context, v: Boolean) { prefs(c).edit().putBoolean("notif_enabled", v).apply(); schedule(c) }

    private fun pending(c: Context, type: String, code: Int) = PendingIntent.getBroadcast(
        c, code, Intent(c, ReminderReceiver::class.java).setAction(ACTION).putExtra("type", type),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun nextAt(hour: Int, minute: Int): LocalDateTime {
        val now = LocalDateTime.now()
        val today = LocalDate.now().atTime(hour, minute)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    fun schedule(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val daily = pending(c, "daily", 1); val streak = pending(c, "streak", 2); val golden = pending(c, "golden", 3)
        am.cancel(daily); am.cancel(streak); am.cancel(golden)
        if (!enabled(c)) return
        // Kesin olmayan alarmlar: ek izin gerektirmez, pili korur
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, millis(nextAt(19, 0)), AlarmManager.INTERVAL_DAY, daily)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, millis(nextAt(20, 30)), AlarmManager.INTERVAL_DAY, streak)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(GoldenHour.nextStart().minusMinutes(5)), golden)
    }

    private fun ensureChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = c.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Hatırlatıcılar", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Günlük ödül, seri ve Altın Saat hatırlatmaları"
                })
        }
    }

    fun show(c: Context, id: Int, title: String, text: String) {
        val nmc = NotificationManagerCompat.from(c)
        if (!nmc.areNotificationsEnabled()) return
        ensureChannel(c)
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try { nmc.notify(id, n) } catch (e: SecurityException) { }
    }

    /** Alarm geldiğinde: koşul hâlâ geçerliyse bildirimi gösterir. */
    fun handle(c: Context, type: String?) {
        if (!enabled(c)) return
        when (type) {
            "daily" -> {
                val p = prefs(c)
                val rewardReady = p.getString("daily_last_claim", null) != LocalDate.now().toString()
                val questsLeft = Quests.today(c).count { !it.claimed }
                if (rewardReady || questsLeft > 0)
                    show(c, 101, "🎁 Ödüllerin seni bekliyor!",
                        if (rewardReady) "Günlük ödülün hazır ve $questsLeft görev seni bekliyor. Hadi bir oyun!" else "Bugün $questsLeft görev daha var, bonus sandığı kaçırma!")
            }
            "streak" -> if (Streak.atRisk(c))
                show(c, 102, "🔥 ${Streak.count(c)} günlük serin tehlikede!", "Bugün herhangi bir oyunda bir bölüm geç, serin devam etsin.")
            "golden" -> {
                show(c, 103, "✨ Altın Saat 5 dakika sonra!", "22:00–23:00 arası tüm coin kazançların iki katı. Hazır ol!")
                schedule(c) // bir sonraki Altın Saat için yeniden zamanla
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminders.schedule(context)
        else Reminders.handle(context, intent.getStringExtra("type"))
    }
}

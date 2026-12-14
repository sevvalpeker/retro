package com.miniplay.data

import android.content.Context
import com.miniplay.audio.Sfx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * SERİ 🔥
 *
 * Herhangi bir oyunda bir bölüm geçtiğin her gün seri bir gün uzar (aynı gün ikinci kez saymaz).
 * Bir gün atlarsan seri sıfırlanır. 3, 7, 14, 30, 60 ve 100 günde coin ödülü verilir.
 * Bölüm = Space Warrior'da seviye, Block Blaster/2048'de bölüm hedefi, Yılan'da 300 puan.
 */
object Streak {
    val milestones = mapOf(3 to 100, 7 to 300, 14 to 600, 30 to 1500, 60 to 3000, 100 to 6000)
    private fun prefs(c: Context) = c.getSharedPreferences(SaveFiles.MAIN, Context.MODE_PRIVATE)

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun last(c: Context): LocalDate? = prefs(c).getString("streak_last", null)?.let { LocalDate.parse(it) }

    /** Güncel seri (dün ya da bugün bölüm geçildiyse devam ediyor sayılır). */
    fun count(c: Context): Int {
        val l = last(c) ?: return 0
        val gap = ChronoUnit.DAYS.between(l, LocalDate.now())
        return if (gap <= 1) prefs(c).getInt("streak_count", 0) else 0
    }
    fun best(c: Context) = prefs(c).getInt("streak_best", 0)
    fun doneToday(c: Context) = last(c) == LocalDate.now()
    /** Seri var ama bugün henüz bölüm geçilmedi: gece yarısı bozulacak. */
    fun atRisk(c: Context) = count(c) > 0 && !doneToday(c)

    /** Bir bölüm geçildi. Dönen değer: seri bugün uzadıysa yeni seri, değilse null. */
    fun onStageCleared(c: Context): Int? {
        if (doneToday(c)) return null
        val newCount = count(c) + 1
        val p = prefs(c)
        p.edit().putString("streak_last", LocalDate.now().toString()).putInt("streak_count", newCount)
            .putInt("streak_best", maxOf(best(c), newCount)).apply()
        Stats.recordMax(c, "streak_best", newCount)
        val reward = milestones[newCount]
        if (reward != null) {
            // ödül ana ekranda alınır (coin VM'i burada yok)
            p.edit().putInt("streak_pending", p.getInt("streak_pending", 0) + reward).apply()
            Notify.post(Notice("🔥", "$newCount GÜNLÜK SERİ!", "Ödülün ana ekranda seni bekliyor", reward, 0xFFFF7043))
        } else {
            Notify.post(Notice("🔥", "SERİ DEVAM EDİYOR", "$newCount gün üst üste bölüm geçtin!", 0, 0xFFFF7043))
        }
        Sfx.play(Sfx.Sound.POWER_UP)
        _version.value++
        return newCount
    }

    fun pendingReward(c: Context) = prefs(c).getInt("streak_pending", 0)
    fun claimReward(c: Context, vm: CoinsViewModel): Int {
        val r = pendingReward(c); if (r <= 0) return 0
        prefs(c).edit().putInt("streak_pending", 0).apply()
        vm.addCoins(r); _version.value++
        return r
    }
}

/**
 * ALTIN SAAT ✨ — Cumartesi ve Pazar 22:00–23:00 arası tüm coin kazançları iki katı.
 */
object GoldenHour {
    const val HOUR = 22
    private fun isWeekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

    fun active(now: LocalDateTime = LocalDateTime.now()) = isWeekend(now.toLocalDate()) && now.hour == HOUR

    /** Aktifse bitişine, değilse bir sonraki başlangıca kalan dakika. */
    fun minutesLeft(now: LocalDateTime = LocalDateTime.now()) = ChronoUnit.MINUTES.between(now, if (active(now)) now.withHour(HOUR + 1).withMinute(0).withSecond(0) else nextStart(now))

    fun nextStart(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        var d = now.toLocalDate()
        repeat(8) {
            val start = d.atTime(HOUR, 0)
            if (isWeekend(d) && start.isAfter(now)) return start
            d = d.plusDays(1)
        }
        return now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.SATURDAY)).atTime(HOUR, 0)
    }
}

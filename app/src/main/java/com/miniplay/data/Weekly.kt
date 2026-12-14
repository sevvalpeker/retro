package com.miniplay.data

import android.content.Context
import com.miniplay.audio.Sfx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

/**
 * HAFTALIK ETKİNLİK
 *
 * Her hafta (Pazartesi–Pazar) farklı bir hedef: "Bu hafta Block Blaster'da toplam 50.000 puan topla" gibi.
 * Üç kademe: Bronz ve Gümüş coin verir; Altın kademe sadece o hafta alınabilen bir mağaza temasını
 * hediye eder (tema zaten sendeyse yerine 1.000 coin).
 */
enum class WeeklyKind(val emoji: String, val tiers: List<Int>) {
    POINTS_BLOCK("🧱", listOf(10_000, 30_000, 60_000)),
    POINTS_2048("🔢", listOf(15_000, 40_000, 80_000)),
    POINTS_SPACE("🚀", listOf(20_000, 60_000, 150_000)),
    POINTS_SNAKE("🐍", listOf(1_500, 4_000, 9_000)),
    SPACE_LEVELS("🛰", listOf(15, 40, 90)),
    GAMES("🎮", listOf(10, 25, 50)),
    BIG_MOVES("💫", listOf(10, 30, 60));

    fun title(target: Int) = when (this) {
        POINTS_BLOCK -> "Block Blaster'da toplam ${fmtN(target)} puan topla"
        POINTS_2048 -> "2048'de toplam ${fmtN(target)} puan topla"
        POINTS_SPACE -> "Space Warrior'da toplam ${fmtN(target)} puan topla"
        POINTS_SNAKE -> "Yılan'da toplam ${fmtN(target)} puan topla"
        SPACE_LEVELS -> "Space Warrior'da toplam $target seviye geç"
        GAMES -> "Toplam $target oyun bitir"
        BIG_MOVES -> "Toplam $target 'HARİKA' hamle yap"
    }

    companion object {
        fun pointsFor(game: String) = when (game) {
            GameIds.BLOCK -> POINTS_BLOCK; GameIds.G2048 -> POINTS_2048; GameIds.SPACE -> POINTS_SPACE; else -> POINTS_SNAKE
        }
    }
}

private fun fmtN(n: Int) = "%,d".format(n).replace(',', '.')

object Weekly {
    val tierCoins = listOf(150, 400)
    const val GOLD_FALLBACK = 1000
    private fun prefs(c: Context) = c.getSharedPreferences(SaveFiles.WEEKLY, Context.MODE_PRIVATE)

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun weekNo(d: LocalDate = LocalDate.now()) = d.get(IsoFields.WEEK_BASED_YEAR) * 100 + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

    fun kind(d: LocalDate = LocalDate.now()) = WeeklyKind.entries[(weekNo(d) * 7919).mod(WeeklyKind.entries.size)]

    /** Bu haftanın ödül teması (mağaza temalarından sırayla). */
    fun rewardTheme(d: LocalDate = LocalDate.now()): ColorTheme {
        val shop = Themes.all.filter { it.price > 0 && !it.exclusive }
        return shop[weekNo(d).mod(shop.size)]
    }

    fun daysLeft(): Int {
        val today = LocalDate.now()
        return today.until(today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))).days
    }

    private fun ensureWeek(c: Context) {
        val w = weekNo()
        if (prefs(c).getInt("week", 0) != w) prefs(c).edit().clear().putInt("week", w).apply()
    }

    fun progress(c: Context): Int { ensureWeek(c); return prefs(c).getInt("progress", 0) }
    fun claimed(c: Context, tier: Int): Boolean { ensureWeek(c); return prefs(c).getBoolean("claimed_$tier", false) }
    fun ready(c: Context, tier: Int) = !claimed(c, tier) && progress(c) >= kind().tiers[tier]

    fun add(c: Context, k: WeeklyKind, amount: Int) {
        if (amount <= 0 || k != kind()) return
        ensureWeek(c)
        val old = prefs(c).getInt("progress", 0)
        val new = old + amount
        prefs(c).edit().putInt("progress", new).apply()
        kind().tiers.forEachIndexed { i, t ->
            if (old < t && new >= t) {
                Sfx.play(Sfx.Sound.POWER_UP)
                Notify.post(Notice("🗓", "HAFTALIK ETKİNLİK", "${listOf("Bronz", "Gümüş", "Altın")[i]} kademe açıldı!", 0, 0xFF40C4FF))
            }
        }
        _version.value++
    }

    /** Kademe ödülünü verir. Dönen metin ekranda gösterilir. */
    fun claim(c: Context, vm: CoinsViewModel, tier: Int): String? {
        if (!ready(c, tier)) return null
        prefs(c).edit().putBoolean("claimed_$tier", true).apply()
        _version.value++
        return if (tier < 2) { vm.addCoins(tierCoins[tier]); "+${tierCoins[tier]} coin" }
        else {
            val t = rewardTheme()
            if (Cosmetics.ownsTheme(c, t)) { vm.addCoins(GOLD_FALLBACK); "+$GOLD_FALLBACK coin" }
            else { Cosmetics.grantTheme(c, t); "${t.emoji} ${t.name} teması senin!" }
        }
    }
}

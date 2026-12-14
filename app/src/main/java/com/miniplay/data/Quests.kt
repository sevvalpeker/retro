package com.miniplay.data

import android.content.Context
import com.miniplay.audio.Sfx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import kotlin.random.Random

/**
 * GÜNLÜK GÖREVLER
 *
 * Her gün 3 görev: 1) oyun oyna, 2) bir oyunda belirli puana ulaş, 3) değişen bir meydan okuma
 * (rekor kır, satır sil, taş yap...). Görevler tarihe göre seçilir: aynı gün hep aynı görevler.
 * Tamamlanan görevin ödülü ana ekrandan "AL" ile alınır; üçü de alınınca bonus sandık açılır.
 */
enum class QuestKind(val emoji: String, val maxType: Boolean) {
    PLAY("🎮", false),
    SCORE_2048("🔢", true),
    SCORE_BLOCK("🧱", true),
    SCORE_SPACE("🚀", true),
    SCORE_SNAKE("🐍", true),
    RECORD("🏆", false),
    LINES("🧹", false),
    TILE("💠", true),
    COMBO("🔥", true),
    BIG_MOVE("💫", false),
    SPACE_LEVEL("🛰", true);

    fun title(target: Int) = when (this) {
        PLAY -> "$target oyun oyna"
        SCORE_2048 -> "2048'de $target puana ulaş"
        SCORE_BLOCK -> "Block Blaster'da $target puana ulaş"
        SCORE_SPACE -> "Space Warrior'da $target puana ulaş"
        SCORE_SNAKE -> "Yılan'da $target puana ulaş"
        RECORD -> "Herhangi bir oyunda rekor kır"
        LINES -> "Block Blaster'da $target satır/sütun sil"
        TILE -> "2048'de $target taşını yap"
        COMBO -> "Block Blaster'da x$target kombo yap"
        BIG_MOVE -> "$target kez 'HARİKA' hamle yap"
        SPACE_LEVEL -> "Space Warrior'da $target. seviyeyi geç"
    }

    companion object {
        fun scoreFor(game: String) = when (game) { GameIds.SPACE -> SCORE_SPACE; GameIds.BLOCK -> SCORE_BLOCK; GameIds.SNAKE -> SCORE_SNAKE; else -> SCORE_2048 }
    }
}

data class Quest(val kind: QuestKind, val target: Int, val reward: Int) {
    val title get() = kind.title(target)
}

data class QuestState(val quest: Quest, val progress: Int, val claimed: Boolean) {
    val done get() = progress >= quest.target
}

object Quests {
    const val BONUS = 150
    private const val PREFS = "MiniPlayQuests"
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _version = MutableStateFlow(0)
    /** Görev durumu her değiştiğinde artar (ana ekran yeniden çizsin). */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Bugünün görevleri (tarih tohumu ile sabit). */
    fun questsFor(day: LocalDate): List<Quest> {
        val r = Random(day.toEpochDay() * 31 + 7)
        val play = Quest(QuestKind.PLAY, listOf(3, 5, 5, 7).random(r), 50)
        val score = when (r.nextInt(4)) {
            0 -> Quest(QuestKind.SCORE_2048, listOf(2000, 3000, 5000).random(r), 70)
            1 -> Quest(QuestKind.SCORE_BLOCK, listOf(1500, 2500, 4000).random(r), 70)
            2 -> Quest(QuestKind.SCORE_SNAKE, listOf(200, 300, 500).random(r), 70)
            else -> Quest(QuestKind.SCORE_SPACE, listOf(5000, 10000, 20000).random(r), 70)
        }
        val challenges = listOf(
            Quest(QuestKind.RECORD, 1, 100), Quest(QuestKind.RECORD, 1, 100),   // "rekor kır" daha sık gelsin
            Quest(QuestKind.LINES, listOf(25, 40).random(r), 60),
            Quest(QuestKind.TILE, listOf(256, 512).random(r), 80),
            Quest(QuestKind.COMBO, listOf(4, 6).random(r), 70),
            Quest(QuestKind.BIG_MOVE, listOf(3, 5).random(r), 70),
            Quest(QuestKind.SPACE_LEVEL, listOf(5, 10).random(r), 80)
        )
        return listOf(play, score, challenges.random(r))
    }

    /** Gün değiştiyse ilerlemeyi sıfırlar. */
    private fun ensureToday(c: Context) {
        val today = LocalDate.now().toString()
        val p = prefs(c)
        if (p.getString("day", null) != today) {
            p.edit().clear().putString("day", today).apply()
        }
    }

    fun today(c: Context): List<QuestState> {
        ensureToday(c)
        val p = prefs(c)
        return questsFor(LocalDate.now()).mapIndexed { i, q -> QuestState(q, p.getInt("p$i", 0), p.getBoolean("c$i", false)) }
    }

    fun bonusClaimed(c: Context) = run { ensureToday(c); prefs(c).getBoolean("bonus", false) }
    fun bonusReady(c: Context) = !bonusClaimed(c) && today(c).all { it.claimed }

    private fun update(c: Context, kind: QuestKind, f: (old: Int) -> Int) {
        ensureToday(c)
        val p = prefs(c)
        questsFor(LocalDate.now()).forEachIndexed { i, q ->
            if (q.kind != kind) return@forEachIndexed
            val old = p.getInt("p$i", 0)
            val new = f(old).coerceAtMost(q.target)
            if (new != old) {
                p.edit().putInt("p$i", new).apply()
                if (old < q.target && new >= q.target) {
                    Sfx.play(Sfx.Sound.POWER_UP)
                    Notify.post(Notice("🎯", "GÜNLÜK GÖREV TAMAMLANDI", q.title, q.reward, 0xFF69F0AE))
                }
                _version.value++
            }
        }
    }

    /** Sayılan görevler (oyun sayısı, rekor, silinen satır...). */
    fun add(c: Context, kind: QuestKind, amount: Int) { if (amount > 0) update(c, kind) { it + amount } }

    /** En yüksek değer görevleri (puan, taş, kombo, seviye). */
    fun reportMax(c: Context, kind: QuestKind, value: Int) = update(c, kind) { maxOf(it, value) }

    /** Tamamlanan görevin ödülünü verir. */
    fun claim(c: Context, coinsVm: CoinsViewModel, index: Int): Int {
        val st = today(c).getOrNull(index) ?: return 0
        if (!st.done || st.claimed) return 0
        prefs(c).edit().putBoolean("c$index", true).apply()
        coinsVm.addCoins(st.quest.reward)
        Stats.inc(c, "quests_done")
        if (today(c).all { it.claimed }) Stats.setFlag(c, "quest_perfect_day")
        _version.value++
        Achievements.evaluate(c, coinsVm)
        return st.quest.reward
    }

    fun claimBonus(c: Context, coinsVm: CoinsViewModel): Int {
        if (!bonusReady(c)) return 0
        prefs(c).edit().putBoolean("bonus", true).apply()
        coinsVm.addCoins(BONUS)
        _version.value++
        return BONUS
    }
}

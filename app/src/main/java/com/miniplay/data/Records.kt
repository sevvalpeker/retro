package com.miniplay.data

import android.content.Context
import java.util.Base64
import java.time.LocalDate
import kotlin.math.sqrt

/**
 * REKABET SİSTEMİ
 *
 * - Records: her oyun için kişisel en iyi 10 skor tablosu (tarihli).
 * - Profile: oyuncu adı, avatarı, unvanı ve seviyesi.
 * - Arkadaşlar: sunucu olmadan karşılaştırma. Her oyuncunun bir "oyuncu kodu" vardır (adı, avatarı,
 *   rekorları ve rozet sayısı içinde). Kodu arkadaşına gönderirsin, o da profiline ekler; böylece
 *   rekorlarınız yan yana karşılaştırılır. Kod yeniden eklenince bilgiler güncellenir.
 */
data class ScoreEntry(val score: Int, val date: String)

object Records {
    private const val PREFS = "MiniPlayRecords"
    private const val MAX = 10
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun top(c: Context, game: String): List<ScoreEntry> =
        prefs(c).getString("top_$game", "").orEmpty().split(";").filter { it.isNotBlank() }.mapNotNull {
            val p = it.split("|"); p.getOrNull(0)?.toIntOrNull()?.let { s -> ScoreEntry(s, p.getOrElse(1) { "" }) }
        }

    /** Son 30 oyunun skorları (eskiden yeniye) – profildeki gelişim grafiği için. */
    fun history(c: Context, game: String): List<Int> =
        prefs(c).getString("hist_$game", "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }

    /** Skoru tabloya ekler. [replaceLast]: aynı oyunun devamıysa önceki kaydının yerine geçer. */
    fun add(c: Context, game: String, score: Int, replaceLast: Boolean) {
        if (score <= 0) return
        val p = prefs(c)
        val hist = history(c, game).toMutableList()
        if (replaceLast && hist.isNotEmpty()) hist.removeAt(hist.lastIndex)
        hist.add(score)
        p.edit().putString("hist_$game", hist.takeLast(30).joinToString(",")).apply()
        val list = top(c, game).toMutableList()
        if (replaceLast) {
            val last = p.getString("last_$game", null)
            val idx = list.indexOfFirst { "${it.score}|${it.date}" == last }
            if (idx >= 0) list.removeAt(idx)
        }
        val entry = ScoreEntry(score, LocalDate.now().toString())
        list.add(entry)
        val trimmed = list.sortedByDescending { it.score }.take(MAX)
        p.edit()
            .putString("top_$game", trimmed.joinToString(";") { "${it.score}|${it.date}" })
            .putString("last_$game", "${entry.score}|${entry.date}")
            .apply()
    }
}

data class Friend(val name: String, val avatar: String, val bests: Map<String, Int>, val badges: Int, val level: Int, val code: String, val frame: ProfileFrame = ProfileFrame.NONE)

object Profile {
    private const val PREFS = "MiniPlayProfile"
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val avatars = listOf(
        "🧑‍🚀", "👾", "🤖", "👻", "🦊", "🐼", "🐯", "🦁", "🐨", "🐸", "🐙", "🐧", "🐱", "🐶", "🐰", "🐻",
        "🦄", "🐲", "🦋", "🐝", "🌸", "🌈", "⭐", "🔥", "💎", "🎀", "🍓", "🍩", "🎮", "⚽", "🎸", "👑"
    )
    /** Seçili çerçeve (kilidi açık değilse sade). */
    fun frame(c: Context) = ProfileFrame.of(prefs(c).getString("frame", null)).takeIf { it.unlocked(c) } ?: ProfileFrame.NONE
    fun setFrame(c: Context, f: ProfileFrame) { if (f.unlocked(c)) prefs(c).edit().putString("frame", f.name).apply() }

    fun name(c: Context) = prefs(c).getString("name", null) ?: "Oyuncu"
    fun avatar(c: Context) = prefs(c).getString("avatar", null) ?: "🧑‍🚀"
    /** Seçili unvan: kazanılmış bir rozetin adı. */
    fun title(c: Context): String? = prefs(c).getString("title", null)

    fun save(c: Context, name: String, avatar: String) {
        val clean = name.replace("|", "").replace(";", "").trim().take(16).ifBlank { "Oyuncu" }
        prefs(c).edit().putString("name", clean).putString("avatar", avatar).apply()
        Stats.setFlag(c, "profile_named")
    }
    fun setTitle(c: Context, title: String?) = prefs(c).edit().putString("title", title).apply()

    /** Deneyim: oynanan puanlar + rozetler + görevler. */
    fun xp(c: Context): Int {
        val points = GameIds.all.sumOf { Stats.total(c, it) } / 100
        return (points + Achievements.unlockedCount(c) * 60 + Stats.max(c, "quests_done") * 25).toInt()
    }
    fun level(xp: Int) = (sqrt(xp / 40.0)).toInt() + 1
    fun xpForLevel(level: Int) = (level - 1) * (level - 1) * 40

    // --- Oyuncu kodu ---
    fun myCode(c: Context): String {
        val raw = listOf(
            name(c), avatar(c),
            Stats.best(c, GameIds.SPACE), Stats.best(c, GameIds.BLOCK), Stats.best(c, GameIds.G2048),
            Achievements.unlockedCount(c), level(xp(c)), Stats.best(c, GameIds.SNAKE), frame(c).name
        ).joinToString("|")
        return "MP-" + Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray())
    }

    fun parse(code: String): Friend? = try {
        val t = code.trim().substringAfter("MP-", "")
        val p = String(Base64.getUrlDecoder().decode(t.trimEnd('='))).split("|")
        if (p.size < 7) null else Friend(
            name = p[0].take(16), avatar = p[1].take(4),
            bests = mapOf(GameIds.SPACE to p[2].toInt(), GameIds.BLOCK to p[3].toInt(), GameIds.G2048 to p[4].toInt(),
                GameIds.SNAKE to (p.getOrNull(7)?.toIntOrNull() ?: 0)),
            badges = p[5].toInt(), level = p[6].toInt(), code = code.trim(), frame = ProfileFrame.of(p.getOrNull(8))
        )
    } catch (e: Exception) { null }

    fun friends(c: Context): List<Friend> =
        prefs(c).getString("friends", "").orEmpty().split("\n").filter { it.isNotBlank() }.mapNotNull { parse(it) }

    /** Arkadaşı ekler; aynı isimde biri varsa bilgilerini günceller. */
    fun addFriend(c: Context, code: String): Friend? {
        val f = parse(code) ?: return null
        val list = friends(c).filter { it.name != f.name } + f
        prefs(c).edit().putString("friends", list.joinToString("\n") { it.code }).apply()
        Stats.setFlag(c, "added_friend")
        return f
    }

    fun removeFriend(c: Context, f: Friend) {
        val list = friends(c).filter { it.code != f.code }
        prefs(c).edit().putString("friends", list.joinToString("\n") { it.code }).apply()
    }
}

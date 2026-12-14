package com.miniplay.data

import android.content.Context

/**
 * PROFİL ÇERÇEVELERİ
 * Avatarın etrafındaki çerçeve. Bazıları rozet/seri başarısıyla açılır, bazıları mağazadan alınır.
 * Arkadaş kodunda da taşınır: arkadaşların senin çerçeveni görür.
 */
enum class ProfileFrame(
    val emoji: String, val title: String, val desc: String,
    val colors: List<Long>, val price: Int = 0, val animated: Boolean = false,
    private val condition: (Context) -> Boolean = { true }
) {
    NONE("⭕", "Sade", "Herkese açık", listOf(0xFFFFFFFF, 0xFFDDE5FF)),
    BRONZE("🥉", "Bronz", "10 rozet topla", listOf(0xFFE3A06B, 0xFF8B5A2B), condition = { Achievements.unlockedCount(it) >= 10 }),
    SILVER("🥈", "Gümüş", "20 rozet topla", listOf(0xFFF5F5F5, 0xFF9E9E9E), condition = { Achievements.unlockedCount(it) >= 20 }),
    GOLD("🥇", "Altın", "30 rozet topla", listOf(0xFFFFE082, 0xFFFFB300), condition = { Achievements.unlockedCount(it) >= 30 }),
    FLAME("🔥", "Alev", "7 günlük seri yap", listOf(0xFFFFD180, 0xFFFF6D00, 0xFFDD2C00), animated = true, condition = { Stats.max(it, "streak_best") >= 7 }),
    CANDY("🍬", "Şeker", "Mağazadan al", listOf(0xFFFF8FAB, 0xFF8EDDC4, 0xFFFFD27A), price = 500),
    RAINBOW("🌈", "Gökkuşağı", "Mağazadan al", listOf(0xFFFF5252, 0xFFFFD740, 0xFF69F0AE, 0xFF40C4FF, 0xFFE040FB), price = 900, animated = true),
    LEGEND("👑", "Efsane", "Bir efsanevi rozet kazan", listOf(0xFFFFF59D, 0xFFFF6F00, 0xFFD500F9, 0xFFFFF59D), animated = true,
        condition = { c -> Achievement.entries.any { it.rarity == Rarity.LEGENDARY && Achievements.isUnlocked(c, it) } });

    fun unlocked(c: Context) = if (price > 0) c.getSharedPreferences("MiniPlayProfile", Context.MODE_PRIVATE).getBoolean("frame_$name", false) else condition(c)

    fun buy(c: Context, vm: CoinsViewModel): Boolean {
        if (price == 0 || unlocked(c)) return unlocked(c)
        if (!vm.spendCoins(price)) return false
        c.getSharedPreferences("MiniPlayProfile", Context.MODE_PRIVATE).edit().putBoolean("frame_$name", true).apply()
        Stats.setFlag(c, "bought_item")
        return true
    }

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: NONE
    }
}

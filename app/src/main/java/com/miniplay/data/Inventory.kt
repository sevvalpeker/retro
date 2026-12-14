package com.miniplay.data

import android.content.Context

/**
 * Mağazada satılan ürünler. Her ürün, ilgili oyunun kendi kayıt dosyasındaki sayacı artırır;
 * oyun bir sonraki açılışta bu sayıyı okur. (Default değerler oyunların kendi varsayılanlarıyla aynı olmalı.)
 */
enum class ShopItem(
    val game: String,
    val emoji: String,
    val title: String,
    val description: String,
    val price: Int,
    val prefsName: String,
    val key: String,
    val defaultCount: Int
) {
    // --- SPACE WARRIOR (sonraki oyunun başında eklenir) ---
    SW_NUKE("Space Warrior", "💣", "Bomba", "Ekrandaki tüm düşmanları yok eder. Sonraki oyuna +1.", 100, "SpaceWarriorProSave", "bonus_nuke", 0),
    SW_LASER("Space Warrior", "⚡", "Mega Lazer", "3 saniyelik dev lazer. Sonraki oyuna +1.", 80, "SpaceWarriorProSave", "bonus_laser", 0),
    SW_FREEZE("Space Warrior", "⏱", "Zaman Dondurma", "Düşmanları 4 saniye yavaşlatır. Sonraki oyuna +1.", 60, "SpaceWarriorProSave", "bonus_freeze", 0),

    // --- BLOCK BLASTER ---
    BB_C4("Block Blaster", "🧨", "C4 Patlayıcı", "3x3 alanı patlatır.", 60, "BlockBlastProXSave", "dyn", 5),
    BB_ROW("Block Blaster", "🌊", "Tsunami", "Bir satırı tamamen siler.", 50, "BlockBlastProXSave", "rowB", 5),
    BB_COL("Block Blaster", "⚡", "Yıldırım", "Bir sütunu tamamen siler.", 50, "BlockBlastProXSave", "colB", 5),

    // --- 2048 ---
    G2048_HAMMER("2048 Pro", "🔨", "Çekiç", "Tek bir taşı kırar.", 40, "Game2048ProSave", "hammer", 10),
    G2048_DYNAMITE("2048 Pro", "💣", "Dinamit", "Artı şeklinde 5 taşı patlatır.", 80, "Game2048ProSave", "dynamite", 3);
}

object Inventory {
    fun count(context: Context, item: ShopItem): Int =
        context.getSharedPreferences(item.prefsName, Context.MODE_PRIVATE).getInt(item.key, item.defaultCount)

    fun add(context: Context, item: ShopItem, amount: Int = 1) {
        val prefs = context.getSharedPreferences(item.prefsName, Context.MODE_PRIVATE)
        prefs.edit().putInt(item.key, prefs.getInt(item.key, item.defaultCount) + amount).apply()
    }

    /** Coin yeterliyse düşer ve ürünü ekler. */
    fun buy(context: Context, coinsVm: CoinsViewModel, item: ShopItem): Boolean {
        if (!coinsVm.spendCoins(item.price)) return false
        add(context, item)
        return true
    }
}

/** Oyun sonunda "coin ile devam" fiyatı: her devamda artar (100, 200, 300...). */
fun continueCost(continuesUsed: Int): Int = 100 * (continuesUsed + 1)

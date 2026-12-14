package com.miniplay.data

import android.content.Context

/*
 * SPACE WARRIOR HANGARI
 *
 * Coin'le alınan kalıcı geliştirmeler (her oyunda geçerli) ve farklı gemi modelleri.
 * 1000 seviyelik oyunda ilerleme hissi buradan gelir: her ölüm sonrası biraz daha güçlü dönülür.
 */
enum class Upgrade(val emoji: String, val title: String, val desc: String, val maxLevel: Int, val baseCost: Int) {
    HULL("🛡", "Gövde Zırhı", "Her seviye +15 can", 10, 150),
    DAMAGE("💥", "Hasar", "Her seviye +%8 hasar", 10, 250),
    RATE("⚡", "Atış Hızı", "Her seviye %6 daha hızlı ateş", 5, 250),
    CANNON("🔫", "Başlangıç Silahı", "Oyuna daha yüksek silah seviyesiyle başla", 3, 500),
    BARRIER("🔰", "Arka Kalkan", "Her seviye +15 arka kalkan", 5, 200),
    POWER("⏳", "Güç Süresi", "Süreli güçler her seviye +1,5 sn uzun sürer", 5, 200);

    /** Bir sonraki seviyenin fiyatı: 1., 2., 3. seviye... giderek pahalanır. */
    fun cost(current: Int) = baseCost * (current + 1) * (current + 2) / 2
}

enum class ShipModel(
    val emoji: String, val title: String, val desc: String, val price: Int,
    val hpMul: Float, val fireMul: Float, val dmgMul: Float, val tint: Long?
) {
    LIGHTWING("✈️", "Işık Kanadı", "Dengeli klasik gemi.", 0, 1f, 1f, 1f, null),
    BOLT("⚡", "Şimşek", "Çok hızlı ateş eder ama canı az.", 1500, 0.8f, 0.7f, 0.9f, 0xFFFFEB3B),
    TITAN("🛡", "Titan", "Çok dayanıklı, ateşi yavaş ama sert.", 2000, 1.6f, 1.25f, 1.15f, 0xFFFF7043),
    PHANTOM("👻", "Hayalet", "Mermileri çok güçlü.", 3000, 0.9f, 1f, 1.35f, 0xFFB388FF),
    NOVA("🌟", "Nova", "Her konuda daha iyi: efsane gemi.", 6000, 1.25f, 0.85f, 1.25f, 0xFF18FFFF)
}

object Hangar {
    private fun prefs(c: Context) = c.getSharedPreferences(SaveFiles.HANGAR, Context.MODE_PRIVATE)

    fun level(c: Context, u: Upgrade) = prefs(c).getInt("up_${u.name}", 0)

    fun buyUpgrade(c: Context, vm: CoinsViewModel, u: Upgrade): Boolean {
        val lv = level(c, u)
        if (lv >= u.maxLevel || !vm.spendCoins(u.cost(lv))) return false
        prefs(c).edit().putInt("up_${u.name}", lv + 1).apply()
        Stats.setFlag(c, "bought_item")
        return true
    }

    fun ownsShip(c: Context, s: ShipModel) = s.price == 0 || prefs(c).getBoolean("ship_${s.name}", false)
    fun ship(c: Context) = ShipModel.entries.firstOrNull { it.name == prefs(c).getString("ship", null) }?.takeIf { ownsShip(c, it) } ?: ShipModel.LIGHTWING
    fun selectShip(c: Context, s: ShipModel) { if (ownsShip(c, s)) prefs(c).edit().putString("ship", s.name).apply() }
    fun buyShip(c: Context, vm: CoinsViewModel, s: ShipModel): Boolean {
        if (ownsShip(c, s)) return true
        if (!vm.spendCoins(s.price)) return false
        prefs(c).edit().putBoolean("ship_${s.name}", true).putString("ship", s.name).apply()
        Stats.setFlag(c, "bought_item")
        return true
    }

    // --- Oyun motorunun okuduğu değerler ---
    fun maxHp(c: Context) = ((100 + level(c, Upgrade.HULL) * 15) * ship(c).hpMul).toInt()
    fun fireRateMs(c: Context) = (150L * (1f - 0.06f * level(c, Upgrade.RATE)) * ship(c).fireMul).toLong().coerceAtLeast(55L)
    fun damageMul(c: Context) = (1f + 0.08f * level(c, Upgrade.DAMAGE)) * ship(c).dmgMul
    fun startGun(c: Context) = 1 + level(c, Upgrade.CANNON)
    fun barrierMax(c: Context) = 100 + level(c, Upgrade.BARRIER) * 15
    fun buffTime(c: Context) = 8f + level(c, Upgrade.POWER) * 1.5f
}

/** Uygulamanın tüm kayıt dosyaları ("Verileri sıfırla" hepsini temizler). */
object SaveFiles {
    const val MAIN = "MiniPlaySave"
    const val HANGAR = "MiniPlayHangar"
    const val WEEKLY = "MiniPlayWeekly"
    const val BB_DAILY = "BlockBlastDailySave"
    const val SNAKE = "SnakeSave"
    const val INBOX = "MiniPlayInbox"
    val ALL = listOf(
        MAIN, "MiniPlayStats", "MiniPlayQuests", "MiniPlayRecords", "MiniPlayProfile", "MiniPlayCosmetics",
        HANGAR, WEEKLY, BB_DAILY, SNAKE, INBOX, "SpaceWarriorProSave", "BlockBlastProXSave", "Game2048ProSave"
    )
}

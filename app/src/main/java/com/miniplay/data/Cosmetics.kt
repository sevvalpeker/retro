package com.miniplay.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/*
 * KİŞİSELLEŞTİRME
 *
 * Renk temaları Block Blaster ve 2048'in arka planını, tahtasını ve blok/taş renklerini belirler.
 * Her yeni oyunda sahip olunan temalardan rastgele biri gelir:
 *   - Oyunun bölüm hedefine ulaşırsan (bölümü geçersen) o renk seninle kalır.
 *   - Bölümü geçemeden kaybedersen yeni oyunda renk değişir.
 * Ücretsiz temalar: bebek pembesi, bebek mavisi, koyu yeşil, saks mavisi, koyu pembe, lavanta, gece neonu.
 * Mağazada ek temalar, tahta stilleri, hareketli arka planlar ve özel efektler satılır.
 */

class ColorTheme(
    val id: String,
    val name: String,
    val emoji: String,
    val price: Int,
    /** Arka plan geçişi: üst, orta, alt. */
    val bg: List<Color>,
    val glow1: Color,
    val glow2: Color,
    val accent: Color,
    /** 7 blok rengi (Block Blaster) – 2048 taşları da bunlardan türetilir. */
    val blocks: List<Color>,
    val exclusive: Boolean = false
) {
    /** Blok paleti: (açık üst ton, koyu alt ton). 0 = boş, 1..7 renkler, 8 = engel bloğu. */
    val palette: List<Pair<Color, Color>> = listOf(Color.White to Color.White) +
        blocks.map { lerp(it, Color.White, 0.28f) to lerp(it, Color.Black, 0.16f) } +
        (lerp(bg[1], Color(0xFF6B7088), 0.6f) to lerp(bg[2], Color(0xFF363A52), 0.5f))
}

private fun c(v: Long) = Color(v)

object Themes {
    val all = listOf(
        ColorTheme("bebek_pembe", "Bebek Pembesi", "🎀", 0,
            listOf(c(0xFFF8BBD0), c(0xFFE68AAE), c(0xFF7A2E55)), c(0x88FFFFFF), c(0x66FF80AB), c(0xFFFF4F9A),
            listOf(c(0xFFE91E63), c(0xFFAB47BC), c(0xFF42A5F5), c(0xFF26A69A), c(0xFFFFA726), c(0xFFEF5350), c(0xFF7E57C2))),
        ColorTheme("bebek_mavi", "Bebek Mavisi", "🍼", 0,
            listOf(c(0xFFB3E5FC), c(0xFF7CC0EA), c(0xFF234E7A)), c(0x88FFFFFF), c(0x6681D4FA), c(0xFF29B6F6),
            listOf(c(0xFF1E88E5), c(0xFF00ACC1), c(0xFF7E57C2), c(0xFFEC407A), c(0xFFFFB300), c(0xFF43A047), c(0xFF5C6BC0))),
        ColorTheme("koyu_yesil", "Koyu Yeşil", "🌲", 0,
            listOf(c(0xFF1F6B2A), c(0xFF0F3D17), c(0xFF041206)), c(0x5566BB6A), c(0x44A5D6A7), c(0xFF69F0AE),
            listOf(c(0xFF00E676), c(0xFFFFEB3B), c(0xFFFF7043), c(0xFF26C6DA), c(0xFFF48FB1), c(0xFFB2FF59), c(0xFF80CBC4))),
        ColorTheme("saks_mavi", "Saks Mavisi", "💙", 0,
            listOf(c(0xFF2F6FD6), c(0xFF0047AB), c(0xFF00163D)), c(0x5564B5F6), c(0x44FFD54F), c(0xFFFFD54F),
            listOf(c(0xFFFFD54F), c(0xFFFF8A65), c(0xFF4DD0E1), c(0xFFF06292), c(0xFFAED581), c(0xFFBA68C8), c(0xFFB3E5FC))),
        ColorTheme("koyu_pembe", "Koyu Pembe", "💗", 0,
            listOf(c(0xFFD81B60), c(0xFF880E4F), c(0xFF2E0318)), c(0x55FF80AB), c(0x44FFD54F), c(0xFFFF80AB),
            listOf(c(0xFFFF80AB), c(0xFFFFD54F), c(0xFF80DEEA), c(0xFFB388FF), c(0xFFFFAB91), c(0xFFCCFF90), c(0xFFF8BBD0))),
        ColorTheme("lavanta", "Lavanta", "💜", 0,
            listOf(c(0xFFD1C4E9), c(0xFF9575CD), c(0xFF35225E)), c(0x77FFFFFF), c(0x55B39DDB), c(0xFFB388FF),
            listOf(c(0xFF7E57C2), c(0xFFEC407A), c(0xFF26A69A), c(0xFFFFB74D), c(0xFF42A5F5), c(0xFFF06292), c(0xFF9CCC65))),
        ColorTheme("gece", "Gece Neonu", "🌌", 0,
            listOf(c(0xFF150C33), c(0xFF0B0820), c(0xFF05040C)), c(0x557B3DF0), c(0x4013B4C8), c(0xFFB47CFF),
            listOf(c(0xFFFF4F7B), c(0xFF4590FA), c(0xFF3AD982), c(0xFFFF9E47), c(0xFF9D64F7), c(0xFF31D4D8), c(0xFFF075CB))),

        // --- Mağaza temaları ---
        ColorTheme("gun_batimi", "Gün Batımı", "🌅", 300,
            listOf(c(0xFFFF8A65), c(0xFFC62828), c(0xFF2A0E24)), c(0x66FFCC80), c(0x55FF4081), c(0xFFFFAB40),
            listOf(c(0xFFFFD54F), c(0xFFFF7043), c(0xFFEC407A), c(0xFFAB47BC), c(0xFF26C6DA), c(0xFFFFF176), c(0xFFFF8A80))),
        ColorTheme("okyanus", "Okyanus", "🌊", 300,
            listOf(c(0xFF00ACC1), c(0xFF006064), c(0xFF001A24)), c(0x5580DEEA), c(0x4400E5FF), c(0xFF18FFFF),
            listOf(c(0xFF18FFFF), c(0xFF64FFDA), c(0xFF448AFF), c(0xFFFFD740), c(0xFFFF6E40), c(0xFFEA80FC), c(0xFFB9F6CA))),
        ColorTheme("mint", "Şeker Mint", "🍬", 400,
            listOf(c(0xFFB2F5EA), c(0xFF4DB6AC), c(0xFF174B47)), c(0x77FFFFFF), c(0x55FF80AB), c(0xFFFF80AB),
            listOf(c(0xFFFF80AB), c(0xFF26A69A), c(0xFFFFB74D), c(0xFF7986CB), c(0xFFE57373), c(0xFF4FC3F7), c(0xFFAED581))),
        ColorTheme("kiraz", "Kiraz Çiçeği", "🌸", 400,
            listOf(c(0xFFFFCDD2), c(0xFFE57373), c(0xFF4E1621)), c(0x77FFFFFF), c(0x55F8BBD0), c(0xFFFF8A80),
            listOf(c(0xFFD81B60), c(0xFFFFFFFF), c(0xFF8E24AA), c(0xFF66BB6A), c(0xFFFFA000), c(0xFF5C6BC0), c(0xFFFF7043))),
        ColorTheme("zumrut", "Zümrüt", "💎", 500,
            listOf(c(0xFF00897B), c(0xFF004D40), c(0xFF00110D)), c(0x5564FFDA), c(0x44FFD54F), c(0xFF64FFDA),
            listOf(c(0xFF64FFDA), c(0xFFFFD54F), c(0xFF69F0AE), c(0xFF40C4FF), c(0xFFFF8A80), c(0xFFE1BEE7), c(0xFFFFFFFF))),
        ColorTheme("kahve", "Sütlü Kahve", "☕", 350,
            listOf(c(0xFFBCAAA4), c(0xFF795548), c(0xFF24140E)), c(0x66FFE0B2), c(0x44D7CCC8), c(0xFFFFCC80),
            listOf(c(0xFFFFCC80), c(0xFFA1887F), c(0xFFEF9A9A), c(0xFF80CBC4), c(0xFFFFF59D), c(0xFF90A4AE), c(0xFFCE93D8))),
        ColorTheme("neon", "Siber Neon", "⚡", 600,
            listOf(c(0xFF240046), c(0xFF10002B), c(0xFF000000)), c(0x66FF00E5), c(0x5500F5FF), c(0xFF00F5FF),
            listOf(c(0xFFFF00E5), c(0xFF00F5FF), c(0xFF76FF03), c(0xFFFFEA00), c(0xFFFF3D00), c(0xFF651FFF), c(0xFF1DE9B6))),
        ColorTheme("altin", "Efsane Altın", "👑", 0,
            listOf(c(0xFF4A3500), c(0xFF1C1400), c(0xFF000000)), c(0x66FFD54F), c(0x44FFF8E1), c(0xFFFFD54F),
            listOf(c(0xFFFFD54F), c(0xFFFFB300), c(0xFFFFF59D), c(0xFFFF8F00), c(0xFFFFE082), c(0xFFFFCA28), c(0xFFFFECB3)),
            exclusive = true)
    )
    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: all.first()
}

enum class BoardStyle(val title: String, val emoji: String, val price: Int, val exclusive: Boolean = false) {
    GLASS("Cam", "🔲", 0), NEON("Neon Çerçeve", "💡", 200), WOOD("Ahşap", "🪵", 250),
    MARBLE("Mermer", "🏛", 300), CRYSTAL("Kristal", "🔷", 400), GOLD("Altın Çerçeve", "🏆", 0, true)
}

enum class BgStyle(val title: String, val emoji: String, val price: Int) {
    PLAIN("Sade", "◻️", 0), STARS("Yıldız Tozu", "✨", 150), BUBBLES("Kabarcıklar", "🫧", 200),
    HEARTS("Uçan Kalpler", "💕", 250), SNOW("Kar Taneleri", "❄️", 250), CONFETTI("Konfeti Yağmuru", "🎊", 300)
}

enum class FxStyle(val title: String, val emoji: String, val price: Int, val exclusive: Boolean = false) {
    SPARK("Kıvılcım", "✴️", 0), CONFETTI("Konfeti", "🎉", 200), STARS("Yıldızlar", "⭐", 250),
    HEARTS("Kalpler", "💖", 250), FIREWORKS("Havai Fişek", "🎆", 400), ROYAL("Kraliyet", "👑", 0, true)
}

enum class StageResult { PENDING, WON, LOST }

object Cosmetics {
    private const val PREFS = "MiniPlayCosmetics"
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun ownedSet(c: Context): Set<String> = prefs(c).getStringSet("owned", emptySet()) ?: emptySet()
    private fun addOwned(c: Context, key: String) = prefs(c).edit().putStringSet("owned", ownedSet(c) + key).apply()

    // --- Sahiplik (anahtarlar: "theme:id", "board:NAME", "bg:NAME", "fx:NAME") ---
    fun ownsTheme(c: Context, t: ColorTheme) = (t.price == 0 && !t.exclusive) || "theme:${t.id}" in ownedSet(c)
    fun ownsBoard(c: Context, b: BoardStyle) = (b.price == 0 && !b.exclusive) || "board:${b.name}" in ownedSet(c)
    fun ownsBg(c: Context, b: BgStyle) = b.price == 0 || "bg:${b.name}" in ownedSet(c)
    fun ownsFx(c: Context, f: FxStyle) = (f.price == 0 && !f.exclusive) || "fx:${f.name}" in ownedSet(c)

    /** Mağazadan satın alınan ürün sayısı ("Moda İkonu" rozeti). */
    fun purchasedCount(c: Context) = ownedSet(c).count { !it.endsWith(":altin") && !it.endsWith(":GOLD") && !it.endsWith(":ROYAL") }

    private fun buy(c: Context, coinsVm: CoinsViewModel, key: String, price: Int): Boolean {
        if (key in ownedSet(c)) return true
        if (!coinsVm.spendCoins(price)) return false
        addOwned(c, key)
        Stats.setFlag(c, "bought_item")
        return true
    }

    fun buyTheme(c: Context, vm: CoinsViewModel, t: ColorTheme) = !t.exclusive && buy(c, vm, "theme:${t.id}", t.price).also {
        // Yeni alınan tema hemen her iki oyunda da kullanılsın
        if (it) GameIds.all.forEach { g -> prefs(c).edit().putString("theme_$g", t.id).apply() }
    }
    fun buyBoard(c: Context, vm: CoinsViewModel, b: BoardStyle) = !b.exclusive && buy(c, vm, "board:${b.name}", b.price).also { if (it) selectBoard(c, b) }
    fun buyBg(c: Context, vm: CoinsViewModel, b: BgStyle) = buy(c, vm, "bg:${b.name}", b.price).also { if (it) selectBg(c, b) }
    fun buyFx(c: Context, vm: CoinsViewModel, f: FxStyle) = !f.exclusive && buy(c, vm, "fx:${f.name}", f.price).also { if (it) selectFx(c, f) }

    /** Haftalık etkinlik ödülü: temayı ücretsiz verir ve hemen takar. */
    fun grantTheme(c: Context, t: ColorTheme) {
        addOwned(c, "theme:${t.id}")
        GameIds.all.forEach { g -> prefs(c).edit().putString("theme_$g", t.id).apply() }
    }

    /** Rozet koleksiyonunu bitirenlere özel ödüller. */
    fun grantExclusives(c: Context) {
        addOwned(c, "theme:altin"); addOwned(c, "board:GOLD"); addOwned(c, "fx:ROYAL")
        GameIds.all.forEach { g -> prefs(c).edit().putString("theme_$g", "altin").apply() }
        selectBoard(c, BoardStyle.GOLD); selectFx(c, FxStyle.ROYAL)
    }

    // --- Seçimler ---
    fun board(c: Context) = BoardStyle.entries.firstOrNull { it.name == prefs(c).getString("board", null) }?.takeIf { ownsBoard(c, it) } ?: BoardStyle.GLASS
    fun bg(c: Context) = BgStyle.entries.firstOrNull { it.name == prefs(c).getString("bg", null) }?.takeIf { ownsBg(c, it) } ?: BgStyle.PLAIN
    fun fx(c: Context) = FxStyle.entries.firstOrNull { it.name == prefs(c).getString("fx", null) }?.takeIf { ownsFx(c, it) } ?: FxStyle.SPARK
    fun selectBoard(c: Context, b: BoardStyle) = prefs(c).edit().putString("board", b.name).apply()
    fun selectBg(c: Context, b: BgStyle) = prefs(c).edit().putString("bg", b.name).apply()
    fun selectFx(c: Context, f: FxStyle) = prefs(c).edit().putString("fx", f.name).apply()

    /** Sahip olunan bir temayı hemen kullan (iki oyunda da). */
    fun useThemeNow(c: Context, t: ColorTheme) {
        if (!ownsTheme(c, t)) return
        GameIds.all.forEach { g -> prefs(c).edit().putString("theme_$g", t.id).apply() }
    }

    fun ownedThemes(c: Context) = Themes.all.filter { ownsTheme(c, it) }

    // --- Oyun başına tema rotasyonu ve bölüm ---
    fun currentTheme(c: Context, game: String): ColorTheme {
        val id = prefs(c).getString("theme_$game", null)
        if (id == null) {
            val t = ownedThemes(c).random()
            prefs(c).edit().putString("theme_$game", t.id).apply()
            return t
        }
        return Themes.byId(id).takeIf { ownsTheme(c, it) } ?: Themes.all.first()
    }

    fun stage(c: Context, game: String) = prefs(c).getInt("stage_$game", 1)
    fun result(c: Context, game: String) =
        StageResult.entries.firstOrNull { it.name == prefs(c).getString("result_$game", null) } ?: StageResult.PENDING

    /** Bölüm hedefine ulaşıldı: bu oyunun rengi kalacak. */
    fun stageCleared(c: Context, game: String) {
        Streak.onStageCleared(c)
        prefs(c).edit().putString("result_$game", StageResult.WON.name).apply()
        if (game == GameIds.BLOCK) Stats.recordMax(c, "bb_stage", stage(c, game) + 1)
    }

    /** Oyun bitti: bölüm geçilmediyse kaybedildi say. */
    fun gameLost(c: Context, game: String) {
        if (result(c, game) != StageResult.WON) prefs(c).edit().putString("result_$game", StageResult.LOST.name).apply()
    }

    /**
     * Yeni oyun başlarken çağrılır. Geçen oyunda bölüm geçildiyse tema kalır ve bölüm ilerler;
     * geçilmediyse (kaybedildi ya da yarıda bırakıldı) farklı bir tema seçilir.
     * Dönen değer: tema değişti mi.
     */
    fun onNewGame(c: Context, game: String): Boolean {
        val won = result(c, game) == StageResult.WON
        val e = prefs(c).edit().putString("result_$game", StageResult.PENDING.name)
        var changed = false
        if (won) e.putInt("stage_$game", stage(c, game) + 1)
        else {
            val cur = prefs(c).getString("theme_$game", null)
            val options = ownedThemes(c).filter { it.id != cur }
            if (options.isNotEmpty()) { e.putString("theme_$game", options.random().id); changed = true }
        }
        e.apply()
        return changed
    }

    /** Block Blaster bölüm hedefi (puan). */
    fun blockTarget(stage: Int) = 800 + (stage - 1) * 400
    /** 2048 bölüm hedefi (taş). */
    fun tileTarget(stage: Int) = (256 shl (stage - 1).coerceAtMost(5))
}

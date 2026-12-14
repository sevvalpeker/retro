package com.miniplay.data

import android.content.Context
import android.content.SharedPreferences
import com.miniplay.audio.Sfx
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime

/** Oyun kimlikleri (istatistik anahtarlarında kullanılır). */
object GameIds {
    const val SPACE = "sw"
    const val BLOCK = "bb"
    const val G2048 = "2048"
    const val SNAKE = "snake"
    val all = listOf(SPACE, BLOCK, G2048, SNAKE)
    fun name(game: String) = when (game) { SPACE -> "Space Warrior"; BLOCK -> "Block Blaster"; SNAKE -> "Yılan"; else -> "2048 Pro" }
    fun emoji(game: String) = when (game) { SPACE -> "🚀"; BLOCK -> "🧱"; SNAKE -> "🐍"; else -> "🔢" }
}

// ---------------------------------------------------------------------------
// BİLDİRİMLER (rozet, görev, ödül) – ekranın üstünde kısa süre görünür
// ---------------------------------------------------------------------------

/** [toast] = false ise üstte küçük bildirim çıkmaz (ör. epik rozetlerde büyük kutlama gösterilir), yine de bildirim kutusuna yazılır. */
data class Notice(val emoji: String, val kicker: String, val title: String, val reward: Int = 0, val color: Long = 0xFFFFD54F, val toast: Boolean = true)

object Notify {
    private val _flow = MutableSharedFlow<Notice>(extraBufferCapacity = 16)
    val notices: SharedFlow<Notice> = _flow.asSharedFlow()
    fun post(n: Notice) { Inbox.add(n); if (n.toast) _flow.tryEmit(n) }
}

// ---------------------------------------------------------------------------
// İSTATİSTİKLER
// ---------------------------------------------------------------------------

/** Kalıcı oyun istatistikleri. */
object Stats {
    private const val PREFS = "MiniPlayStats"
    private fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun played(context: Context, game: String) = prefs(context).getInt("played_$game", 0)
    fun best(context: Context, game: String) = prefs(context).getInt("best_$game", 0)
    fun total(context: Context, game: String) = prefs(context).getLong("total_$game", 0L)

    /**
     * Oyun bittiğinde çağrılır (üç oyun da bunu çağırır; görevler, rekor tablosu ve rozetler buradan beslenir).
     * [newPoints]: bu bitişte yeni sayılacak puan (coin ile devam edildiyse sadece devamdan sonrakiler)
     * [isNewGame]: bu oyunun ilk bitişi mi (devam edilip tekrar bitince oyun sayısı artmasın)
     */
    fun recordGameOver(context: Context, game: String, finalScore: Int, newPoints: Int, isNewGame: Boolean) {
        val p = prefs(context)
        val prevBest = p.getInt("best_$game", 0)
        p.edit().apply {
            if (isNewGame) { putInt("played_$game", p.getInt("played_$game", 0) + 1); putBoolean("rec_counted_$game", false) }
            putLong("total_$game", p.getLong("total_$game", 0L) + newPoints.coerceAtLeast(0))
            if (finalScore > prevBest) putInt("best_$game", finalScore)
            apply()
        }

        // Rekor kırıldı mı? (ilk oyun rekor sayılmaz; bir oyunda en fazla bir kez sayılır)
        if (prevBest > 0 && finalScore > prevBest && !p.getBoolean("rec_counted_$game", false)) {
            p.edit().putBoolean("rec_counted_$game", true).apply()
            inc(context, "records_broken")
            Quests.add(context, QuestKind.RECORD, 1)
            Notify.post(Notice("🏆", "YENİ REKOR · ${GameIds.name(game)}", "$finalScore puan!"))
        }
        if (isNewGame) { Quests.add(context, QuestKind.PLAY, 1); Weekly.add(context, WeeklyKind.GAMES, 1) }
        Weekly.add(context, WeeklyKind.pointsFor(game), newPoints)
        Quests.reportMax(context, QuestKind.scoreFor(game), finalScore)
        Records.add(context, game, finalScore, replaceLast = !isNewGame)
        if (LocalTime.now().hour in 0..4) setFlag(context, "night_owl")
    }

    fun setFlag(context: Context, key: String) = prefs(context).edit().putBoolean(key, true).apply()
    fun flag(context: Context, key: String) = prefs(context).getBoolean(key, false)

    fun recordMax(context: Context, key: String, value: Int) {
        val p = prefs(context)
        if (value > p.getInt(key, 0)) p.edit().putInt(key, value).apply()
    }
    fun max(context: Context, key: String) = prefs(context).getInt(key, 0)

    /** Sayaç artırır (toplam silinen satır, kırılan rekor, tamamlanan görev...). */
    fun inc(context: Context, key: String, by: Int = 1) {
        val p = prefs(context); p.edit().putInt(key, p.getInt(key, 0) + by).apply()
        if (key == "big_moves") Weekly.add(context, WeeklyKind.BIG_MOVES, by)
    }

    internal fun isUnlocked(context: Context, a: Achievement) = prefs(context).getBoolean("ach_${a.name}", false)
    internal fun markUnlocked(context: Context, a: Achievement) = prefs(context).edit().putBoolean("ach_${a.name}", true).apply()
}

/** Başarım koşullarının okuduğu anlık durum. */
class StatsView(val context: Context, val coins: Int, val dailyStreak: Int) {
    fun played(game: String) = Stats.played(context, game)
    fun best(game: String) = Stats.best(context, game)
    val totalPlayed get() = GameIds.all.sumOf { played(it) }
    fun flag(key: String) = Stats.flag(context, key)
    fun max(key: String) = Stats.max(context, key)
}

// ---------------------------------------------------------------------------
// ROZETLER (BAŞARIMLAR)
// ---------------------------------------------------------------------------

/** Rozet nadirliği: rengi, çerçevesi ve ödülü buna göre. */
enum class Rarity(val label: String, val colors: List<Long>, val ring: Long) {
    COMMON("Yaygın", listOf(0xFF90A4AE, 0xFF455A64), 0xFFB0BEC5),
    RARE("Nadir", listOf(0xFF4FC3F7, 0xFF1565C0), 0xFF81D4FA),
    EPIC("Epik", listOf(0xFFE040FB, 0xFF6A1B9A), 0xFFEA80FC),
    LEGENDARY("Efsanevi", listOf(0xFFFFE082, 0xFFFF8F00), 0xFFFFD54F)
}

private fun bool(b: Boolean) = if (b) 1 else 0

/**
 * Rozetler. [progress] (şu an, hedef) döndürür; ilerleme halkası ve açılma koşulu buradan hesaplanır.
 * [secret] rozetlerin koşulu kazanılana kadar gizlidir ("???").
 */
enum class Achievement(
    val emoji: String,
    val title: String,
    val description: String,
    val reward: Int,
    val rarity: Rarity,
    val secret: Boolean = false,
    val progress: (StatsView) -> Pair<Int, Int>
) {
    // --- Genel ---
    FIRST_GAME("🎮", "İlk Adım", "Herhangi bir oyunu bitir.", 20, Rarity.COMMON, progress = { s -> s.totalPlayed.coerceAtMost(1) to 1 }),
    ALL_GAMES("🌈", "Çok Yönlü", "Bütün oyunları en az bir kez oyna.", 40, Rarity.COMMON, progress = { s -> GameIds.all.count { s.played(it) > 0 } to GameIds.all.size }),
    MARATHON("🏃", "Maratoncu", "Toplam 50 oyun bitir.", 150, Rarity.RARE, progress = { s -> s.totalPlayed.coerceAtMost(50) to 50 }),
    MARATHON_200("🦾", "Demir İrade", "Toplam 200 oyun bitir.", 300, Rarity.EPIC, progress = { s -> s.totalPlayed.coerceAtMost(200) to 200 }),
    PROFILE("🪪", "Kimlik Kartı", "Profilinde adını ve avatarını belirle.", 20, Rarity.COMMON, progress = { s -> bool(s.flag("profile_named")) to 1 }),
    FRIEND("🤝", "Arkadaş Canlısı", "Profilden bir arkadaşını ekle.", 40, Rarity.COMMON, progress = { s -> bool(s.flag("added_friend")) to 1 }),

    // --- Space Warrior ---
    SPACE_5K("🚀", "Uzay Avcısı", "Space Warrior'da 5.000 puan yap.", 50, Rarity.COMMON, progress = { s -> s.best(GameIds.SPACE).coerceAtMost(5000) to 5000 }),
    SPACE_20K("🌌", "Galaksi Koruyucusu", "Space Warrior'da 20.000 puan yap.", 120, Rarity.RARE, progress = { s -> s.best(GameIds.SPACE).coerceAtMost(20000) to 20000 }),
    SPACE_LV10("🛰", "Sektör Pilotu", "Space Warrior'da 10. seviyeyi geç.", 100, Rarity.RARE, progress = { s -> s.max("sw_level").coerceAtMost(10) to 10 }),
    SPACE_LV50("☄️", "Yıldız Savaşçısı", "Space Warrior'da 50. seviyeyi geç.", 300, Rarity.EPIC, progress = { s -> s.max("sw_level").coerceAtMost(50) to 50 }),
    SPACE_LV100("🌠", "Vega'nın Kurtarıcısı", "Space Warrior'da 100. seviyeyi geç: ilk sektörü kurtar.", 700, Rarity.LEGENDARY, progress = { s -> s.max("sw_level").coerceAtMost(100) to 100 }),
    SPACE_VICTORY("👑", "Kraal'ın Sonu", "Space Warrior'da 1000. seviyeyi bitir ve Tiran Kraal'ı yen.", 2000, Rarity.LEGENDARY, progress = { s -> bool(s.flag("sw_victory")) to 1 }),
    SW_TRIPLE("✖️", "Üçün Gücü", "Space Warrior'da gizli bir güç topla.", 80, Rarity.RARE, secret = true, progress = { s -> bool(s.flag("sw_triple")) to 1 }),

    // --- Block Blaster ---
    BLOCK_2K("🧱", "Blok Ustası", "Block Blaster'da 2.000 puan yap.", 50, Rarity.COMMON, progress = { s -> s.best(GameIds.BLOCK).coerceAtMost(2000) to 2000 }),
    BLOCK_5K("🏗", "Mimar", "Block Blaster'da 5.000 puan yap.", 120, Rarity.RARE, progress = { s -> s.best(GameIds.BLOCK).coerceAtMost(5000) to 5000 }),
    BLOCK_15K("🏰", "Kale Yapıcı", "Block Blaster'da 15.000 puan yap.", 300, Rarity.EPIC, progress = { s -> s.best(GameIds.BLOCK).coerceAtMost(15000) to 15000 }),
    BLOCK_COMBO("🔥", "Kombo Kralı", "Block Blaster'da x5 komboya ulaş.", 75, Rarity.RARE, progress = { s -> s.max("bb_max_combo").coerceAtMost(5) to 5 }),
    BLOCK_COMBO10("🌋", "Kombo Volkanı", "Block Blaster'da x10 komboya ulaş.", 250, Rarity.EPIC, progress = { s -> s.max("bb_max_combo").coerceAtMost(10) to 10 }),
    BLOCK_LINES("🧹", "Satır Süpürgesi", "Block Blaster'da toplam 500 satır/sütun sil.", 150, Rarity.RARE, progress = { s -> s.max("bb_lines").coerceAtMost(500) to 500 }),
    BLOCK_STAGE10("🎨", "Renk Avcısı", "Block Blaster'da 10. bölüme ulaş.", 250, Rarity.EPIC, progress = { s -> s.max("bb_stage").coerceAtMost(10) to 10 }),

    // --- 2048 ---
    TILE_2048("🏅", "2048!", "2048 taşını oluştur.", 150, Rarity.RARE, progress = { s -> bool(s.flag("made_2048")) to 1 }),
    TILE_1024("🥈", "Bin Yirmi Dört", "1024 taşını oluştur.", 80, Rarity.COMMON, progress = { s -> s.max("2048_max_tile").coerceAtMost(1024) to 1024 }),
    TILE_4096("💠", "Sınır Tanımaz", "4096 taşını oluştur.", 600, Rarity.LEGENDARY, progress = { s -> s.max("2048_max_tile").coerceAtMost(4096) to 4096 }),
    SCORE_2048_10K("🔢", "Sayı Avcısı", "2048 Pro'da 10.000 puan yap.", 75, Rarity.COMMON, progress = { s -> s.best(GameIds.G2048).coerceAtMost(10000) to 10000 }),
    SCORE_2048_30K("🧮", "Matematik Dehası", "2048 Pro'da 30.000 puan yap.", 300, Rarity.EPIC, progress = { s -> s.best(GameIds.G2048).coerceAtMost(30000) to 30000 }),

    // --- Yılan ---
    SNAKE_300("🐍", "Yılan Terbiyecisi", "Yılan'da 300 puan yap.", 50, Rarity.COMMON, progress = { s -> s.best(GameIds.SNAKE).coerceAtMost(300) to 300 }),
    SNAKE_1000("🐉", "Yılanların Kralı", "Yılan'da 1.000 puan yap.", 200, Rarity.RARE, progress = { s -> s.best(GameIds.SNAKE).coerceAtMost(1000) to 1000 }),
    SNAKE_LEN40("🦎", "Anakonda", "Yılan'da 40 uzunluğa ulaş.", 300, Rarity.EPIC, progress = { s -> s.max("snake_len").coerceAtMost(40) to 40 }),

    // --- Space hangarı ---
    HANGAR_SHIP("🛸", "Filo Komutanı", "Hangardan yeni bir gemi al.", 100, Rarity.RARE, progress = { s -> (if (ShipModel.entries.drop(1).any { Hangar.ownsShip(s.context, it) }) 1 else 0) to 1 }),
    HANGAR_MAX("🔧", "Usta Mühendis", "Bir hangar geliştirmesini en üst seviyeye çıkar.", 300, Rarity.EPIC, progress = { s -> (if (Upgrade.entries.any { Hangar.level(s.context, it) >= it.maxLevel }) 1 else 0) to 1 }),
    DAILY_BOARD("📅", "Günün Ustası", "Günün Tahtası'nda 2.000 puan yap.", 150, Rarity.RARE, progress = { s -> s.max("bb_daily_best").coerceAtMost(2000) to 2000 }),

    // --- Rekabet & görevler ---
    RECORD_FIRST("📈", "İlk Rekor", "Herhangi bir oyunda kendi rekorunu kır.", 30, Rarity.COMMON, progress = { s -> s.max("records_broken").coerceAtMost(1) to 1 }),
    RECORD_BREAKER("🏆", "Rekortmen", "Toplam 10 kez rekor kır.", 200, Rarity.EPIC, progress = { s -> s.max("records_broken").coerceAtMost(10) to 10 }),
    QUEST_FIRST("🎯", "Görev Başında", "İlk günlük görevini tamamla.", 30, Rarity.COMMON, progress = { s -> s.max("quests_done").coerceAtMost(1) to 1 }),
    QUEST_PERFECT("⭐", "Mükemmel Gün", "Bir günde üç görevin hepsini tamamla.", 100, Rarity.RARE, progress = { s -> bool(s.flag("quest_perfect_day")) to 1 }),
    QUEST_50("🎖", "Görev Ustası", "Toplam 50 günlük görev tamamla.", 400, Rarity.EPIC, progress = { s -> s.max("quests_done").coerceAtMost(50) to 50 }),
    BIG_MOVES("💫", "Harikasın!", "Toplam 25 'HARİKA' hamle yap.", 150, Rarity.RARE, progress = { s -> s.max("big_moves").coerceAtMost(25) to 25 }),

    // --- Koleksiyon & ekonomi ---
    SHOPPER("🛒", "Alışverişçi", "Mağazadan ilk ürününü al.", 20, Rarity.COMMON, progress = { s -> bool(s.flag("bought_item")) to 1 }),
    STYLE("👗", "Moda İkonu", "Mağazadan 5 kişiselleştirme ürünü al.", 200, Rarity.EPIC, progress = { s -> Cosmetics.purchasedCount(s.context).coerceAtMost(5) to 5 }),
    RICH("💰", "Zengin", "Aynı anda 1.000 coin biriktir.", 50, Rarity.COMMON, progress = { s -> s.coins.coerceAtMost(1000) to 1000 }),
    RICH_10K("💎", "Hazine Avcısı", "Aynı anda 10.000 coin biriktir.", 500, Rarity.LEGENDARY, progress = { s -> s.coins.coerceAtMost(10000) to 10000 }),
    LOYAL("📅", "Sadık Oyuncu", "Günlük ödülü 7 gün üst üste al.", 100, Rarity.RARE, progress = { s -> s.dailyStreak.coerceAtMost(7) to 7 }),
    LOYAL_30("🗓", "Vefalı", "Günlük ödülü 30 gün üst üste al.", 800, Rarity.LEGENDARY, progress = { s -> s.dailyStreak.coerceAtMost(30) to 30 }),
    NIGHT_OWL("🦉", "Gece Kuşu", "Gece yarısından sonra bir oyun bitir.", 80, Rarity.RARE, secret = true, progress = { s -> bool(s.flag("night_owl")) to 1 });
}

/** Koleksiyon kilometre taşları: rozetlerin %25/50/75/100'ü toplanınca sandık açılır. */
enum class BadgeChest(val percent: Int, val emoji: String, val title: String, val coins: Int, val extra: String?) {
    BRONZE(25, "🥉", "Bronz Sandık", 300, null),
    SILVER(50, "🥈", "Gümüş Sandık", 800, null),
    GOLD(75, "🥇", "Altın Sandık", 1500, null),
    LEGEND(100, "👑", "Efsane Koleksiyoncu", 5000, "Özel ödüller: 👑 Efsane Altın tema, Altın Çerçeve tahta ve Kraliyet efekti")
}

object Achievements {
    private val _unlocks = MutableSharedFlow<Achievement>(extraBufferCapacity = 16)
    /** Yeni açılan rozetler. */
    val unlocks: SharedFlow<Achievement> = _unlocks.asSharedFlow()

    private val _version = MutableStateFlow(0)
    /** Rozet/sandık durumu değişince artar (ekranlar yeniden okusun). */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun isUnlocked(context: Context, a: Achievement) = Stats.isUnlocked(context, a)
    fun unlockedCount(context: Context) = Achievement.entries.count { isUnlocked(context, it) }
    val total get() = Achievement.entries.size

    /** Tüm rozetleri kontrol eder; yeni açılanları kaydeder, coin ödülünü verir ve bildirir. */
    fun evaluate(context: Context, coinsVm: CoinsViewModel) {
        val view = StatsView(context, coinsVm.coins.value, coinsVm.dailyStreak.value)
        Achievement.entries.forEach { a ->
            if (Stats.isUnlocked(context, a)) return@forEach
            val (current, target) = a.progress(view)
            if (current >= target) {
                Stats.markUnlocked(context, a) // önce işaretle ki coin eklenince tekrar tetiklenmesin
                coinsVm.addCoins(a.reward)
                Sfx.play(Sfx.Sound.POWER_UP)
                _unlocks.tryEmit(a)
                // Epik ve efsanevi rozetler ekranın ortasında büyük kutlamayla gelir; küçük bildirim çıkmaz
                Notify.post(Notice(a.emoji, "ROZET KAZANDIN · ${a.rarity.label.uppercase()}", a.title, a.reward, a.rarity.ring, toast = a.rarity < Rarity.EPIC))
                _version.value++
            }
        }
    }

    // --- Koleksiyon sandıkları ---
    private fun prefs(context: Context) = context.getSharedPreferences("MiniPlayStats", Context.MODE_PRIVATE)
    fun chestClaimed(context: Context, c: BadgeChest) = prefs(context).getBoolean("chest_${c.name}", false)
    fun chestReady(context: Context, c: BadgeChest) = !chestClaimed(context, c) && unlockedCount(context) * 100 >= c.percent * total

    /** Sandığı açar: coin verir; son sandık özel kozmetikleri de açar. */
    fun claimChest(context: Context, coinsVm: CoinsViewModel, c: BadgeChest): Boolean {
        if (!chestReady(context, c)) return false
        prefs(context).edit().putBoolean("chest_${c.name}", true).apply()
        coinsVm.addCoins(c.coins)
        if (c == BadgeChest.LEGEND) Cosmetics.grantExclusives(context)
        Sfx.play(Sfx.Sound.CLEAR)
        _version.value++
        return true
    }
}

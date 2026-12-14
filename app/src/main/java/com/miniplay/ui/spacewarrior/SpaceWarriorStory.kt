package com.miniplay.ui.spacewarrior

import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * SPACE WARRIOR – SENARYO
 *
 * Yıl 3127. Tiran Kraal'ın Karanlık Filosu galaksiyi yutuyor. Oyuncu, son Işık Kanadı pilotu.
 * 10 sektör × 100 seviye = 1000 savaş. Her sektörün kendi hikâyesi, her seviyenin kendi
 * "mutasyonu" (hız fırtınası, filo geçidi, elit muhafızlar...) vardır. 1000. seviyede
 * Tiran Kraal'ın amiral gemisi Leviathan Prime ile son savaş yapılır.
 */

enum class EnemyKind { SCOUT, KAMIKAZE, HEAVY, GUNSHIP }
enum class BossKind { CARRIER, SWARM, SHIELD, LEVIATHAN }
enum class Formation { V, LINE, COLUMN, DIAGONAL }

/** Seviyeyi farklılaştıran özel kural. hard = çok zorlayıcı bölüm (✖3 gücü bu bölümlerde düşer). */
enum class Mutation(val label: String, val desc: String, val hard: Boolean) {
    NONE("Devriye", "Karanlık Filo'nun devriye gemileri bölgeyi tarıyor. Hiçbirini geçirme!", false),
    SPEED("Hız Fırtınası", "Plazma rüzgârı düşmanları hızlandırıyor: %25 daha hızlılar!", true),
    ARMOR("Zırhlı Filo", "Ağır zırhlı bombardıman gemileri geliyor. Yavaşlar ama çok dayanıklılar.", false),
    SWARM("Sürü Saldırısı", "Çok sayıda hafif gemi aynı anda saldırıyor. Ekran dolmadan temizle!", false),
    KAMIKAZE("Kamikaze Yağmuru", "İntihar dalgıçları doğrudan üstüne dalıyor. Sürekli hareket et!", true),
    SNIPER("Nişancı Pususu", "Avcı gemileri pusu kurdu; gökyüzü mermiyle dolacak!", true),
    ELITE("Elit Muhafızlar", "Kraal'ın seçkin pilotları sahada. Parıltılı gemilere dikkat!", true),
    FLEET("Filo Geçidi", "Düşmanlar düzenli filolar halinde geliyor. V düzenini dağıt!", false)
}

data class Act(val name: String, val intro: String, val bossLine: String)

object SpaceStory {
    const val MAX_LEVEL = 1000

    const val PROLOGUE =
        "Yıl 3127. Tiran Kraal'ın Karanlık Filosu galaksiyi tek tek yutuyor.\n\n" +
        "Önünde 10 sektör ve 1000 savaş var. Sonunda Kraal'ın amiral gemisi Leviathan Prime bekliyor.\n\n" +
        "Sen son Işık Kanadı pilotusun. Nova İstasyonu'ndan havalan, pilot!"

    const val VICTORY =
        "Leviathan Prime alevler içinde parçalanıyor ve Tiran Kraal'ın tahtı çöküyor!\n\n" +
        "1000 savaşın sonunda Karanlık Filo tarih oldu. Galaksi yeniden özgür.\n\n" +
        "Adın bütün yıldız haritalarına yazılacak, efsane pilot."

    val acts = listOf(
        Act("Vega Kuşağı",
            "Karanlık Filo Vega Kuşağı'na girdi. Nova İstasyonu'nu savun ve öncü filoları dağıt.",
            "Vega'nın kapısını tutuyor."),
        Act("Kızıl Nebula",
            "SEKTÖR 2 · Vega kurtarıldı ama Kraal'ın tersaneleri Kızıl Nebula'nın gazlarında saklanıyor.\n\nNebulaya dal, üretim hatlarını yok et!",
            "nebulanın içinden çıkıp geldi."),
        Act("Thule Buz Kuşağı",
            "SEKTÖR 3 · Donmuş Thule aylarında esir Işık Kanadı pilotları tutuluyor.\n\nBuz kuşağını aş, filonu yeniden kur!",
            "buz zırhıyla yolunu kesiyor."),
        Act("Ölü Yıldız Morrow",
            "SEKTÖR 4 · Sönmüş Morrow yıldızının çevresinde Hayalet Filo dolaşıyor.\n\nEnkazların arasında pusu kurdular, gözünü dört aç.",
            "enkazların arasından yükseliyor."),
        Act("Asteroit Labirenti",
            "SEKTÖR 5 · Kraal'ın ikmal yolları bu dev labirentten geçiyor.\n\nİkmal hatlarını kes, filonun yakıtını bitir!",
            "labirentin çıkışını kapattı."),
        Act("Plazma Denizi",
            "SEKTÖR 6 · Yıldız rüzgârlarının kaynadığı Plazma Denizi.\n\nBurada düşmanlar daha hızlı ve daha öfkeli.",
            "plazma dalgalarının üstünde bekliyor."),
        Act("Kayıp Koloni Eden",
            "SEKTÖR 7 · Eden kolonisi yıllardır Kraal'ın esiri.\n\nKoloninin halkı seni bekliyor, onları özgür bırak!",
            "koloninin gökyüzünü kaplıyor."),
        Act("Kara Delik Sınırı",
            "SEKTÖR 8 · Olay ufkunun kıyısında zaman bükülüyor.\n\nKraal'ın kara filosu kara deliğin gölgesinden çıkıyor.",
            "olay ufkunun kıyısından fırladı."),
        Act("Obsidyen Kale",
            "SEKTÖR 9 · Kraal'ın taht dünyasının savunma halkası.\n\nBurada her gemi seçkin, her mermi ölümcül.",
            "kalenin surlarını koruyor."),
        Act("Son Kapı",
            "SEKTÖR 10 · Galaksinin kalbine açılan Son Kapı.\n\nÖtesinde Tiran Kraal ve Leviathan Prime var. Geri dönüş yok!",
            "Son Kapı'nın önünde dikiliyor.")
    )

    fun actOf(level: Int) = acts[((level - 1) / 100).coerceIn(0, acts.lastIndex)]

    /** İlk 5 seviyenin el yapımı hikâyesi (öğretici kısım). */
    val early = mapOf(
        1 to ("Sınır İhlali" to "Düşman keşif uçakları sınırı geçti. Hepsini durdur!\n\nArkandaki mavi kalkanı koru: öldüremediğin her düşman ona çarpar ve zayıflatır."),
        2 to ("Kamikaze Fırtınası" to "Kırmızı çekirdekli intihar dalgıçları üstüne dalacak, hızlı ol!\n\nDalganın sonunda Taşıyıcı Hydra var. Henüz zayıf, fırsat bu fırsat!"),
        3 to ("Yörünge Muhafızı" to "Avcı gemileri artık sana ateş ediyor. Mermilerden kaç, düşen güçleri topla.\n\nSonda dönen drone'larıyla Yörünge Muhafızı bekliyor."),
        4 to ("Kalkan Hattı" to "Düşmanlar ilk kez filo halinde geliyor!\n\nSondaki Aegis'in kalkanı açıkken mermilerin seker; kalkan kapanınca saldır."),
        5 to ("Hydra'nın Dönüşü" to "Kraal ders aldı: bundan sonra boss'lar tam güçle gelecek.\n\nTaşıyıcı Hydra zırhını yeniledi. 🪞 İkiz Gemi ve ✖3 güçlerini kaçırma!")
    )
}

/**
 * 1000 SEVİYE ÜRETİCİSİ
 *
 * Seviye 1-3: ısınma. 2-4'teki boss'lar zayıf ve kolay. 5'ten itibaren boss'lar tam güçlü ve
 * her seviyede biraz daha sert. Normal düşmanlar logaritmik hızlanır; canları kökle artar,
 * pilotun hasar gücü de seviyeyle büyür ki 1000. seviyeye kadar oynanabilir kalsın.
 * Her seviyenin mutasyonu seviye numarasıyla sabit rastgele seçilir: her bölüm farklı ama
 * aynı seviye hep aynı kuralla gelir.
 */
data class LevelConfig(
    val level: Int,
    val title: String,
    val story: String,
    val actStart: Boolean,       // yeni sektörün ilk seviyesi
    val mutation: Mutation,
    val killGoal: Int,
    val mix: List<Pair<EnemyKind, Int>>,
    val spawnEvery: ClosedFloatingPointRange<Float>,
    val maxOnScreen: Int,
    val eliteChance: Int,
    val formationChance: Int,    // % bir doğuşun filo olarak gelme ihtimali
    val enemySpeedMul: Float,
    val enemyHpMul: Float,
    val shotSpeedMul: Float,
    val shotDamageMul: Float,
    val leakDamageMul: Float,
    val pilotDamageMul: Float,   // oyuncunun hasar çarpanı (seviyeyle büyür)
    val hard: Boolean,
    val boss: BossKind?,
    val bossName: String,
    val bossHp: Int,
    val bossFireMul: Float,
    val bossScale: Float
)

object LevelGen {
    private val bossCycle = listOf(
        BossKind.CARRIER to "Taşıyıcı Hydra", BossKind.SWARM to "Yörünge Muhafızı",
        BossKind.SHIELD to "Kalkan Kruvazörü Aegis", BossKind.LEVIATHAN to "Leviathan"
    )

    fun pilotMul(level: Int) = 1f + 0.45f * sqrt((level - 1).coerceAtLeast(0).toFloat())

    fun config(level: Int): LevelConfig {
        val lv = level.coerceIn(1, SpaceStory.MAX_LEVEL)
        val d = (lv - 3).coerceAtLeast(0).toFloat()
        val warm = lv <= 3
        val rnd = Random(lv * 7919 + 13)
        val mut = when {
            lv <= 3 -> Mutation.NONE
            lv == 4 -> Mutation.FLEET
            else -> Mutation.entries[rnd.nextInt(Mutation.entries.size)]
        }
        val act = SpaceStory.actOf(lv)
        val actStart = lv > 1 && lv % 100 == 1

        // Boss: 2-4 kolay tanıtım boss'ları, sonra her 5 seviyede bir; 1000'de final
        val isBoss = lv in 2..4 || lv % 5 == 0
        val earlyBoss = lv < 5
        val (bossKind, baseName) = when (lv) {
            2 -> bossCycle[0]; 3 -> bossCycle[1]; 4 -> bossCycle[2]
            else -> bossCycle[((lv / 5) - 1).coerceAtLeast(0) % bossCycle.size]
        }
        val isFinal = lv == SpaceStory.MAX_LEVEL
        val bossName = when {
            isFinal -> "Tiran Kraal · Leviathan Prime"
            earlyBoss -> baseName
            else -> "$baseName MK-${lv / 20 + 1}"
        }
        val bossFactor = if (isFinal) 3f else when (bossKind) { BossKind.CARRIER -> 1f; BossKind.SWARM -> 1.2f; BossKind.SHIELD -> 1.3f; BossKind.LEVIATHAN -> 2f }
        val pilot = pilotMul(lv)

        // Düşman karışımı
        var mix = when {
            lv == 1 -> listOf(EnemyKind.SCOUT to 100)
            lv == 2 -> listOf(EnemyKind.SCOUT to 75, EnemyKind.KAMIKAZE to 25)
            lv == 3 -> listOf(EnemyKind.SCOUT to 55, EnemyKind.KAMIKAZE to 25, EnemyKind.GUNSHIP to 20)
            lv < 8 -> listOf(EnemyKind.SCOUT to 40, EnemyKind.KAMIKAZE to 25, EnemyKind.HEAVY to 15, EnemyKind.GUNSHIP to 20)
            else -> listOf(EnemyKind.SCOUT to 30, EnemyKind.KAMIKAZE to (25 + (d / 20).toInt()).coerceAtMost(40),
                EnemyKind.HEAVY to 20, EnemyKind.GUNSHIP to (25 + (d / 30).toInt()).coerceAtMost(35))
        }
        when (mut) {
            Mutation.KAMIKAZE -> mix = listOf(EnemyKind.SCOUT to 25, EnemyKind.KAMIKAZE to 75)
            Mutation.SNIPER -> mix = listOf(EnemyKind.SCOUT to 30, EnemyKind.GUNSHIP to 55, EnemyKind.KAMIKAZE to 15)
            Mutation.ARMOR -> mix = listOf(EnemyKind.SCOUT to 35, EnemyKind.HEAVY to 50, EnemyKind.GUNSHIP to 15)
            else -> {}
        }

        var gap = if (warm) 1.6f - (lv - 1) * 0.1f else (1.3f / (1f + 0.045f * d)).coerceAtLeast(0.32f)
        gap *= when (mut) { Mutation.SWARM -> 0.6f; Mutation.ARMOR -> 1.3f; else -> 1f }
        var speed = if (warm) 0.7f + (lv - 1) * 0.08f else (0.95f + 0.55f * ln(1f + d / 6f)).coerceAtMost(2.6f)
        if (mut == Mutation.SPEED) speed = (speed * 1.25f).coerceAtMost(3f)
        var hp = if (warm) 0.7f + lv * 0.1f else 1f + 0.6f * sqrt(d) + 0.01f * d
        hp *= when (mut) { Mutation.ARMOR -> 1.5f; Mutation.SWARM -> 0.6f; else -> 1f }

        val title: String
        val text: String
        val early = SpaceStory.early[lv]
        if (early != null) { title = early.first; text = early.second }
        else {
            title = "${act.name} · ${mut.label}"
            text = when {
                isFinal -> "Son savaş. Tiran Kraal amiral gemisinin köprüsünde seni bekliyor.\n\nGalaksinin kaderi bu savaşta belirlenecek!"
                actStart -> act.intro
                isBoss -> "$bossName ${act.bossLine}\n\nBu seviyenin kuralı: ${mut.label}. ${mut.desc}"
                else -> mut.desc
            }
        }

        return LevelConfig(
            level = lv, title = title, story = text, actStart = actStart, mutation = mut,
            killGoal = (if (warm) 8 + lv * 3 else (14 + d * 0.05f + (lv % 7)).toInt().coerceAtMost(40)) + if (mut == Mutation.FLEET) 6 else 0,
            mix = mix,
            spawnEvery = gap * 0.75f..gap * 1.25f,
            maxOnScreen = (if (warm) 4 + lv else (7 + (d / 3).toInt()).coerceAtMost(24)) + if (mut == Mutation.SWARM) 6 else 0,
            eliteChance = ((if (warm) 0 else (4 + d * 0.4f).toInt().coerceAtMost(60)) + if (mut == Mutation.ELITE) 25 else 0).coerceAtMost(85),
            formationChance = when {
                warm -> 0
                mut == Mutation.FLEET -> 75
                mut == Mutation.SWARM -> 35
                else -> (12 + (d / 10).toInt()).coerceAtMost(30)
            },
            enemySpeedMul = speed,
            enemyHpMul = hp,
            shotSpeedMul = ((if (warm) 0.8f else (0.9f + 0.4f * ln(1f + d / 8f))) * if (mut == Mutation.SNIPER) 1.2f else 1f).coerceAtMost(2.2f),
            shotDamageMul = if (warm) 0.7f else (1f + d * 0.004f).coerceAtMost(3f),
            leakDamageMul = if (warm) 0.8f else (1f + d * 0.003f).coerceAtMost(3f),
            pilotDamageMul = pilot,
            hard = mut.hard || (isBoss && !earlyBoss),
            boss = if (isBoss) bossKind else null,
            bossName = if (isBoss) bossName else "",
            bossHp = (2500f * bossFactor * pilot * (if (earlyBoss) 0.4f else 1.5f + lv / 200f)).toInt(),
            bossFireMul = if (earlyBoss) 0.55f else (1f + 0.3f * ln(1f + lv / 10f)).coerceAtMost(2.3f),
            bossScale = if (bossKind == BossKind.LEVIATHAN) 1f else 1.2f
        )
    }
}

/** Oyun motorundan arayüze giden olaylar. */
sealed class SwEvent {
    /** Seviye başı hikâye kartı (oyun bu sırada duraklar). total = en iyi seviye. */
    data class Story(val chapterNo: Int, val total: Int, val title: String, val text: String, val prologue: String?) : SwEvent()
    /** Ekranın üstünde kısa süreli duyuru ("⚠ Hydra yaklaşıyor!"). */
    data class Banner(val text: String) : SwEvent()
    /** 1000. seviye tamamlandı. */
    data class Victory(val score: Int) : SwEvent()
}

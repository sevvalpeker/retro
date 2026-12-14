package com.miniplay.ui.spacewarrior

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import com.miniplay.audio.Sfx
import kotlin.random.Random

class GameEngine(
    private val context: Context,
    private val screenW: Float,
    private val screenH: Float,
    private val isResume: Boolean,
    private val onGameOver: ((Int) -> Unit)? = null,
    private val hudTop: Float = 0f,
    private val onEvent: ((SwEvent) -> Unit)? = null
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("SpaceWarriorProSave", Context.MODE_PRIVATE)

    val player = PlayerShip(screenW, screenH, context)
    val background = ParallaxBackground(screenW, screenH)
    val effects = EffectSystem()

    private val bulletPool = ObjectPool(400, { BulletEntity(0) }, { it.isAlive = true })
    private val bullets = ArrayList<BulletEntity>(150)
    private val enemies = ArrayList<Enemy>(50)
    private val powerUps = ArrayList<PowerUp>(15)
    private val newMinions = ArrayList<Enemy>(10) // her karede yeniden kullanılır
    private val drawPaint = Paint().apply { isAntiAlias = true }

    private var score = 0
    private var lastShootTime = 0L
    private var enemySpawnTimer = 2f

    private var isGameOver = false
    private var isVictory = false
    // Hangar: kalıcı geliştirmeler ve seçili gemi
    private val maxHp = com.miniplay.data.Hangar.maxHp(context)
    private val hangarFireMs = com.miniplay.data.Hangar.fireRateMs(context)
    private val hangarDmg = com.miniplay.data.Hangar.damageMul(context)
    private val MAX_BACK_SHIELD = com.miniplay.data.Hangar.barrierMax(context)
    private var backShieldHp = MAX_BACK_SHIELD
    private var backShieldFlash = 0f      // kalkan vurulunca kısa süre parlar
    private var bestLevel = prefs.getInt("best_level", 0)

    // Elde kullanılan özel güçler (sağdaki butonlar)
    private var nukeCount = 1
    private var megaLaserCount = 1
    private var timeFreezeCount = 1
    private var megaLaserTimer = 0f
    private var timeFreezeTimer = 0f
    private var timeScale = 1f

    // Yolda toplanan süreli güçler
    private var rapidTimer = 0f   // hızlı atış
    private var heavyTimer = 0f   // sert atış
    private var spreadTimer = 0f  // çoklu atış
    private val BUFF_TIME = com.miniplay.data.Hangar.buffTime(context)
    private var twinTimer = 0f    // 🪞 ikiz gemi: ekranın simetriğinde klon gemi
    private var tripleTimer = 0f  // ✖3 güç: üçlü ateş (sadece zor bölümlerde düşer)
    private val TWIN_TIME = 12f
    private val TRIPLE_TIME = 10f
    private val ENEMY_SCALE = 1.3f  // düşman gemileri büyütüldü

    // --- Hikâye / bölüm akışı ---
    private enum class Phase { WAVES, BOSS_WARNING, BOSS, CLEAR }
    private var level = 1
    private var cfg = LevelGen.config(1)
    private var kills = 0
    private var phase = Phase.WAVES
    private var phaseTimer = 0f
    private var storyShown = false
    private var lastLeviathanPhase = 1

    private val uiPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE; textSize = 50f; typeface = Typeface.DEFAULT_BOLD }
    private val centerPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE; textSize = 30f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }

    init {
        player.tint = com.miniplay.data.Hangar.ship(context).tint?.let { android.graphics.LightingColorFilter(0xFFFFFFFF.toInt(), it.toInt() and 0x606060) }
        if (isResume) loadState() else {
            applyBonusItems()
            player.hp = maxHp
            player.gunLevel = com.miniplay.data.Hangar.startGun(context)
            // Kayıt noktasından başlama (menüden seçildiyse)
            val start = prefs.getInt("start_level", 1)
            if (start > 1) { level = start; cfg = LevelGen.config(level) }
            prefs.edit().remove("start_level").apply()
        }
    }

    /** Mağazadan alınan güçlendirmeleri yeni oyunun başında ekler ve stoğu sıfırlar. */
    private fun applyBonusItems() {
        nukeCount += prefs.getInt("bonus_nuke", 0)
        megaLaserCount += prefs.getInt("bonus_laser", 0)
        timeFreezeCount += prefs.getInt("bonus_freeze", 0)
        prefs.edit().putInt("bonus_nuke", 0).putInt("bonus_laser", 0).putInt("bonus_freeze", 0).apply()
    }

    // ---------------------------------------------------------------- KAYIT

    fun saveState() {
        if (isGameOver || isVictory) { prefs.edit().putBoolean("has_saved_game", false).apply(); return }
        prefs.edit().apply {
            putBoolean("has_saved_game", true)
            putInt("p_hp", player.hp); putInt("p_shield", player.shield); putInt("p_gun", player.gunLevel)
            putInt("score", score); putInt("nuke", nukeCount)
            putInt("laser", megaLaserCount); putInt("timePower", timeFreezeCount); putInt("backShield", backShieldHp)
            putInt("level", level)
            // Boss savaşında kaydedildiyse, dönüşte boss yeniden gelsin
            putInt("kills", if (phase == Phase.WAVES) kills else cfg.killGoal)
            apply()
        }
    }

    private fun loadState() {
        player.hp = prefs.getInt("p_hp", maxHp)
        player.shield = prefs.getInt("p_shield", 0)
        player.gunLevel = prefs.getInt("p_gun", 1)
        score = prefs.getInt("score", 0)
        nukeCount = prefs.getInt("nuke", 1)
        megaLaserCount = prefs.getInt("laser", 1)
        timeFreezeCount = prefs.getInt("timePower", 1)
        backShieldHp = prefs.getInt("backShield", 100)
        level = prefs.getInt("level", prefs.getInt("chapter", 0) + 1).coerceAtLeast(1)
        cfg = LevelGen.config(level)
        kills = prefs.getInt("kills", 0)
    }

    // ---------------------------------------------------------------- HASAR

    private fun damageEnemy(e: Enemy, dmg: Int) {
        if (!e.isAlive) return
        if (e is ShieldBoss && e.isShieldActive) {
            effects.addShockwave(e.x, e.y - e.height / 2, 60f, Color.CYAN)
            Sfx.play(Sfx.Sound.SHIELD_BLOCK)
            return
        }
        e.currentHp -= dmg
        e.flashTimer = 0.08f

        if (e.currentHp <= 0) {
            e.isAlive = false
            score += e.scoreValue
            val big = e.isBoss
            effects.addExplosion(e.x, e.y, if (big) 30 else 8, if (big) e.color else 0xFFFF5252.toInt())
            effects.addShockwave(e.x, e.y, if (big) 600f else 150f, if (big) e.color else 0xFFFF5252.toInt())
            effects.startShake(if (big) 35f else 10f, if (big) 0.8f else 0.3f)
            Sfx.play(if (big) Sfx.Sound.BIG_EXPLOSION else Sfx.Sound.EXPLOSION)

            if (!big && phase == Phase.WAVES) kills++
            // Güç düşürme: boss'lar her zaman iki tane, diğerleri %18 ihtimalle
            if (big) repeat(2) { i -> dropPowerUp(e.x + (i * 2 - 1) * 60f, e.y) }
            else if (Random.nextInt(100) < 22) dropPowerUp(e.x, e.y)
        }
    }

    private fun dropPowerUp(px: Float, py: Float) {
        val pu = PowerUp(PowerUp.randomType(cfg.hard)); pu.x = px; pu.y = py; powerUps.add(pu)
    }

    // ---------------------------------------------------------------- OYUN DÖNGÜSÜ

    fun update(deltaTime: Float) {
        if (isGameOver || isVictory) return

        // İlk karede bölüm hikâyesini göster (arayüz oyunu bu sırada duraklatır)
        if (!storyShown) { storyShown = true; announceChapter(prologue = !isResume && level == 1); return }

        if (timeFreezeTimer > 0f) { timeFreezeTimer -= deltaTime; timeScale = 0.3f } else { timeScale = 1f }
        if (rapidTimer > 0f) rapidTimer -= deltaTime
        if (heavyTimer > 0f) heavyTimer -= deltaTime
        if (spreadTimer > 0f) spreadTimer -= deltaTime
        if (backShieldFlash > 0f) backShieldFlash -= deltaTime
        if (twinTimer > 0f) twinTimer -= deltaTime
        if (tripleTimer > 0f) tripleTimer -= deltaTime

        background.update(deltaTime)
        effects.update(deltaTime)
        player.update(deltaTime)

        val fireRate = if (rapidTimer > 0f) hangarFireMs / 2 else hangarFireMs
        if (System.currentTimeMillis() - lastShootTime > fireRate) { shoot(); lastShootTime = System.currentTimeMillis() }

        if (megaLaserTimer > 0f) {
            megaLaserTimer -= deltaTime
            effects.startShake(5f, 0.1f)
            val ld = (15 * cfg.pilotDamageMul * hangarDmg).toInt()
            for (i in enemies.indices) {
                val e = enemies[i]
                if (e.x > player.x - 50f - e.width / 3 && e.x < player.x + 50f + e.width / 3 && e.y < player.y) damageEnemy(e, ld)
                else if (twinTimer > 0f && e.x > twinX - 50f - e.width / 3 && e.x < twinX + 50f + e.width / 3 && e.y < player.y) damageEnemy(e, ld)
            }
        }

        runDirector(deltaTime)

        if (Random.nextInt(1000) < 2) dropPowerUp(Random.nextFloat() * (screenW - 100f) + 50f, -50f)

        // Mermiler (oyuncu + düşman)
        for (i in bullets.indices) {
            val b = bullets[i]
            b.x += b.vx * 60f * deltaTime * timeScale; b.y += b.vy * 60f * deltaTime * timeScale
            if (b.y < -60f || b.y > screenH + 60f || b.x < -60f || b.x > screenW + 60f) { b.isAlive = false; continue }
            // Düşman mermisi oyuncuya çarptı mı?
            if (!b.isPlayerBullet && b.isAlive && player.isAlive && MathUtils.distanceSq(b.x, b.y, player.x, player.y) < (b.width / 2 + 34f).let { it * it }) {
                b.isAlive = false
                if (player.takeDamage(b.damage)) { effects.addExplosion(player.x, player.y, 4, b.color); effects.startShake(10f, 0.2f); Sfx.play(Sfx.Sound.PLAYER_HIT) }
                if (player.hp <= 0) gameOver()
            }
        }
        bullets.removeAll { b -> if (!b.isAlive) { bulletPool.recycle(b); true } else false }

        // Güçlendirmeler
        for (i in powerUps.indices) {
            val p = powerUps[i]
            p.update(deltaTime * timeScale)
            if (p.collidesWith(player)) { p.isAlive = false; collect(p) }
            if (p.y > screenH + 100f) p.isAlive = false
        }
        powerUps.removeAll { !it.isAlive }

        // Düşmanlar
        newMinions.clear()
        for (ei in enemies.indices) {
            val e = enemies[ei]
            e.aimX = player.x; e.aimY = player.y
            e.update(deltaTime * timeScale)
            if (e.spawnedMinions.isNotEmpty()) { newMinions.addAll(e.spawnedMinions); e.spawnedMinions.clear() }
            if (e.shots.isNotEmpty()) {
                val sm = if (e.isBoss) cfg.shotSpeedMul.coerceAtMost(1.4f) else cfg.shotSpeedMul
                for (s in e.shots) {
                    val b = bulletPool.obtain()
                    b.type = 3; b.isPlayerBullet = false; b.x = s.x; b.y = s.y; b.vx = s.vx * sm; b.vy = s.vy * sm
                    b.width = s.size; b.height = s.size; b.color = s.color; b.damage = (s.damage * cfg.shotDamageMul).toInt().coerceAtLeast(1); bullets.add(b)
                }
                e.shots.clear()
            }
            if (!e.isBoss && (e.escaped || e.y > screenH + 50f)) {
                e.isAlive = false
                leak(e)
                continue
            }

            for (bi in bullets.indices) {
                val b = bullets[bi]
                if (b.isPlayerBullet && b.isAlive && b.collidesWith(e)) {
                    if (b.type != 2) b.isAlive = false
                    damageEnemy(e, b.damage)
                    if (b.type == 1) {
                        effects.addShockwave(b.x, b.y, 200f, Color.CYAN)
                        for (oi in enemies.indices) { val o = enemies[oi]; if (o != e && MathUtils.distance(b.x, b.y, o.x, o.y) < 200f) damageEnemy(o, (b.damage * 1.5).toInt()) }
                    } else if (b.type == 0) {
                        effects.addExplosion(b.x, b.y - b.height / 2, 2, b.color)
                    }
                    effects.addDamageText(e.x, e.y - 20f, b.damage)
                }
            }

            // Gövde çarpışması: sıradan düşman patlar; boss'a çarpmak sadece oyuncuya zarar verir
            if (e.isAlive && player.isAlive && e.collidesWith(player)) {
                if (!e.isBoss) e.isAlive = false
                if (player.takeDamage(if (e.isBoss) 25 else 20)) { effects.addExplosion(player.x, player.y, 10, Color.CYAN); effects.startShake(20f, 0.4f); Sfx.play(Sfx.Sound.PLAYER_HIT) }
                if (player.hp <= 0) gameOver()
            }
        }
        enemies.removeAll { !it.isAlive }
        for (m in newMinions) prepEnemy(m)
        enemies.addAll(newMinions)
    }

    /** Öldürülemeyen düşman arka kalkana çarpar: türüne, elitliğine ve seviyeye göre hasar verir. */
    private fun leak(e: Enemy) {
        if (isGameOver) return
        val tierMul = when (e.tier) { EnemyTier.NORMAL -> 1f; EnemyTier.ELITE -> 1.5f; EnemyTier.OMEGA -> 2f }
        val dmg = (e.leakDamage * tierMul * cfg.leakDamageMul).toInt().coerceAtLeast(1)
        backShieldHp -= dmg
        backShieldFlash = 0.35f
        val hx = e.x.coerceIn(40f, screenW - 40f)
        effects.addExplosion(hx, screenH - 30f, 8, 0xFF18FFFF.toInt())
        effects.addShockwave(hx, screenH - 30f, 180f, 0xFF18FFFF.toInt())
        effects.addLabel(hx, screenH - 110f, "KALKAN -$dmg", 0xFFFF5252.toInt())
        effects.startShake(15f, 0.3f)
        Sfx.play(Sfx.Sound.PLAYER_HIT)
        if (backShieldHp <= 0) { backShieldHp = 0; gameOver() }
    }

    private fun collect(p: PowerUp) {
        effects.addShockwave(player.x, player.y, 110f, PowerUp.colorOf(p.type))
        effects.addLabel(player.x, player.y - 90f, PowerUp.labelOf(p.type), PowerUp.colorOf(p.type))
        Sfx.play(Sfx.Sound.POWER_UP)
        when (p.type) {
            0 -> if (player.gunLevel < 4) player.gunLevel++
            1 -> player.shield = (player.shield + 50).coerceAtMost(150)
            2 -> player.hp = (player.hp + 40).coerceAtMost(maxHp)
            3 -> nukeCount++
            4 -> megaLaserCount++
            5 -> timeFreezeCount++
            6 -> rapidTimer = BUFF_TIME
            7 -> heavyTimer = BUFF_TIME
            8 -> spreadTimer = BUFF_TIME
            9 -> backShieldHp = (backShieldHp + 25).coerceAtMost(MAX_BACK_SHIELD)
            10 -> twinTimer = TWIN_TIME
            11 -> { tripleTimer = TRIPLE_TIME; com.miniplay.data.Stats.setFlag(context, "sw_triple") }
        }
    }

    // ---------------------------------------------------------------- HİKÂYE YÖNETMENİ

    /** İlk 5 seviye ve boss seviyeleri hikâye kartıyla açılır; diğerleri oyunu durdurmadan kısa duyuruyla. */
    private fun announceChapter(prologue: Boolean) {
        if (level <= 5 || cfg.boss != null || cfg.actStart || prologue) {
            onEvent?.invoke(SwEvent.Story(level, bestLevel, cfg.title, cfg.story, if (prologue) SpaceStory.PROLOGUE else null))
        } else {
            onEvent?.invoke(SwEvent.Banner("SEVİYE $level  ·  ${cfg.mutation.label.uppercase()}"))
        }
    }

    private fun runDirector(dt: Float) {
        when (phase) {
            Phase.WAVES -> {
                if (kills < cfg.killGoal) {
                    enemySpawnTimer -= dt * timeScale
                    if (enemySpawnTimer <= 0f && enemies.size < cfg.maxOnScreen) {
                        val r = cfg.spawnEvery
                        enemySpawnTimer = r.start + Random.nextFloat() * (r.endInclusive - r.start)
                        if (Random.nextInt(100) < cfg.formationChance && enemies.size + 5 <= cfg.maxOnScreen + 4) {
                            spawnFormation(); enemySpawnTimer *= 2.4f
                        } else spawnEnemy()
                    }
                } else if (enemies.isEmpty()) {
                    // Dalga bitti: boss varsa uyar, yoksa bölümü tamamla
                    if (cfg.boss != null) {
                        phase = Phase.BOSS_WARNING; phaseTimer = 2.5f
                        onEvent?.invoke(SwEvent.Banner("⚠  ${cfg.bossName.uppercase()} YAKLAŞIYOR!"))
                        Sfx.play(Sfx.Sound.SHIELD_BLOCK)
                    } else completeChapter()
                }
            }
            Phase.BOSS_WARNING -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) { spawnBoss(cfg.boss!!); phase = Phase.BOSS }
            }
            Phase.BOSS -> {
                val lev = enemies.firstOrNull { it is LeviathanBoss } as LeviathanBoss?
                if (lev != null && lev.phase != lastLeviathanPhase) {
                    lastLeviathanPhase = lev.phase
                    onEvent?.invoke(SwEvent.Banner(if (lev.phase == 2) "LEVIATHAN ÖFKELENİYOR!" else "SON AŞAMA: MERMİ YAĞMURU!"))
                    effects.startShake(25f, 0.6f)
                }
                if (enemies.none { it.isBoss }) completeChapter()
            }
            Phase.CLEAR -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    level++; cfg = LevelGen.config(level); kills = 0; phase = Phase.WAVES; enemySpawnTimer = 2f; lastLeviathanPhase = 1
                    announceChapter(prologue = false)
                }
            }
        }
    }

    /** Seviye bitti: bonus puan, biraz can/kalkan onarımı ve sıradaki (daha zor) seviye. 1000'de oyun kazanılır. */
    private fun completeChapter() {
        val bonus = 500 * level + if (cfg.boss != null) 2000 * level / 5 else 0
        score += bonus
        player.hp = (player.hp + 25).coerceAtMost(maxHp)
        backShieldHp = (backShieldHp + if (cfg.boss != null) 40 else 15).coerceAtMost(MAX_BACK_SHIELD)
        if (level > bestLevel) { bestLevel = level; prefs.edit().putInt("best_level", bestLevel).apply() }
        com.miniplay.data.Stats.recordMax(context, "sw_level", level)
        if (level % 25 == 0 && level + 1 > prefs.getInt("checkpoint", 1)) {
            prefs.edit().putInt("checkpoint", level + 1).apply()
            onEvent?.invoke(SwEvent.Banner("📍 KAYIT NOKTASI: artık ${level + 1}. seviyeden başlayabilirsin"))
        }
        com.miniplay.data.Quests.reportMax(context, com.miniplay.data.QuestKind.SPACE_LEVEL, level)
        com.miniplay.data.Weekly.add(context, com.miniplay.data.WeeklyKind.SPACE_LEVELS, 1)
        com.miniplay.data.Streak.onStageCleared(context)
        if (level >= SpaceStory.MAX_LEVEL) {
            isVictory = true
            prefs.edit().putBoolean("has_saved_game", false).apply()
            Sfx.play(Sfx.Sound.CLEAR)
            onEvent?.invoke(SwEvent.Victory(score))
            return
        }
        phase = Phase.CLEAR; phaseTimer = 2f
        Sfx.play(Sfx.Sound.CLEAR)
        onEvent?.invoke(SwEvent.Banner("✔  SEVİYE $level TAMAMLANDI  +$bonus"))
    }

    private fun spawnEnemy() {
        val total = cfg.mix.sumOf { it.second }
        var r = Random.nextInt(total)
        val kind = cfg.mix.first { r -= it.second; r < 0 }.first
        val tier = when { Random.nextInt(100) < cfg.eliteChance / 4 -> EnemyTier.OMEGA; Random.nextInt(100) < cfg.eliteChance -> EnemyTier.ELITE; else -> EnemyTier.NORMAL }
        val enemy = when (kind) {
            EnemyKind.SCOUT -> ScoutEnemy(tier)
            EnemyKind.KAMIKAZE -> KamikazeEnemy(player.x, tier)
            EnemyKind.HEAVY -> HeavyEnemy(tier)
            EnemyKind.GUNSHIP -> GunshipEnemy(screenW, tier)
        }
        prepEnemy(enemy)
        enemy.x = Random.nextFloat() * (screenW - 200f) + 100f; enemy.y = -80f; enemies.add(enemy)
    }

    private fun randomTier() = when { Random.nextInt(100) < cfg.eliteChance / 4 -> EnemyTier.OMEGA; Random.nextInt(100) < cfg.eliteChance -> EnemyTier.ELITE; else -> EnemyTier.NORMAL }

    /** Seviyeye göre büyütür, canını, hızını ve ateş sıklığını ayarlar. */
    private fun prepEnemy(e: Enemy) {
        e.width *= ENEMY_SCALE; e.height *= ENEMY_SCALE
        e.maxHp = (e.maxHp * cfg.enemyHpMul).toInt().coerceAtLeast(1); e.currentHp = e.maxHp
        e.speedMul = cfg.enemySpeedMul
        e.fireMul = cfg.shotSpeedMul
    }

    /** Filo: 5-9 gemi V, sıra, kol veya çapraz düzende birlikte gelir. Hepsi aynı anda doğduğu için düzenini korur. */
    private fun spawnFormation() {
        val shape = Formation.entries[Random.nextInt(Formation.entries.size)]
        val n = (5 + Random.nextInt(3) + (level / 100)).coerceAtMost(9)
        // Filoda avcı gemisi olmaz (ekranda durup kaçtıkları için düzen bozulur)
        val kind = when (cfg.mutation) {
            Mutation.ARMOR -> EnemyKind.HEAVY
            Mutation.KAMIKAZE -> EnemyKind.KAMIKAZE
            else -> if (level >= 8 && Random.nextInt(100) < 25) EnemyKind.HEAVY else EnemyKind.SCOUT
        }
        val tier = randomTier()
        val gapX = if (kind == EnemyKind.HEAVY) 190f else 130f
        val margin = 100f
        val step = when (shape) { Formation.LINE -> (screenW - 2 * margin) / n; Formation.COLUMN -> 0f; else -> gapX * 0.8f }
        // Filonun tamamı ekrana sığacak şekilde rastgele bir merkez seç
        val half = (n - 1) * step / 2 + 90f
        val cx = if (screenW - 2 * half <= 0f) screenW / 2 else half + Random.nextFloat() * (screenW - 2 * half)
        for (i in 0 until n) {
            val off = i - (n - 1) / 2f
            val fy = when (shape) {
                Formation.V -> -kotlin.math.abs(off) * 90f
                Formation.LINE -> 0f
                Formation.COLUMN -> -i * 140f
                Formation.DIAGONAL -> -i * 85f
            }
            val ex = cx + off * step
            val e: Enemy = when (kind) {
                EnemyKind.HEAVY -> HeavyEnemy(tier)
                EnemyKind.KAMIKAZE -> KamikazeEnemy(ex, tier)   // düz dalış: düzen bozulmaz
                else -> ScoutEnemy(tier)
            }
            prepEnemy(e)
            e.x = ex; e.y = -80f + fy
            enemies.add(e)
        }
    }

    private fun spawnBoss(kind: BossKind) {
        val boss = when (kind) {
            BossKind.CARRIER -> CarrierBoss(screenW)
            BossKind.SWARM -> SwarmBoss(screenW)
            BossKind.SHIELD -> ShieldBoss(screenW)
            BossKind.LEVIATHAN -> LeviathanBoss(screenW)
        }
        boss.maxHp = cfg.bossHp; boss.currentHp = cfg.bossHp
        boss.scoreValue = boss.scoreValue * (1 + level / 10)
        boss.fireMul = cfg.bossFireMul
        boss.width *= cfg.bossScale; boss.height *= cfg.bossScale
        boss.titleOverride = cfg.bossName
        boss.x = screenW / 2; boss.y = -boss.height / 2; enemies.add(boss)
    }

    private fun gameOver() {
        if (isGameOver) return
        isGameOver = true; Sfx.play(Sfx.Sound.GAME_OVER); effects.startShake(40f, 1f)
        prefs.edit().putBoolean("has_saved_game", false).putInt("last_level", level).apply()
        onGameOver?.invoke(score)
    }

    /** Coin ile devam: gemi tam canla geri gelir, kalkan dolar, sıradan düşmanlar ve düşman mermileri temizlenir (boss kalır). */
    fun revive() {
        if (!isGameOver) return
        isGameOver = false
        player.hp = maxHp; player.isAlive = true
        backShieldHp = MAX_BACK_SHIELD
        enemies.removeAll { !it.isBoss }
        bullets.removeAll { b -> if (!b.isPlayerBullet) { bulletPool.recycle(b); true } else false }
        enemySpawnTimer = 2f
        effects.addShockwave(player.x, player.y, screenW, Color.CYAN)
    }

    // ---------------------------------------------------------------- ATEŞ

    private fun playerBullet(type: Int, x: Float, y: Float, vx: Float, vy: Float, w: Float, h: Float, color: Int, damage: Int) {
        val b = bulletPool.obtain()
        b.type = type; b.isPlayerBullet = true; b.x = x; b.y = y; b.vx = vx; b.vy = vy; b.width = w; b.height = h
        b.color = color; b.damage = (damage * cfg.pilotDamageMul * hangarDmg).toInt(); bullets.add(b)
    }

    /** İkiz geminin konumu: oyuncunun ekran ortasına göre simetriği. */
    private val twinX get() = (screenW - player.x).let { if (kotlin.math.abs(it - player.x) < 110f) (if (player.x < screenW / 2) player.x + 160f else player.x - 160f) else it }

    private fun shoot() {
        if (!player.isAlive || megaLaserTimer > 0f) return
        Sfx.play(if (player.gunLevel == 3) Sfx.Sound.PLASMA else Sfx.Sound.LASER)
        val offsets = if (tripleTimer > 0f) floatArrayOf(-70f, 0f, 70f) else floatArrayOf(0f)
        for (o in offsets) {
            fireFrom(player.x + o, player.y, if (o == 0f) 0f else o / 35f)
            if (twinTimer > 0f) fireFrom(twinX + o, player.y, if (o == 0f) 0f else o / 35f)
        }
    }

    /** Bir gemiden mevcut silah seviyesine göre ateş. tilt: ✖3'te yan akımların hafif açısı. */
    private fun fireFrom(px: Float, py: Float, tilt: Float) {

        // Sert atış: hasar x2.5, mermiler kalın ve turuncu
        val heavy = heavyTimer > 0f
        val dmgMul = if (heavy) 2.5f else 1f
        val bw = if (heavy) GameConstants.BULLET_WIDTH * 2.2f else GameConstants.BULLET_WIDTH
        val bh = if (heavy) GameConstants.BULLET_HEIGHT * 1.3f else GameConstants.BULLET_HEIGHT
        val bc = if (heavy) 0xFFFF6E40.toInt() else GameConstants.COLOR_PLAYER_BULLET

        when (player.gunLevel) {
            1 -> playerBullet(0, px, py - 40f, tilt, -GameConstants.BULLET_SPEED, bw, bh, bc, (15 * dmgMul).toInt())
            2 -> for (v in floatArrayOf(-6f, 0f, 6f)) playerBullet(0, px, py - 40f, v + tilt, -GameConstants.BULLET_SPEED, bw, bh, bc, (15 * dmgMul).toInt())
            3 -> playerBullet(1, px, py - 50f, tilt * 0.4f, -18f, if (heavy) 56f else 40f, if (heavy) 56f else 40f, if (heavy) 0xFFFF6E40.toInt() else 0xFFE040FB.toInt(), (80 * dmgMul).toInt())
            4 -> playerBullet(2, px, py - 400f, 0f, -60f, if (heavy) 26f else 15f, 800f, if (heavy) 0xFFFF6E40.toInt() else GameConstants.COLOR_LASER, (100 * dmgMul).toInt())
        }
        // Çoklu atış: iki yandan ek çapraz mermiler
        if (spreadTimer > 0f) {
            for (v in floatArrayOf(-12f, 12f)) playerBullet(0, px + v * 2, py - 30f, v, -GameConstants.BULLET_SPEED * 0.9f, bw, bh, 0xFFFFD740.toInt(), (15 * dmgMul).toInt())
        }
    }

    // ---------------------------------------------------------------- ÇİZİM

    fun draw(canvas: Canvas) {
        val time = System.currentTimeMillis() / 1000f
        canvas.save(); canvas.translate(effects.shakeX, effects.shakeY)
        background.draw(canvas, time)
        val paint = drawPaint.apply { reset(); isAntiAlias = true }

        powerUps.forEach { it.draw(canvas, paint) }
        enemies.forEach { it.draw(canvas, paint) }
        bullets.forEach { it.draw(canvas, paint) }

        if (megaLaserTimer > 0f && player.isAlive) {
            paint.color = 0xAAFFEA00.toInt(); paint.setShadowLayer(30f, 0f, 0f, Color.YELLOW)
            canvas.drawRect(player.x - 40f, 0f, player.x + 40f, player.y - 50f, paint)
            paint.color = Color.WHITE; canvas.drawRect(player.x - 15f, 0f, player.x + 15f, player.y - 50f, paint)
            paint.clearShadowLayer()
        }

        if (player.isAlive && twinTimer > 0f) {
            // İkiz gemi: yarı saydam, camgöbeği haleli klon (bitmeye yakın yanıp söner)
            if (twinTimer > 2f || (System.currentTimeMillis() / 120) % 2 == 0L) {
                val dx = twinX - player.x
                paint.color = 0xFF84FFFF.toInt(); paint.alpha = 50; canvas.drawCircle(twinX, player.y, player.width * 0.7f, paint)
                canvas.save(); canvas.translate(dx, 0f)
                paint.color = Color.WHITE; paint.alpha = 150
                player.draw(canvas, paint)
                canvas.restore(); paint.alpha = 255
            }
        }
        if (player.isAlive) { paint.color = Color.WHITE; paint.alpha = 255; player.draw(canvas, paint) }
        effects.draw(canvas); canvas.restore()

        // Oyun sonu / zafer ekranı Compose tarafında; burada arayüzü gizle
        if (isGameOver || isVictory) return
        drawHud(canvas, paint)
    }

    // HUD yazıları sadece değer değişince yeniden üretilir (her karede String oluşturmamak için)
    private var gunTextKey = -1L; private var gunTextCache = ""
    private fun gunText(): String {
        val key = player.gunLevel * 100_000L + level
        if (key != gunTextKey) { gunTextKey = key; gunTextCache = "SİLAH LVL ${player.gunLevel}  ·  GÜÇ x${"%.1f".format(cfg.pilotDamageMul * hangarDmg)}" }
        return gunTextCache
    }

    private fun drawHud(canvas: Canvas, paint: Paint) {
        // Arka koruma kalkanı: ekranın altında parlayan enerji bariyeri. Geçen her düşman onu zayıflatır.
        val ratio = (backShieldHp.toFloat() / MAX_BACK_SHIELD).coerceIn(0f, 1f)
        val sc = when { backShieldFlash > 0f -> Color.WHITE; ratio > 0.5f -> 0xFF18FFFF.toInt(); ratio > 0.25f -> 0xFFFFD740.toInt(); else -> 0xFFFF5252.toInt() }
        val wobble = if (ratio <= 0.25f) 0.5f + 0.5f * kotlin.math.sin(System.currentTimeMillis() / 90f) else 1f
        // Kalkanın kendisi: ekranın en altında ince parlayan çizgi
        paint.color = sc; paint.alpha = (40 * wobble + if (backShieldFlash > 0f) 70 else 0).toInt()
        canvas.drawRect(0f, screenH - 34f, screenW, screenH, paint)
        paint.alpha = (150 * wobble * ratio + 40).toInt().coerceAtMost(255); canvas.drawRect(0f, screenH - 8f, screenW, screenH, paint)
        // Kalkan can çubuğu: sol altta, biraz yukarıda
        val bl = 30f; val br = screenW * 0.6f; val bb = screenH - 80f; val bt = bb - 26f
        paint.alpha = 255; paint.color = 0x99000000.toInt(); canvas.drawRoundRect(bl, bt, br, bb, 13f, 13f, paint)
        paint.color = sc; if (ratio > 0f) canvas.drawRoundRect(bl, bt, bl + (br - bl) * ratio, bb, 13f, 13f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = 0x88FFFFFF.toInt()
        canvas.drawRoundRect(bl, bt, br, bb, 13f, 13f, paint); paint.style = Paint.Style.FILL
        uiPaint.textSize = 26f; uiPaint.color = sc
        uiPaint.setShadowLayer(4f, 2f, 2f, Color.BLACK); canvas.drawText("🛡 ARKA KALKAN  $backShieldHp%", bl + 4f, bt - 12f, uiPaint); uiPaint.clearShadowLayer()

        canvas.save(); canvas.translate(0f, hudTop)

        // Sol üst: skor, can, silah, aktif güçler
        uiPaint.textSize = 46f; uiPaint.color = Color.WHITE
        uiPaint.setShadowLayer(4f, 2f, 2f, Color.BLACK); canvas.drawText("SKOR: $score", 40f, 100f, uiPaint); uiPaint.clearShadowLayer()
        paint.color = 0x66000000; canvas.drawRoundRect(40f, 118f, 340f, 140f, 11f, 11f, paint)
        paint.color = if (player.hp > 30) 0xFF69F0AE.toInt() else 0xFFFF5252.toInt()
        val hpW = (player.hp.toFloat() / maxHp).coerceIn(0f, 1f) * 300f
        if (hpW > 0) canvas.drawRoundRect(40f, 118f, 40f + hpW, 140f, 11f, 11f, paint)
        uiPaint.textSize = 30f; uiPaint.color = 0xFFFFD740.toInt()
        canvas.drawText(gunText(), 40f, 180f, uiPaint)

        var by = 205f
        // Her karede yeni liste oluşturmamak için sabit dizilerden okunur (performans)
        for (bi in BUFF_LABELS.indices) {
            val timer = when (bi) { 0 -> tripleTimer; 1 -> twinTimer; 2 -> rapidTimer; 3 -> heavyTimer; else -> spreadTimer }
            val label = BUFF_LABELS[bi]; val color = BUFF_COLORS[bi]
            val maxT = when (bi) { 0 -> TRIPLE_TIME; 1 -> TWIN_TIME; else -> BUFF_TIME }
            if (timer <= 0f) continue
            paint.color = 0x88000000.toInt(); canvas.drawRoundRect(40f, by, 280f, by + 44f, 14f, 14f, paint)
            paint.color = color; paint.alpha = 90
            canvas.drawRoundRect(40f, by, 40f + 240f * (timer / maxT).coerceIn(0f, 1f), by + 44f, 14f, 14f, paint)
            paint.alpha = 255
            uiPaint.textSize = 24f; uiPaint.color = Color.WHITE; canvas.drawText(label, 54f, by + 30f, uiPaint)
            by += 52f
        }

        // Üst orta: bölüm adı + görev ilerlemesi
        centerPaint.textSize = 26f; centerPaint.color = 0xCCFFFFFF.toInt()
        canvas.drawText("SEVİYE $level/${SpaceStory.MAX_LEVEL}  ·  ${cfg.title.uppercase()}", screenW / 2, 50f, centerPaint)
        centerPaint.textSize = 20f; centerPaint.color = 0xFFFFD740.toInt()
        if (bestLevel > 0) canvas.drawText(if (level > bestLevel) "🏆 YENİ REKOR!" else "EN İYİ: SEVİYE $bestLevel", screenW / 2, 96f, centerPaint)
        if (phase == Phase.WAVES) {
            val prog = (kills.toFloat() / cfg.killGoal).coerceIn(0f, 1f)
            paint.color = 0x55FFFFFF; canvas.drawRoundRect(screenW / 2 - 140f, 64f, screenW / 2 + 140f, 74f, 5f, 5f, paint)
            paint.color = 0xFF40C4FF.toInt(); canvas.drawRoundRect(screenW / 2 - 140f, 64f, screenW / 2 - 140f + 280f * prog, 74f, 5f, 5f, paint)
        }

        // Boss can çubuğu
        val boss = enemies.firstOrNull { it.isBoss }
        if (boss != null) {
            centerPaint.textSize = 30f; centerPaint.color = boss.color
            canvas.drawText((boss.titleOverride ?: boss.displayName).uppercase(), screenW / 2, 198f, centerPaint)
            val l = screenW / 2 - 240f; val r = screenW / 2 + 240f
            paint.color = 0x88000000.toInt(); canvas.drawRoundRect(l, 210f, r, 232f, 11f, 11f, paint)
            paint.color = boss.color
            canvas.drawRoundRect(l, 210f, l + (r - l) * (boss.currentHp.toFloat() / boss.maxHp).coerceIn(0f, 1f), 232f, 11f, 11f, paint)
        }
        canvas.restore()

        // Sağ alt: özel güç butonları
        val left = com.miniplay.ui.theme.UiPrefs.leftHand   // sol el modu: güç butonları solda
        val btnX = if (left) 80f else screenW - 80f; var btnY = screenH - 250f
        uiPaint.textSize = 32f; uiPaint.color = Color.WHITE
        for (k in 0..2) {
            val count = when (k) { 0 -> timeFreezeCount; 1 -> megaLaserCount; else -> nukeCount }
            val icon = BTN_ICONS[k]; val color = BTN_COLORS[k]
            paint.color = if (count > 0) color else Color.DKGRAY; paint.alpha = if (count > 0) 220 else 140
            canvas.drawCircle(btnX, btnY, 50f, paint); paint.alpha = 255
            canvas.drawText("$icon x$count", if (left) btnX + 58f else btnX - 85f, btnY + 12f, uiPaint)
            btnY -= 120f
        }
    }

    fun onTouchEvent(event: MotionEvent) {
        if (isGameOver || isVictory) return
        if (event.action == MotionEvent.ACTION_DOWN) {
            val ex = event.x; val ey = event.y; val btnX = if (com.miniplay.ui.theme.UiPrefs.leftHand) 80f else screenW - 80f
            if (ex > btnX - 80f && ex < btnX + 80f) {
                if (ey > screenH - 300f && ey < screenH - 200f && timeFreezeCount > 0) { timeFreezeCount--; timeFreezeTimer = 4f; Sfx.play(Sfx.Sound.POWER_UP); effects.addShockwave(player.x, player.y, screenW, 0xFF9C27B0.toInt()); return }
                if (ey > screenH - 420f && ey < screenH - 320f && megaLaserCount > 0) { megaLaserCount--; megaLaserTimer = 3f; Sfx.play(Sfx.Sound.PLASMA); return }
                if (ey > screenH - 540f && ey < screenH - 440f && nukeCount > 0) {
                    nukeCount--; Sfx.play(Sfx.Sound.BIG_EXPLOSION)
                    // Bomba: sıradan düşmanları yok eder, boss'lara ağır hasar verir, düşman mermilerini siler
                    for (i in enemies.indices) { val e = enemies[i]; damageEnemy(e, if (e.isBoss) (e.maxHp * 0.12f).toInt() else e.currentHp + 1) }
                    bullets.forEach { if (!it.isPlayerBullet) it.isAlive = false }
                    effects.addShockwave(screenW / 2, screenH / 2, screenW, Color.WHITE); effects.startShake(30f, 0.5f); return
                }
            }
        }
        if (event.action == MotionEvent.ACTION_MOVE || event.action == MotionEvent.ACTION_DOWN) { player.targetX = event.x; player.targetY = event.y - 200f }
    }
}

private val BUFF_LABELS = arrayOf("✖3 GÜÇ", "🪞 İKİZ GEMİ", "⏩ HIZLI ATIŞ", "💥 SERT ATIŞ", "🔱 ÇOKLU ATIŞ")
private val BUFF_COLORS = intArrayOf(PowerUp.colorOf(11), PowerUp.colorOf(10), PowerUp.colorOf(6), PowerUp.colorOf(7), PowerUp.colorOf(8))
private val BTN_ICONS = arrayOf("⏱", "🔆", "💣")
private val BTN_COLORS = intArrayOf(0xFF9C27B0.toInt(), 0xFFFFEA00.toInt(), 0xFFFF5252.toInt())

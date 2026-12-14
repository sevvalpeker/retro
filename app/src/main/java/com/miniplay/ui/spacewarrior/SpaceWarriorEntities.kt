package com.miniplay.ui.spacewarrior

import android.content.Context
import android.graphics.*
import kotlin.math.*

abstract class Entity {
    var x: Float = 0f; var y: Float = 0f
    var width: Float = 0f; var height: Float = 0f
    var isAlive: Boolean = true; var vx: Float = 0f; var vy: Float = 0f
    fun collidesWith(other: Entity): Boolean {
        return MathUtils.rectIntersects(x - width*0.4f, y - height*0.4f, width*0.8f, height*0.8f, other.x - other.width*0.4f, other.y - other.height*0.4f, other.width*0.8f, other.height*0.8f)
    }
    open fun update(deltaTime: Float) { x += vx * deltaTime * 60f; y += vy * deltaTime * 60f }
    abstract fun draw(canvas: Canvas, paint: Paint)
}

// ============================================================================
// OYUNCU
// ============================================================================

class PlayerShip(val screenW: Float, val screenH: Float, val context: Context) : Entity() {
    var hp = GameConstants.PLAYER_BASE_HP; var shield = 0
    private var isInvincible = false; private var invincibilityTime = 0L
    var gunLevel = 1; var energyCharge = 0f
    var tint: ColorFilter? = null   // hangarda seçilen geminin rengi
    var targetX = screenW/2; var targetY = screenH*0.8f

    private var shipBitmap: Bitmap? = null

    init {
        width = 150f; height = 150f; x = targetX; y = targetY
        try {
            // Doğrudan referans: paket adı değişse de, kod küçültmede de güvenle bulunur
            val raw: Bitmap? = BitmapFactory.decodeResource(context.resources, com.miniplay.R.drawable.player_ship)
            if (raw != null) {
                // Oran korunarak ölçeklenir (gemi basık görünmesin)
                val h = height * 1.15f; val w = h * raw.width / raw.height
                shipBitmap = Bitmap.createScaledBitmap(raw, w.toInt(), h.toInt(), true)
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun takeDamage(dmg: Int): Boolean {
        if (isInvincible) return false
        if (shield > 0) { shield -= dmg; if (shield < 0) { hp += shield; shield = 0 } } else { hp -= dmg; if (gunLevel > 1) gunLevel-- }
        isInvincible = true; invincibilityTime = System.currentTimeMillis()
        if (hp <= 0) isAlive = false
        return true
    }

    override fun update(deltaTime: Float) {
        if (isInvincible && System.currentTimeMillis() - invincibilityTime > GameConstants.PLAYER_INVINCIBLE_DURATION) isInvincible = false
        if (energyCharge > 0) energyCharge -= deltaTime
        x += (targetX - x) * 20f * deltaTime; y += (targetY - y) * 20f * deltaTime
        x = MathUtils.clamp(x, width / 2, screenW - width / 2); y = MathUtils.clamp(y, height / 2, screenH - height / 2)
    }

    override fun draw(canvas: Canvas, paint: Paint) {
        if (isInvincible && (System.currentTimeMillis() / 100) % 2 == 0L) return
        val bmp = shipBitmap
        if (bmp != null) {
            paint.colorFilter = tint
            canvas.drawBitmap(bmp, x - bmp.width / 2f, y - bmp.height / 2f, paint)
            paint.colorFilter = null
        } else {
            paint.color = Color.WHITE
            val p = Path(); p.moveTo(x, y - 50f); p.lineTo(x + 50f, y + 40f); p.lineTo(x, y + 20f); p.lineTo(x - 50f, y + 40f); p.close()
            canvas.drawPath(p, paint)
        }
        if (shield > 0) {
            paint.style = Paint.Style.FILL; paint.color = 0x3300E5FF; canvas.drawCircle(x, y, width * 0.72f, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f; paint.color = 0xAA80F0FF.toInt(); canvas.drawCircle(x, y, width * 0.72f, paint)
            paint.style = Paint.Style.FILL
        }
    }
}

/** type: 0 normal, 1 plazma, 2 lazer, 3 düşman mermisi */
class BulletEntity(var type: Int) : Entity() {
    var damage = GameConstants.BULLET_DAMAGE; var isPlayerBullet = true; var color = Color.WHITE
    override fun draw(canvas: Canvas, paint: Paint) {
        paint.color = color
        when (type) {
            1 -> { paint.setShadowLayer(15f, 0f, 0f, color); canvas.drawCircle(x, y, width/2, paint); paint.color = Color.WHITE; canvas.drawCircle(x, y, width/4, paint) }
            3 -> { // düşman mermisi: parlak çekirdekli küre
                paint.alpha = 90; canvas.drawCircle(x, y, width * 0.9f, paint)
                paint.alpha = 255; canvas.drawCircle(x, y, width / 2, paint)
                paint.color = Color.WHITE; canvas.drawCircle(x, y, width / 5, paint)
            }
            else -> { paint.setShadowLayer(15f, 0f, 0f, color); canvas.drawRoundRect(x - width/2, y - height/2, x + width/2, y + height/2, 10f, 10f, paint) }
        }
        paint.clearShadowLayer()
    }
}

// ============================================================================
// DÜŞMAN TABANI
// ============================================================================

enum class EnemyTier { NORMAL, ELITE, OMEGA }

/** Düşmanın attığı mermi isteği (motor bunu gerçek mermiye çevirir). Hızlar 60 fps'teki kare başına birimdir. */
class EnemyShot(val x: Float, val y: Float, val vx: Float, val vy: Float, val size: Float, val color: Int, val damage: Int)

abstract class Enemy(val tier: EnemyTier = EnemyTier.NORMAL) : Entity() {
    var currentHp = 50; var maxHp = 50; var scoreValue = 100; var flashTimer = 0f; var color = Color.RED
    val path = Path(); val spawnedMinions = ArrayList<Enemy>()
    val shots = ArrayList<EnemyShot>()
    var aimX = 0f; var aimY = 0f          // oyuncunun konumu (motor her karede günceller)
    var escaped = false                    // ekrandan yandan çıktı (arka kalkana zarar verir)
    var speedMul = 1f                      // seviyeye göre hareket hızı çarpanı
    var fireMul = 1f                       // seviyeye göre ateş sıklığı çarpanı
    /** Bu düşman öldürülemeden geçerse arka kalkana vereceği temel hasar. */
    open val leakDamage = 8
    open val isBoss = false
    open val displayName = ""
    var titleOverride: String? = null      // seviyeye özel boss adı ("Hydra MK-7")
    protected var age = 0f
    val tierMultiplier = when(tier) { EnemyTier.NORMAL -> 1f; EnemyTier.ELITE -> 2.5f; EnemyTier.OMEGA -> 5f }

    override fun update(deltaTime: Float) {
        x += vx * deltaTime * 60f * speedMul; y += vy * deltaTime * 60f * speedMul
        age += deltaTime; if (flashTimer > 0f) flashTimer -= deltaTime
    }
    fun applyTierStats() { maxHp = (maxHp * tierMultiplier).toInt(); currentHp = maxHp; scoreValue = (scoreValue * tierMultiplier).toInt() }

    protected fun hit(c: Int) = if (flashTimer > 0f) Color.WHITE else c

    fun drawHpBar(canvas: Canvas, paint: Paint, yOffset: Float = 15f) {
        if (currentHp >= maxHp) return // tam canlıyken çubuk gösterme (sade görünüm)
        val top = y - height/2 - yOffset - 8f
        paint.color = 0x88000000.toInt(); canvas.drawRoundRect(x - width/2, top, x + width/2, top + 8f, 4f, 4f, paint)
        paint.color = when(tier) { EnemyTier.NORMAL -> 0xFF69F0AE.toInt(); EnemyTier.ELITE -> 0xFFE040FB.toInt(); EnemyTier.OMEGA -> Color.YELLOW }
        val r = (currentHp.toFloat() / maxHp).coerceIn(0f, 1f)
        canvas.drawRoundRect(x - width/2, top, x - width/2 + width * r, top + 8f, 4f, 4f, paint)
    }

    /** Elit düşmanların etrafında renkli parıltı. */
    protected fun drawAura(canvas: Canvas, paint: Paint) {
        val c = when (tier) { EnemyTier.NORMAL -> return; EnemyTier.ELITE -> 0xFFE040FB.toInt(); EnemyTier.OMEGA -> Color.YELLOW }
        paint.color = c; paint.alpha = 55; canvas.drawCircle(x, y, width * 0.75f, paint); paint.alpha = 255
    }

    /** Motor ateşini (yukarı bakan, çünkü düşmanlar aşağı uçar). */
    protected fun engineGlow(canvas: Canvas, paint: Paint, ex: Float, ey: Float, r: Float, c: Int) {
        val flicker = 1f + 0.25f * sin(age * 40f)
        paint.color = c; paint.alpha = 80; canvas.drawCircle(ex, ey, r * 2f * flicker, paint)
        paint.alpha = 255; canvas.drawCircle(ex, ey, r * flicker, paint)
        paint.color = Color.WHITE; canvas.drawCircle(ex, ey, r * 0.45f, paint)
    }

    /** Oyuncuya nişan alarak ateş (spread: radyan cinsinden açı sapmaları). */
    protected fun fireAt(speed: Float, size: Float = 16f, color: Int = 0xFFFF5470.toInt(), damage: Int = 10, spread: FloatArray = floatArrayOf(0f), fromY: Float = y + height / 2) {
        val ang = atan2(aimY - fromY, aimX - x)
        for (a in spread) shots.add(EnemyShot(x, fromY, cos(ang + a) * speed, sin(ang + a) * speed, size, color, damage))
    }

    /** Her yöne halka şeklinde ateş. */
    protected fun fireRing(count: Int, speed: Float, offset: Float = 0f, size: Float = 15f, color: Int = 0xFFFF9800.toInt(), damage: Int = 10) {
        for (i in 0 until count) {
            val a = offset + i * (2 * PI.toFloat() / count)
            shots.add(EnemyShot(x, y, cos(a) * speed, sin(a) * speed, size, color, damage))
        }
    }
}

// ============================================================================
// SIRADAN DÜŞMAN GEMİLERİ (burunları aşağı bakar)
// ============================================================================

/** Akıncı: hızlı, zikzak çizen hafif avcı uçağı. */
class ScoutEnemy(tier: EnemyTier = EnemyTier.NORMAL) : Enemy(tier) {
    init { maxHp = 80; width = 84f; height = 84f; color = 0xFFE0408A.toInt(); scoreValue = 120; applyTierStats() }
    override fun update(deltaTime: Float) { vy = 6f; vx = sin(age * 3f) * 5f; super.update(deltaTime) }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 84f
        drawAura(canvas, paint)
        engineGlow(canvas, paint, x, y - 34 * s, 6 * s, 0xFFFF80C0.toInt())
        // kanatlar
        path.reset(); path.moveTo(x, y + 6 * s); path.lineTo(x + 42 * s, y - 20 * s); path.lineTo(x + 34 * s, y - 30 * s)
        path.lineTo(x, y - 14 * s); path.lineTo(x - 34 * s, y - 30 * s); path.lineTo(x - 42 * s, y - 20 * s); path.close()
        paint.color = hit(color); canvas.drawPath(path, paint)
        // gövde
        path.reset(); path.moveTo(x, y + 40 * s); path.lineTo(x + 11 * s, y + 4 * s); path.lineTo(x + 8 * s, y - 32 * s)
        path.lineTo(x - 8 * s, y - 32 * s); path.lineTo(x - 11 * s, y + 4 * s); path.close()
        paint.color = hit(0xFF3A1F4F.toInt()); canvas.drawPath(path, paint)
        // kanat uçlarındaki ışıklar + kokpit
        paint.color = 0xFFFFC1E3.toInt(); canvas.drawCircle(x + 38 * s, y - 22 * s, 3.5f * s, paint); canvas.drawCircle(x - 38 * s, y - 22 * s, 3.5f * s, paint)
        paint.color = 0xFFFF80C0.toInt(); canvas.drawOval(x - 5 * s, y + 4 * s, x + 5 * s, y + 22 * s, paint)
        drawHpBar(canvas, paint)
    }
}

/** Dalgıç: oyuncuya dalan, kırmızı çekirdekli kamikaze gemisi. */
class KamikazeEnemy(var targetX: Float, tier: EnemyTier = EnemyTier.NORMAL) : Enemy(tier) {
    override val leakDamage = 10
    init { maxHp = 40; width = 56f; height = 70f; color = 0xFFFF5252.toInt(); scoreValue = 150; applyTierStats() }
    override fun update(deltaTime: Float) { val dx = targetX - x; vx = if (dx > 0) 2.5f else -2.5f; vy = 9f; super.update(deltaTime) }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 56f
        drawAura(canvas, paint)
        engineGlow(canvas, paint, x, y - 32 * s, 5 * s, 0xFFFFAB40.toInt())
        // yan kanatçıklar
        path.reset(); path.moveTo(x, y - 6 * s); path.lineTo(x + 26 * s, y - 30 * s); path.lineTo(x + 12 * s, y - 2 * s)
        path.lineTo(x, y + 12 * s); path.lineTo(x - 12 * s, y - 2 * s); path.lineTo(x - 26 * s, y - 30 * s); path.close()
        paint.color = hit(0xFF5D1A1A.toInt()); canvas.drawPath(path, paint)
        // iğne gövde
        path.reset(); path.moveTo(x, y + 36 * s); path.lineTo(x + 9 * s, y - 10 * s); path.lineTo(x, y - 32 * s); path.lineTo(x - 9 * s, y - 10 * s); path.close()
        paint.color = hit(0xFF8B2C2C.toInt()); canvas.drawPath(path, paint)
        // nabız gibi atan çekirdek
        val pulse = 1f + 0.3f * sin(age * 18f)
        paint.color = color; paint.alpha = 90; canvas.drawCircle(x, y + 4 * s, 13 * s * pulse, paint)
        paint.alpha = 255; canvas.drawCircle(x, y + 4 * s, 7 * s, paint)
        paint.color = 0xFFFFE0E0.toInt(); canvas.drawCircle(x, y + 4 * s, 3 * s, paint)
    }
}

/** Bombardıman: yavaş, çok dayanıklı, iki motorlu ağır gemi. */
class HeavyEnemy(tier: EnemyTier = EnemyTier.NORMAL) : Enemy(tier) {
    override val leakDamage = 20
    init { maxHp = 300; width = 130f; height = 110f; color = 0xFFFF7A30.toInt(); scoreValue = 400; applyTierStats() }
    override fun update(deltaTime: Float) { vy = 3f; vx = 0f; super.update(deltaTime) }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 130f
        drawAura(canvas, paint)
        engineGlow(canvas, paint, x - 40 * s, y - 50 * s, 8 * s, 0xFFFFB74D.toInt())
        engineGlow(canvas, paint, x + 40 * s, y - 50 * s, 8 * s, 0xFFFFB74D.toInt())
        // geniş kanatlar
        path.reset(); path.moveTo(x - 65 * s, y - 10 * s); path.lineTo(x + 65 * s, y - 10 * s); path.lineTo(x + 50 * s, y + 18 * s); path.lineTo(x - 50 * s, y + 18 * s); path.close()
        paint.color = hit(0xFF4A2A1A.toInt()); canvas.drawPath(path, paint)
        // motor kapsülleri
        paint.color = hit(0xFF6D3B22.toInt())
        canvas.drawRoundRect(x - 52 * s, y - 48 * s, x - 28 * s, y + 14 * s, 10 * s, 10 * s, paint)
        canvas.drawRoundRect(x + 28 * s, y - 48 * s, x + 52 * s, y + 14 * s, 10 * s, 10 * s, paint)
        // zırhlı gövde
        path.reset(); path.moveTo(x, y + 55 * s); path.lineTo(x + 24 * s, y + 25 * s); path.lineTo(x + 22 * s, y - 45 * s); path.lineTo(x - 22 * s, y - 45 * s); path.lineTo(x - 24 * s, y + 25 * s); path.close()
        paint.color = hit(0xFF8A4A26.toInt()); canvas.drawPath(path, paint)
        // zırh plakası çizgileri + turuncu ışıklar
        paint.color = hit(color); canvas.drawRect(x - 18 * s, y - 6 * s, x + 18 * s, y - 1 * s, paint); canvas.drawRect(x - 16 * s, y + 10 * s, x + 16 * s, y + 15 * s, paint)
        paint.color = 0xFFFFD180.toInt(); canvas.drawCircle(x, y + 34 * s, 6 * s, paint)
        drawHpBar(canvas, paint)
    }
}

/** Avcı gemisi: ekranın üst kısmında durur, oyuncuya nişan alarak ateş eder, sonra yandan kaçar. */
class GunshipEnemy(private val screenW: Float, tier: EnemyTier = EnemyTier.NORMAL) : Enemy(tier) {
    private val stopY = 260f + (Math.random() * 260).toFloat()
    private var fireTimer = 1.2f
    private var leaving = false
    override val leakDamage = 12
    init { maxHp = 160; width = 104f; height = 90f; color = 0xFF1DE9B6.toInt(); scoreValue = 300; applyTierStats() }
    override fun update(deltaTime: Float) {
        if (leaving) {
            vy = -1f; vx = if (x < screenW / 2) -9f else 9f
            if (x < -150f || x > screenW + 150f) { escaped = true }
        } else if (y < stopY) { vy = 5f; vx = 0f }
        else {
            vy = 0f; vx = sin(age * 1.5f) * 3f
            fireTimer -= deltaTime * fireMul
            if (fireTimer <= 0f) { fireAt(10f, damage = 10); fireTimer = if (tier == EnemyTier.NORMAL) 1.7f else 1.1f }
            if (age > 9f) leaving = true
        }
        super.update(deltaTime)
    }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 104f
        drawAura(canvas, paint)
        engineGlow(canvas, paint, x - 18 * s, y - 40 * s, 6 * s, 0xFF64FFDA.toInt())
        engineGlow(canvas, paint, x + 18 * s, y - 40 * s, 6 * s, 0xFF64FFDA.toInt())
        // çekiç başlı gövde
        path.reset(); path.moveTo(x - 52 * s, y + 8 * s); path.lineTo(x - 30 * s, y - 36 * s); path.lineTo(x + 30 * s, y - 36 * s)
        path.lineTo(x + 52 * s, y + 8 * s); path.lineTo(x + 20 * s, y + 18 * s); path.lineTo(x, y + 44 * s); path.lineTo(x - 20 * s, y + 18 * s); path.close()
        paint.color = hit(0xFF173A40.toInt()); canvas.drawPath(path, paint)
        paint.color = hit(0xFF0E7C6B.toInt()); canvas.drawRect(x - 40 * s, y - 4 * s, x + 40 * s, y + 4 * s, paint)
        // namlu: ateş etmeden önce parlar
        val charge = (1f - (fireTimer / 1.7f)).coerceIn(0f, 1f)
        paint.color = color; paint.alpha = (60 + 160 * charge).toInt(); canvas.drawCircle(x, y + 36 * s, (6 + 8 * charge) * s, paint)
        paint.alpha = 255; paint.color = 0xFFB9FFF0.toInt(); canvas.drawCircle(x, y + 36 * s, 4 * s, paint)
        drawHpBar(canvas, paint)
    }
}

// ============================================================================
// BOSS'LAR
// ============================================================================

/** 2. bölüm boss'u: kamikaze dalgıçları fırlatan dev taşıyıcı. */
class CarrierBoss(val screenW: Float) : Enemy() {
    override val isBoss = true
    override val displayName = "Taşıyıcı Hydra"
    private var spawnTimer = 0f; private var fireTimer = 1.5f
    init { maxHp = 2500; currentHp = 2500; width = 300f; height = 200f; color = 0xFFFF9800.toInt(); scoreValue = 5000 }
    override fun update(deltaTime: Float) {
        super.update(deltaTime)
        if (y < 230f) { vy = 3f; vx = 0f } else { vy = 0f; vx = sin(age * 0.6f) * 3f }
        if (y >= 230f) {
            spawnTimer += deltaTime * fireMul; fireTimer -= deltaTime * fireMul
            if (spawnTimer >= 2.8f) {
                spawnedMinions.add(KamikazeEnemy(aimX - 150f).apply { this.x = this@CarrierBoss.x - 90f; this.y = this@CarrierBoss.y + 80f })
                spawnedMinions.add(KamikazeEnemy(aimX + 150f).apply { this.x = this@CarrierBoss.x + 90f; this.y = this@CarrierBoss.y + 80f })
                spawnTimer = 0f
            }
            if (fireTimer <= 0f) { fireAt(9f, spread = floatArrayOf(-0.25f, 0f, 0.25f)); fireTimer = 2f }
        }
    }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 300f
        for (ex in listOf(-90f, 0f, 90f)) engineGlow(canvas, paint, x + ex * s, y - 98 * s, 12 * s, 0xFFFFB74D.toInt())
        // yan kanatlar
        path.reset(); path.moveTo(x - 150 * s, y - 40 * s); path.lineTo(x - 60 * s, y - 80 * s); path.lineTo(x + 60 * s, y - 80 * s); path.lineTo(x + 150 * s, y - 40 * s)
        path.lineTo(x + 120 * s, y + 30 * s); path.lineTo(x - 120 * s, y + 30 * s); path.close()
        paint.color = hit(0xFF3E2A1C.toInt()); canvas.drawPath(path, paint)
        // ana gövde
        path.reset(); path.moveTo(x - 70 * s, y - 90 * s); path.lineTo(x + 70 * s, y - 90 * s); path.lineTo(x + 80 * s, y + 60 * s); path.lineTo(x, y + 100 * s); path.lineTo(x - 80 * s, y + 60 * s); path.close()
        paint.color = hit(0xFF5A3A22.toInt()); canvas.drawPath(path, paint)
        // hangar kapakları (dalgıçlar buradan çıkar)
        val open = (spawnTimer / 2.8f).coerceIn(0f, 1f)
        paint.color = 0xFF1A0F08.toInt(); canvas.drawRect(x - 110 * s, y + 10 * s, x - 70 * s, y + 30 * s, paint); canvas.drawRect(x + 70 * s, y + 10 * s, x + 110 * s, y + 30 * s, paint)
        paint.color = color; paint.alpha = (80 + 175 * open).toInt()
        canvas.drawRect(x - 106 * s, y + 14 * s, x - 74 * s, y + 26 * s, paint); canvas.drawRect(x + 74 * s, y + 14 * s, x + 106 * s, y + 26 * s, paint)
        paint.alpha = 255
        // köprü ve ışık şeritleri
        paint.color = hit(color); canvas.drawRect(x - 50 * s, y - 20 * s, x + 50 * s, y - 12 * s, paint)
        paint.color = 0xFFFFE0B2.toInt(); canvas.drawCircle(x, y + 50 * s, 12 * s, paint)
    }
}

/** 3. bölüm boss'u: etrafında dönen 4 drone ve halka ateşi. */
class SwarmBoss(val screenW: Float) : Enemy() {
    override val isBoss = true
    override val displayName = "Yörünge Muhafızı"
    private var orbitAngle = 0f; private var ringTimer = 2f; private var ringOffset = 0f
    init { maxHp = 4000; currentHp = 4000; width = 200f; height = 200f; color = 0xFFD500F9.toInt(); scoreValue = 10000 }
    override fun update(deltaTime: Float) {
        super.update(deltaTime)
        if (y < 270f) { vy = 2f; vx = 0f } else { vy = 0f; vx = sin(age * 0.8f) * 4f }
        orbitAngle += deltaTime * 2f
        if (y >= 270f) {
            ringTimer -= deltaTime * fireMul
            if (ringTimer <= 0f) { fireRing(if (fireMul > 1.5f) 14 else 10, 7f, ringOffset, color = 0xFFEA80FC.toInt()); ringOffset += 0.3f; ringTimer = 2.2f }
        }
    }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 200f
        // dış halka
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 6 * s; paint.color = 0x88EA80FC.toInt(); canvas.drawCircle(x, y, 150 * s, paint); paint.style = Paint.Style.FILL
        // çekirdek gemi: sekizgen
        path.reset()
        for (i in 0 until 8) { val a = i * PI.toFloat() / 4 + PI.toFloat() / 8; val px = x + cos(a) * 90 * s; val py = y + sin(a) * 90 * s; if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
        path.close(); paint.color = hit(0xFF2D1240.toInt()); canvas.drawPath(path, paint)
        paint.color = hit(0xFF5E1F80.toInt()); canvas.drawCircle(x, y, 60 * s, paint)
        val pulse = 1f + 0.12f * sin(age * 6f)
        paint.color = color; paint.alpha = 90; canvas.drawCircle(x, y, 44 * s * pulse, paint)
        paint.alpha = 255; canvas.drawCircle(x, y, 28 * s, paint)
        paint.color = 0xFFF3E5F5.toInt(); canvas.drawCircle(x, y, 12 * s, paint)
        // dönen drone'lar (küçük gemiler)
        for (i in 0..3) {
            val a = orbitAngle + i * PI.toFloat() / 2
            val ox = x + cos(a) * 150 * s; val oy = y + sin(a) * 150 * s
            paint.color = 0xFF80DEEA.toInt(); paint.alpha = 70; canvas.drawCircle(ox, oy, 26 * s, paint); paint.alpha = 255
            path.reset(); path.moveTo(ox, oy + 18 * s); path.lineTo(ox + 16 * s, oy - 12 * s); path.lineTo(ox, oy - 4 * s); path.lineTo(ox - 16 * s, oy - 12 * s); path.close()
            paint.color = 0xFF4DD0E1.toInt(); canvas.drawPath(path, paint)
        }
    }
}

/** 4. bölüm boss'u: kalkanı açılıp kapanan kruvazör. Kalkan açıkken hasar almaz. */
class ShieldBoss(val screenW: Float) : Enemy() {
    override val isBoss = true
    override val displayName = "Kalkan Kruvazörü Aegis"
    var isShieldActive = true; private var stateTimer = 0f; private var fireTimer = 0f
    init { maxHp = 7000; currentHp = 7000; width = 280f; height = 170f; color = 0xFF00B0FF.toInt(); scoreValue = 12000 }
    override fun update(deltaTime: Float) {
        super.update(deltaTime)
        if (y < 270f) { vy = 2f; vx = 0f } else { vy = 0f; vx = sin(age * 0.7f) * 3f }
        if (y >= 270f) {
            stateTimer += deltaTime
            if (isShieldActive) {
                if (stateTimer > 4f / fireMul.coerceAtLeast(0.7f)) { isShieldActive = false; stateTimer = 0f }
            } else {
                // Kalkan kapalıyken öfkeyle ateş eder ve yardımcı çağırır
                fireTimer -= deltaTime * fireMul
                if (fireTimer <= 0f) { fireAt(10f, spread = floatArrayOf(-0.4f, -0.2f, 0f, 0.2f, 0.4f), color = 0xFF40C4FF.toInt()); fireTimer = 1.1f }
                if (stateTimer > 2.8f) { isShieldActive = true; stateTimer = 0f }
                if (stateTimer > 1f && spawnedMinions.isEmpty() && Math.random() < 0.02) {
                    spawnedMinions.add(GunshipEnemy(screenW).apply { this.x = this@ShieldBoss.x - 110f; this.y = this@ShieldBoss.y + 60f })
                }
            }
        }
    }
    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 280f
        for (ex in listOf(-70f, 70f)) engineGlow(canvas, paint, x + ex * s, y - 80 * s, 12 * s, 0xFF80D8FF.toInt())
        // kanatlar
        path.reset(); path.moveTo(x - 140 * s, y + 10 * s); path.lineTo(x - 90 * s, y - 70 * s); path.lineTo(x + 90 * s, y - 70 * s); path.lineTo(x + 140 * s, y + 10 * s); path.lineTo(x + 60 * s, y + 40 * s); path.lineTo(x - 60 * s, y + 40 * s); path.close()
        paint.color = hit(0xFF0D2A3E.toInt()); canvas.drawPath(path, paint)
        // gövde
        path.reset(); path.moveTo(x - 50 * s, y - 80 * s); path.lineTo(x + 50 * s, y - 80 * s); path.lineTo(x + 46 * s, y + 50 * s); path.lineTo(x, y + 90 * s); path.lineTo(x - 46 * s, y + 50 * s); path.close()
        paint.color = hit(0xFF154A6B.toInt()); canvas.drawPath(path, paint)
        // kalkan jeneratörleri (kalkan açıkken parlar)
        paint.color = if (isShieldActive) 0xFF80D8FF.toInt() else 0xFF37474F.toInt()
        canvas.drawCircle(x - 105 * s, y - 10 * s, 12 * s, paint); canvas.drawCircle(x + 105 * s, y - 10 * s, 12 * s, paint)
        paint.color = hit(color); canvas.drawCircle(x, y + 50 * s, 14 * s, paint)
        if (isShieldActive) {
            val pulse = 1f + 0.03f * sin(age * 8f)
            paint.color = 0x3300E5FF; canvas.drawCircle(x, y, width * 0.68f * pulse, paint)
            paint.color = 0xAA80F0FF.toInt(); paint.style = Paint.Style.STROKE; paint.strokeWidth = 6f
            canvas.drawCircle(x, y, width * 0.68f * pulse, paint); paint.style = Paint.Style.FILL
        }
    }
}

/**
 * SON BOSS: Tiran Kraal'ın ana gemisi Leviathan.
 * 3 aşama: %66 ve %33 cana inince öfkelenir; saldırıları yoğunlaşır.
 */
class LeviathanBoss(val screenW: Float) : Enemy() {
    override val isBoss = true
    override val displayName = "Leviathan"
    var phase = 1; private set
    private var aimTimer = 2f; private var ringTimer = 3f; private var spawnTimer = 4f; private var spiralTimer = 0f; private var spiralAngle = 0f
    init { maxHp = 16000; currentHp = 16000; width = 760f; height = 330f; color = 0xFFB388FF.toInt(); scoreValue = 30000 }

    override fun update(deltaTime: Float) {
        super.update(deltaTime)
        if (y < 300f) { vy = 1.6f; vx = 0f; return }
        vy = 0f; vx = sin(age * 0.45f) * (if (phase == 3) 3.5f else 2f)
        x = x.coerceIn(width * 0.35f, screenW - width * 0.35f)

        val r = currentHp.toFloat() / maxHp
        phase = when { r > 0.66f -> 1; r > 0.33f -> 2; else -> 3 }
        color = when (phase) { 1 -> 0xFFB388FF.toInt(); 2 -> 0xFFFFAB40.toInt(); else -> 0xFFFF5252.toInt() }

        aimTimer -= deltaTime * fireMul; ringTimer -= deltaTime * fireMul; spawnTimer -= deltaTime * fireMul
        when (phase) {
            1 -> {
                if (aimTimer <= 0f) { fireAt(10f, spread = floatArrayOf(-0.2f, 0f, 0.2f), color = 0xFFB388FF.toInt(), fromY = y + 120f); aimTimer = 1.5f }
                if (spawnTimer <= 0f) { spawnScouts(); spawnTimer = 6f }
            }
            2 -> {
                if (ringTimer <= 0f) { fireRing(14, 7f, age, color = 0xFFFFAB40.toInt()); ringTimer = 2.2f }
                if (aimTimer <= 0f) { fireAt(13f, color = 0xFFFFD180.toInt(), fromY = y + 120f); aimTimer = 1.2f }
                if (spawnTimer <= 0f) {
                    spawnedMinions.add(KamikazeEnemy(aimX).apply { this.x = this@LeviathanBoss.x - 250f; this.y = this@LeviathanBoss.y + 100f })
                    spawnedMinions.add(KamikazeEnemy(aimX).apply { this.x = this@LeviathanBoss.x + 250f; this.y = this@LeviathanBoss.y + 100f })
                    spawnTimer = 6f
                }
            }
            else -> {
                spiralTimer -= deltaTime * fireMul.coerceAtMost(1.5f)
                if (spiralTimer <= 0f) {
                    for (k in 0 until 2) {
                        val a = spiralAngle + k * PI.toFloat()
                        shots.add(EnemyShot(x, y + 40f, cos(a) * 7.5f, sin(a) * 7.5f, 14f, 0xFFFF5252.toInt(), 10))
                    }
                    spiralAngle += 0.33f; spiralTimer = 0.14f
                }
                if (aimTimer <= 0f) { fireAt(11f, spread = floatArrayOf(-0.35f, -0.17f, 0f, 0.17f, 0.35f), color = 0xFFFF8A80.toInt(), fromY = y + 120f); aimTimer = 2.6f }
            }
        }
    }

    private fun spawnScouts() {
        spawnedMinions.add(ScoutEnemy().apply { this.x = this@LeviathanBoss.x - 300f; this.y = this@LeviathanBoss.y + 60f })
        spawnedMinions.add(ScoutEnemy().apply { this.x = this@LeviathanBoss.x + 300f; this.y = this@LeviathanBoss.y + 60f })
    }

    override fun draw(canvas: Canvas, paint: Paint) {
        val s = width / 760f
        // motorlar (üstte, mavi)
        for (ex in listOf(-180f, -60f, 60f, 180f)) engineGlow(canvas, paint, x + ex * s, y - 160 * s, 16 * s, 0xFF82B1FF.toInt())
        // dev kanatlar
        path.reset()
        path.moveTo(x - 380 * s, y - 40 * s); path.lineTo(x - 250 * s, y - 140 * s); path.lineTo(x + 250 * s, y - 140 * s); path.lineTo(x + 380 * s, y - 40 * s)
        path.lineTo(x + 330 * s, y + 30 * s); path.lineTo(x + 160 * s, y + 60 * s); path.lineTo(x - 160 * s, y + 60 * s); path.lineTo(x - 330 * s, y + 30 * s); path.close()
        paint.color = hit(0xFF161A28.toInt()); canvas.drawPath(path, paint)
        // zırh plakaları
        paint.color = hit(0xFF252B40.toInt())
        canvas.drawRect(x - 330 * s, y - 60 * s, x - 170 * s, y - 20 * s, paint); canvas.drawRect(x + 170 * s, y - 60 * s, x + 330 * s, y - 20 * s, paint)
        // ana gövde (aşağı bakan dev burun)
        path.reset()
        path.moveTo(x - 140 * s, y - 160 * s); path.lineTo(x + 140 * s, y - 160 * s); path.lineTo(x + 170 * s, y + 40 * s)
        path.lineTo(x + 70 * s, y + 140 * s); path.lineTo(x, y + 165 * s); path.lineTo(x - 70 * s, y + 140 * s); path.lineTo(x - 170 * s, y + 40 * s); path.close()
        paint.color = hit(0xFF2C3350.toInt()); canvas.drawPath(path, paint)
        // aşamaya göre renk değiştiren ışık şeritleri
        paint.color = color
        canvas.drawRect(x - 300 * s, y - 8 * s, x - 180 * s, y + 2 * s, paint); canvas.drawRect(x + 180 * s, y - 8 * s, x + 300 * s, y + 2 * s, paint)
        canvas.drawRect(x - 100 * s, y - 120 * s, x + 100 * s, y - 110 * s, paint)
        // taretler
        for (tx in listOf(-260f, -130f, 130f, 260f)) {
            paint.color = 0xFF0B0E18.toInt(); canvas.drawCircle(x + tx * s, y + 30 * s, 20 * s, paint)
            paint.color = color; canvas.drawCircle(x + tx * s, y + 30 * s, 9 * s, paint)
        }
        // çekirdek: aşama ilerledikçe büyür ve hızlı atar
        val pulse = 1f + (0.08f * phase) * sin(age * (4f + phase * 3f))
        paint.color = color; paint.alpha = 70; canvas.drawCircle(x, y + 30 * s, 90 * s * pulse, paint)
        paint.alpha = 150; canvas.drawCircle(x, y + 30 * s, 60 * s * pulse, paint)
        paint.alpha = 255; canvas.drawCircle(x, y + 30 * s, 38 * s, paint)
        paint.color = Color.WHITE; canvas.drawCircle(x, y + 30 * s, 16 * s, paint)
        // burun ucu ışığı
        paint.color = color; canvas.drawCircle(x, y + 145 * s, 10 * s, paint)
    }
}

// ============================================================================
// GÜÇLENDİRMELER
// ============================================================================

/**
 * type: 0 silah seviyesi, 1 kalkan, 2 can, 3 +bomba, 4 +mega lazer, 5 +zaman dondurma,
 *       6 hızlı atış (8 sn), 7 sert atış (8 sn), 8 çoklu atış (8 sn), 9 arka kalkan onarımı,
 *       10 ikiz gemi (simetrik klon, 12 sn), 11 ✖3 güç (üçlü ateş, 10 sn; sadece zor bölümlerde)
 */
class PowerUp(val type: Int) : Entity() {
    private var age = 0f
    init { width = 76f; height = 76f; vy = 3.5f }
    override fun update(deltaTime: Float) { age += deltaTime; super.update(deltaTime) }

    override fun draw(canvas: Canvas, paint: Paint) {
        val c = colorOf(type)
        val pulse = 1f + 0.1f * sin(age * 6f)
        paint.color = c; paint.alpha = 60; canvas.drawCircle(x, y, 44f * pulse, paint)
        paint.alpha = 255; paint.color = 0xEE101425.toInt(); canvas.drawCircle(x, y, 30f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = c; canvas.drawCircle(x, y, 30f, paint); paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER; paint.textSize = if (type == 11) 24f else 30f; paint.color = Color.WHITE
        canvas.drawText(iconOf(type), x, y + 11f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    companion object {
        fun colorOf(type: Int) = when (type) {
            0 -> 0xFF00E5FF.toInt(); 1 -> 0xFF448AFF.toInt(); 2 -> 0xFF00E676.toInt(); 3 -> 0xFFFF5252.toInt()
            4 -> 0xFFFFEA00.toInt(); 5 -> 0xFFB388FF.toInt(); 6 -> 0xFF40C4FF.toInt(); 7 -> 0xFFFF6E40.toInt(); 9 -> 0xFF18FFFF.toInt(); 10 -> 0xFF84FFFF.toInt(); 11 -> 0xFFFF4081.toInt(); else -> 0xFFFFD740.toInt()
        }
        fun iconOf(type: Int) = when (type) {
            0 -> "▲"; 1 -> "🛡"; 2 -> "❤"; 3 -> "💣"; 4 -> "🔆"; 5 -> "⏱"; 6 -> "⏩"; 7 -> "💥"; 9 -> "🔧"; 10 -> "🪞"; 11 -> "✖3"; else -> "🔱"
        }
        fun labelOf(type: Int) = when (type) {
            0 -> "SİLAH YÜKSELDİ"; 1 -> "KALKAN"; 2 -> "CAN +40"; 3 -> "+1 BOMBA"; 4 -> "+1 MEGA LAZER"; 5 -> "+1 ZAMAN DONDURMA"
            6 -> "HIZLI ATIŞ!"; 7 -> "SERT ATIŞ!"; 9 -> "ARKA KALKAN +25"; 10 -> "İKİZ GEMİ!"; 11 -> "✖3 GÜÇ!"; else -> "ÇOKLU ATIŞ!"
        }
        /** Ağırlıklı rastgele seçim: süreli güçler daha sık düşer. ✖3 sadece çok zorlayıcı bölümlerde. */
        fun randomType(hard: Boolean = false): Int {
            val weights = intArrayOf(12, 12, 12, 5, 5, 5, 17, 17, 15, 8, 6, if (hard) 8 else 0)
            var r = (Math.random() * weights.sum()).toInt()
            for (i in weights.indices) { r -= weights[i]; if (r < 0) return i }
            return 6
        }
    }
}

package com.miniplay.ui.spacewarrior

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/** GÖRSEL EFEKT VE SİNEMATİK MOTORU (Şok Dalgaları, Lazerler, Sarsıntı) */
class EffectSystem {
    private val particlePool = ObjectPool(400, { ExplosionParticle() }, { it.reset() })
    private val activeParticles = ArrayList<ExplosionParticle>(200)

    // Şok Dalgası
    data class Shockwave(var x: Float, var y: Float, var radius: Float = 0f, var maxRadius: Float = 200f, var color: Int = Color.WHITE, var life: Float = 1f)
    private val activeShockwaves = ArrayList<Shockwave>()
    private val swPaint = Paint().apply { isAntiAlias = true; style = Paint.Style.STROKE }
    private val particlePaint = Paint()

    // Sarsıntı
    var shakeX: Float = 0f
    var shakeY: Float = 0f
    private var shakeDuration: Float = 0f
    private var shakeIntensity: Float = 0f

    // Hasar Yazıları
    data class DamageText(val text: String, var x: Float, var y: Float, val color: Int, val size: Float, var life: Float = 1f)
    private val damageTexts = ArrayList<DamageText>()
    private val textPaint = Paint().apply { isAntiAlias = true; textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    fun addExplosion(x: Float, y: Float, size: Int, color: Int) {
        for (i in 0 until size * 3) {
            val p = particlePool.obtain()
            p.x = x; p.y = y; p.color = color; p.life = 1f; p.size = (Math.random() * 8 + 4).toFloat()
            val angle = Math.random() * Math.PI * 2
            val speed = Math.random() * size * 0.8
            p.vx = (cos(angle) * speed).toFloat(); p.vy = (sin(angle) * speed).toFloat()
            p.decay = (Math.random() * 0.03 + 0.01).toFloat()
            activeParticles.add(p)
        }
    }

    fun addShockwave(x: Float, y: Float, maxRadius: Float, color: Int) {
        activeShockwaves.add(Shockwave(x, y, maxRadius = maxRadius, color = color))
    }

    fun addDamageText(x: Float, y: Float, damage: Int, isCrit: Boolean = false) {
        damageTexts.add(DamageText(if (isCrit) "$damage!" else "$damage", x + (Math.random()*40-20).toFloat(), y, if (isCrit) Color.YELLOW else Color.WHITE, if (isCrit) 60f else 40f))
    }

    /** Güç toplanınca ("HIZLI ATIŞ!") gibi yükselen renkli yazı. */
    fun addLabel(x: Float, y: Float, text: String, color: Int) {
        damageTexts.add(DamageText(text, x, y, color, 44f))
    }

    fun startShake(intensity: Float, duration: Float) {
        shakeIntensity = intensity; shakeDuration = duration
    }

    fun update(deltaTime: Float) {
        if (shakeDuration > 0) {
            shakeX = (Math.random() * shakeIntensity * 2 - shakeIntensity).toFloat()
            shakeY = (Math.random() * shakeIntensity * 2 - shakeIntensity).toFloat()
            shakeDuration -= deltaTime
        } else { shakeX = 0f; shakeY = 0f }

        activeShockwaves.forEach { it.radius += 900f * deltaTime; it.life -= deltaTime * 2f }
        activeShockwaves.removeAll { it.life <= 0 }

        for (i in activeParticles.indices) { val p = activeParticles[i]; p.x += p.vx; p.y += p.vy; p.life -= p.decay }
        // Tek geçişte: ölenleri listeden çıkar ve havuza geri ver (ara liste oluşturmadan)
        activeParticles.removeAll { p -> if (p.life <= 0) { particlePool.recycle(p); true } else false }

        damageTexts.forEach { it.y -= 50f * deltaTime; it.life -= deltaTime * 1.5f }
        damageTexts.removeAll { it.life <= 0 }
    }

    fun draw(canvas: Canvas) {
        activeShockwaves.forEach { sw ->
            swPaint.color = sw.color; swPaint.alpha = (sw.life * 255).toInt().coerceIn(0, 255)
            swPaint.strokeWidth = 20f * sw.life
            canvas.drawCircle(sw.x, sw.y, sw.radius, swPaint)
        }
        val pPaint = particlePaint
        activeParticles.forEach { p ->
            pPaint.color = p.color; pPaint.alpha = (p.life * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(p.x, p.y, p.size * p.life, pPaint)
        }
        damageTexts.forEach { t ->
            textPaint.color = t.color; textPaint.textSize = t.size
            textPaint.alpha = (t.life * 255).toInt().coerceIn(0, 255)
            textPaint.setShadowLayer(4f, 2f, 2f, Color.BLACK)
            canvas.drawText(t.text, t.x, t.y, textPaint)
        }
    }
}

class ExplosionParticle {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var life = 1f; var size = 1f; var color = Color.WHITE; var decay = 0.05f
    fun reset() { life = 1f }
}

/** 3 BOYUTLU UZAY ARKA PLANI */
class ParallaxBackground(private val w: Float, private val h: Float) {
    private val paint = Paint().apply { isAntiAlias = true }
    data class Star(var x: Float, var y: Float, var size: Float, var speed: Float)
    private val stars = ArrayList<Star>()

    init {
        for (i in 0 until GameConstants.STAR_COUNT_LAYER1) stars.add(Star(Math.random().toFloat()*w, Math.random().toFloat()*h, 4f, 5f))
        for (i in 0 until GameConstants.STAR_COUNT_LAYER2) stars.add(Star(Math.random().toFloat()*w, Math.random().toFloat()*h, 2.5f, 2f))
        for (i in 0 until GameConstants.STAR_COUNT_LAYER3) stars.add(Star(Math.random().toFloat()*w, Math.random().toFloat()*h, 1.5f, 0.8f))
    }

    fun update(deltaTime: Float) {
        stars.forEach { s ->
            s.y += s.speed * 60f * deltaTime
            if (s.y > h) { s.y = -10f; s.x = Math.random().toFloat() * w }
        }
    }

    fun draw(canvas: Canvas, time: Float) {
        canvas.drawColor(0xFF0B0C10.toInt()) // Derin Uzay Siyahı
        paint.color = Color.WHITE
        stars.forEach { s ->
            paint.alpha = if (s.size > 3f) (sin(time * 5f + s.x) * 50 + 200).toInt().coerceIn(100, 255) else 150
            if (s.size > 3f) paint.setShadowLayer(8f, 0f, 0f, GameConstants.COLOR_PLAYER_BULLET) else paint.clearShadowLayer()
            canvas.drawCircle(s.x, s.y, s.size, paint)
        }
    }
}
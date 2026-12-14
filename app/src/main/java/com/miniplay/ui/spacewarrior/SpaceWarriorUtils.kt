package com.miniplay.ui.spacewarrior
import kotlin.math.sqrt

/** OYUNUN TÜM SABİT DEĞERLERİ VE TURBO LİMİTLERİ */
object GameConstants {
    const val TARGET_FPS = 60L
    const val FRAME_TIME_MS = 1000L / TARGET_FPS

    const val PLAYER_SHIP_WIDTH = 80f
    const val PLAYER_SHIP_HEIGHT = 100f
    const val PLAYER_BASE_HP = 100
    const val PLAYER_BASE_SPEED = 18f // Gemi artık ışık hızında tepki verir
    const val PLAYER_FIRE_RATE_MS = 150L // Saniyede ~6 mermi
    const val PLAYER_INVINCIBLE_DURATION = 1500L

    const val BULLET_SPEED = 45f
    const val BULLET_DAMAGE = 15
    const val BULLET_WIDTH = 6f
    const val BULLET_HEIGHT = 30f

    const val STAR_COUNT_LAYER1 = 70
    const val STAR_COUNT_LAYER2 = 120
    const val STAR_COUNT_LAYER3 = 200
    const val NEBULA_COUNT = 4

    const val TITAN_HP = 800

    // Neon Renk Paleti
    const val COLOR_PLAYER_BULLET = 0xFF00E5FF.toInt()
    const val COLOR_ENEMY_BULLET = 0xFFFF1744.toInt()
    const val COLOR_LASER = 0xFFD500F9.toInt()
}

/** MATEMATİK VE ÇARPIŞMA MOTORU */
object MathUtils {
    fun distanceSq(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1; val dy = y2 - y1
        return dx * dx + dy * dy
    }
    fun distance(x1: Float, y1: Float, x2: Float, y2: Float) = sqrt(distanceSq(x1, y1, x2, y2))

    fun clamp(value: Float, min: Float, max: Float) = if (value < min) min else if (value > max) max else value

    // Kusursuz Kutu Çarpışma Testi (AABB Collision)
    fun rectIntersects(ax: Float, ay: Float, aw: Float, ah: Float, bx: Float, by: Float, bw: Float, bh: Float): Boolean {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    }
}

/** 60 FPS'İN GİZLİ KAHRAMANI: NESNE HAVUZU (Garbage Collection'ı engeller) */
class ObjectPool<T>(
    private val maxSize: Int,
    private val factory: () -> T,
    private val reset: (T) -> Unit
) {
    private val pool = ArrayDeque<T>(maxSize)

    fun obtain(): T {
        return if (pool.isNotEmpty()) pool.removeLast() else factory()
    }

    fun recycle(obj: T) {
        if (pool.size < maxSize) {
            reset(obj)
            pool.addLast(obj)
        }
    }
}
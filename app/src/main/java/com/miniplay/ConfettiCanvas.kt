package com.miniplay.ui.games.game2048

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ─── Konfeti parçacığı ─────────────────────────────────────────────────────
private data class Particle(
    var x: Float, var y: Float,
    var vx: Float, var vy: Float,
    val color: Color,
    val w: Float, val h: Float,
    var rot: Float, val rotV: Float,
    var alpha: Float,
    val decay: Float,
)

private val CONFETTI_COLORS = listOf(
    Color(0xFFF9C74F), Color(0xFFF8961E), Color(0xFFF3722C),
    Color(0xFF90BE6D), Color(0xFF43AA8B), Color(0xFF577590),
    Color(0xFFE9C46A), Color(0xFFE76F51),
)

// ─── Konfeti Composable ────────────────────────────────────────────────────
/**
 * Kullanım:
 *   var showConfetti by remember { mutableStateOf(false) }
 *   ConfettiCanvas(
 *       active   = showConfetti,
 *       originX  = 0.5f,   // ekranın ortası (0f=sol, 1f=sağ)
 *       originY  = 0.5f,
 *       modifier = Modifier.fillMaxSize(),
 *   )
 *   // Tetiklemek için:
 *   showConfetti = true
 *   // 3 saniye sonra otomatik kapanır.
 */
@Composable
fun ConfettiCanvas(
    active:   Boolean,
    originX:  Float = 0.5f,
    originY:  Float = 0.5f,
    count:    Int   = 120,
    modifier: Modifier = Modifier,
) {
    val particles = remember { mutableStateListOf<Particle>() }
    var canvasW by remember { mutableFloatStateOf(1f) }
    var canvasH by remember { mutableFloatStateOf(1f) }
    var running by remember { mutableStateOf(false) }

    // Tetikleyici: active true olunca yeni parçacıklar üret
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        particles.clear()
        val ox = canvasW * originX
        val oy = canvasH * originY
        repeat(count) {
            val angle = Random.nextFloat() * Math.PI.toFloat() * 2f
            val speed = 3f + Random.nextFloat() * 7f
            particles.add(
                Particle(
                    x = ox, y = oy,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 5f,
                    color = CONFETTI_COLORS.random(),
                    w  = 5f + Random.nextFloat() * 7f,
                    h  = 7f + Random.nextFloat() * 8f,
                    rot = Random.nextFloat() * 360f,
                    rotV = (Random.nextFloat() - 0.5f) * 14f,
                    alpha = 1f,
                    decay = 0.010f + Random.nextFloat() * 0.008f,
                )
            )
        }
        running = true
    }

    // Animasyon döngüsü
    LaunchedEffect(running) {
        while (running && particles.isNotEmpty()) {
            delay(16)
            val iter = particles.iterator()
            while (iter.hasNext()) {
                val p = iter.next()
                p.x  += p.vx;  p.y  += p.vy
                p.vy += 0.22f  // yerçekimi
                p.rot += p.rotV
                p.alpha -= p.decay
                if (p.alpha <= 0f) iter.remove()
            }
            if (particles.isEmpty()) running = false
        }
    }

    Canvas(
        modifier = modifier,
        onDraw   = {
            canvasW = size.width
            canvasH = size.height

            particles.forEach { p ->
                rotate(p.rot, Offset(p.x, p.y)) {
                    drawRect(
                        color    = p.color.copy(alpha = p.alpha.coerceIn(0f, 1f)),
                        topLeft  = Offset(p.x - p.w / 2f, p.y - p.h / 2f),
                        size     = androidx.compose.ui.geometry.Size(p.w, p.h),
                    )
                }
            }
        }
    )
}

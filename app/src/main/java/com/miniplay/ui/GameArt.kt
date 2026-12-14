package com.miniplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Oyun kapak resimleri (ana ekran kartları ve detay sayfası).
 * Tamamen kodla çizilir ve hafifçe hareket eder; dışarıdan görsel gerekmez.
 */
@Composable
fun GameArt(gameId: Int, modifier: Modifier = Modifier) {
    when (gameId) {
        0 -> SpaceArt(modifier)
        1 -> BlockArt(modifier)
        2 -> SnakeArt(modifier)
        3 -> Art2048(modifier)
        else -> Box(modifier)
    }
}

/** 0..1 arası sürekli dönen zaman değeri (döngüsel animasyonlar için). */
@Composable
private fun loopTime(periodMs: Int, label: String): Float {
    val t by rememberInfiniteTransition(label = label).animateFloat(
        0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = label
    )
    return t
}

private fun wave(t: Float, phase: Float = 0f) = sin(((t + phase) * 2 * PI).toFloat())

// ============================================================================
// SPACE WARRIOR
// ============================================================================

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val bright: Float)

@Composable
private fun SpaceArt(modifier: Modifier) {
    val t = loopTime(4000, "space")
    val stars = remember { val rnd = Random(7); List(70) { Star(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 1.6f, rnd.nextFloat(), 0.4f + rnd.nextFloat() * 0.6f) } }
    val shipRatio = 228f / 322f

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawRect(Brush.linearGradient(listOf(Color(0xFF070B24), Color(0xFF1A0B3D), Color(0xFF0B2A4A)), Offset.Zero, Offset(w, h)))
            // Bulutsu parıltıları
            glow(Offset(w * 0.72f, h * 0.4f), w * 0.45f, Color(0x5500E5FF))
            glow(Offset(w * 0.2f, h * 0.85f), w * 0.4f, Color(0x55D500F9))
            // Yıldızlar (göz kırpar)
            for (s in stars) {
                val a = (0.35f + 0.65f * abs(wave(t, s.phase))) * s.bright
                drawCircle(Color.White.copy(alpha = a), radius = s.r * density * 0.8f, center = Offset(s.x * w, s.y * h))
            }
            // Halkalı gezegen (sol alt)
            val pr = h * 0.42f; val pc = Offset(w * 0.1f, h * 0.98f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF9D6BFF), Color(0xFF3A1680), Color(0xFF1A0840)), center = pc - Offset(pr * 0.35f, pr * 0.45f), radius = pr * 1.4f), radius = pr, center = pc)
            drawOval(Color(0x99C08BFF), topLeft = Offset(pc.x - pr * 1.6f, pc.y - pr * 0.28f), size = Size(pr * 3.2f, pr * 0.56f), style = Stroke(width = 3.dp.toPx()))

            // Geminin konumu (Image ile aynı hesap) → lazerler burnundan çıkar
            val shipH = h * 0.8f; val shipW = shipH * shipRatio
            val bob = wave(t) * 5.dp.toPx()
            val shipCx = w - 26.dp.toPx() - shipW / 2
            val noseY = (h - shipH) / 2 + bob + shipH * 0.04f
            for (k in 0 until 3) {
                val p = (t * 3f + k / 3f) % 1f
                val y = noseY - p * (noseY + 20f)
                for (dx in listOf(-shipW * 0.12f, shipW * 0.12f)) {
                    drawLine(Color(0x5500E5FF), Offset(shipCx + dx, y), Offset(shipCx + dx, y - 18.dp.toPx()), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color(0xFFB2FFFF), Offset(shipCx + dx, y), Offset(shipCx + dx, y - 18.dp.toPx()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            // Yaklaşan neon düşmanlar
            listOf(Triple(0.38f, 0.2f, 0f), Triple(0.55f, 0.1f, 0.33f), Triple(0.26f, 0.42f, 0.66f)).forEach { (fx, fy, ph) ->
                val c = Offset(w * fx, h * fy + wave(t, ph) * 4.dp.toPx())
                val r = h * 0.07f
                glow(c, r * 2.4f, Color(0x66FF4081))
                val path = Path().apply { moveTo(c.x, c.y + r); lineTo(c.x + r, c.y - r * 0.4f); lineTo(c.x, c.y - r * 0.1f); lineTo(c.x - r, c.y - r * 0.4f); close() }
                drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFF80AB), Color(0xFFD500F9)), startY = c.y - r, endY = c.y + r))
            }
        }
        Image(
            painter = painterResource(R.drawable.player_ship),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 26.dp)
                .fillMaxHeight(0.8f).aspectRatio(shipRatio)
                .graphicsLayer { translationY = wave(t) * 5.dp.toPx() }
        )
    }
}

// ============================================================================
// BLOCK BLASTER
// ============================================================================

private val artBlocks = listOf(
    Color(0xFFFF6B8B) to Color(0xFFE8285F), Color(0xFF5CB8FF) to Color(0xFF2F6BF5),
    Color(0xFF5BF29A) to Color(0xFF17B169), Color(0xFFFFC15E) to Color(0xFFFF7A30),
    Color(0xFFC08BFF) to Color(0xFF7B3DF0), Color(0xFF4FF5E6) to Color(0xFF13B4C8)
)

private fun DrawScope.block(topLeft: Offset, s: Float, colors: Pair<Color, Color>, alpha: Float = 1f) {
    drawRoundRect(Brush.verticalGradient(listOf(colors.first, colors.second), startY = topLeft.y, endY = topLeft.y + s), topLeft, Size(s, s), CornerRadius(s * 0.2f), alpha = alpha)
    drawRoundRect(Color.White.copy(alpha = 0.38f * alpha), Offset(topLeft.x + s * 0.14f, topLeft.y + s * 0.1f), Size(s * 0.72f, s * 0.16f), CornerRadius(s * 0.08f))
}

@Composable
private fun BlockArt(modifier: Modifier) {
    val t = loopTime(3600, "block")
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFF12052A), Color(0xFF3B0A5C), Color(0xFF1A0B3D)), Offset.Zero, Offset(w, h)))
        glow(Offset(w * 0.75f, h * 0.5f), w * 0.45f, Color(0x55E04FB5))
        glow(Offset(w * 0.15f, h * 0.2f), w * 0.35f, Color(0x447B3DF0))

        // Cam tahta + yerleşmiş bloklar
        val cell = h * 0.16f; val gap = cell * 0.12f; val step = cell + gap
        val origin = Offset(w - step * 6 - 12.dp.toPx(), (h - step * 5) / 2 + gap)
        val filled = mapOf(
            (4 to 0) to 0, (4 to 1) to 0, (4 to 2) to 2, (4 to 3) to 2, (4 to 4) to 4, (4 to 5) to 4,
            (3 to 0) to 1, (3 to 1) to 1, (3 to 4) to 5, (3 to 5) to 3,
            (2 to 0) to 1, (2 to 5) to 3
        )
        // Tamamlanan alt satır parlıyor
        val rowGlow = 0.25f + 0.25f * abs(wave(t))
        drawRoundRect(Color.White.copy(alpha = rowGlow * 0.5f), Offset(origin.x - gap, origin.y + 4 * step - gap), Size(step * 6 + gap, step + gap), CornerRadius(cell * 0.3f))
        for (r in 0 until 5) for (c in 0 until 6) {
            val tl = Offset(origin.x + c * step, origin.y + r * step)
            val color = filled[r to c]
            if (color == null) drawRoundRect(Color.White.copy(alpha = 0.06f), tl, Size(cell, cell), CornerRadius(cell * 0.2f))
            else block(tl, cell, artBlocks[color])
        }

        // Havada süzülen T bloğu (gölgesiyle)
        val bob = wave(t) * 6.dp.toPx()
        val tOrigin = Offset(w * 0.08f, h * 0.22f + bob)
        val tCells = listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1)
        tCells.forEach { (r, c) ->
            drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(tOrigin.x + c * step + 6f, tOrigin.y + r * step + 14f - bob), Size(cell, cell), CornerRadius(cell * 0.2f))
        }
        rotate(-8f, pivot = Offset(tOrigin.x + step * 1.5f, tOrigin.y + step)) {
            tCells.forEach { (r, c) -> block(Offset(tOrigin.x + c * step, tOrigin.y + r * step), cell, artBlocks[5]) }
        }

        // Pırıltılar
        listOf(Triple(0.42f, 0.18f, 0f), Triple(0.33f, 0.78f, 0.4f), Triple(0.92f, 0.12f, 0.7f)).forEach { (fx, fy, ph) ->
            sparkle(Offset(w * fx, h * fy), 7.dp.toPx() * (0.5f + 0.5f * abs(wave(t, ph))), Color.White.copy(alpha = 0.5f + 0.5f * abs(wave(t, ph))))
        }
    }
}

// ============================================================================
// 2048 PRO
// ============================================================================

private fun tileColor(v: Int) = when (v) {
    2 -> Color(0xFF455A64); 4 -> Color(0xFF546E7A); 8 -> Color(0xFFF57C00); 16 -> Color(0xFFF59563)
    32 -> Color(0xFFF67C5F); 64 -> Color(0xFFF65E3B); 128 -> Color(0xFFEDCF72); 512 -> Color(0xFFEDC850)
    else -> Color(0xFFEDC22E)
}

@Composable
private fun Art2048(modifier: Modifier) {
    val t = loopTime(2400, "2048")
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFF1E0B00), Color(0xFF5A1600), Color(0xFF8E2A00)), Offset.Zero, Offset(w, h)))
        glow(Offset(w * 0.7f, h * 0.5f), w * 0.45f, Color(0x66FFAB40))

        val tile = h * 0.25f; val gap = tile * 0.12f; val step = tile + gap
        val gridW = step * 3 - gap
        val origin = Offset(w - gridW - 30.dp.toPx(), (h - gridW) / 2)
        val values = listOf(2, 4, 8, 16, 32, 64, 128, 512, 2048)
        rotate(-8f, pivot = Offset(origin.x + gridW / 2, origin.y + gridW / 2)) {
            drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(origin.x - gap, origin.y - gap), Size(gridW + gap * 2, gridW + gap * 2), CornerRadius(tile * 0.25f))
            values.forEachIndexed { i, v ->
                val tl = Offset(origin.x + (i % 3) * step, origin.y + (i / 3) * step)
                val big = v == 2048
                val pulse = if (big) 1f + 0.06f * abs(wave(t)) else 1f
                val s = tile * pulse; val off = (s - tile) / 2
                if (big) glow(Offset(tl.x + tile / 2, tl.y + tile / 2), tile * 1.3f, Color(0x88FFD54F).copy(alpha = 0.35f + 0.3f * abs(wave(t))))
                drawRoundRect(tileColor(v), Offset(tl.x - off, tl.y - off), Size(s, s), CornerRadius(tile * 0.16f))
                val style = TextStyle(color = Color.White, fontSize = (tile * (if (v >= 1000) 0.24f else 0.36f) / density / fontScale).sp, fontWeight = FontWeight.Black)
                val layout = measurer.measure(v.toString(), style)
                drawText(layout, topLeft = Offset(tl.x + (tile - layout.size.width) / 2, tl.y + (tile - layout.size.height) / 2))
            }
        }
        // Birleşme pırıltıları
        listOf(Triple(0.18f, 0.25f, 0f), Triple(0.3f, 0.7f, 0.5f), Triple(0.5f, 0.15f, 0.25f)).forEach { (fx, fy, ph) ->
            sparkle(Offset(w * fx, h * fy), 8.dp.toPx() * (0.4f + 0.6f * abs(wave(t, ph))), Color(0xFFFFE0A0).copy(alpha = 0.4f + 0.6f * abs(wave(t, ph))))
        }
    }
}

// ============================================================================
// ORTAK ÇİZİM YARDIMCILARI
// ============================================================================

private fun DrawScope.glow(center: Offset, radius: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center = center, radius = radius), radius = radius, center = center)
}

/** Dört köşeli parıltı yıldızı. */
private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(path, color)
}

// ============================================================================
// YILAN
// ============================================================================

@Composable
private fun SnakeArt(modifier: Modifier) {
    val t = loopTime(3000, "snake")
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawRect(Brush.linearGradient(listOf(Color(0xFF00332A), Color(0xFF0B4D3B), Color(0xFF052019)), Offset.Zero, Offset(w, h)))
            val cell = h / 7f
            // ızgara
            var gx = 0f
            while (gx < w) { drawLine(Color.White.copy(alpha = 0.05f), Offset(gx, 0f), Offset(gx, h)); gx += cell }
            // dalgalanan yılan gövdesi
            val segs = 14
            for (i in segs downTo 0) {
                val x = w * 0.12f + i * cell * 0.62f
                val y = h * 0.55f + wave(t, i * 0.08f) * cell * 0.9f
                val col = androidx.compose.ui.graphics.lerp(Color(0xFF69F0AE), Color(0xFF00BFA5), i / segs.toFloat())
                drawCircle(col, cell * (0.42f - i * 0.008f), Offset(x, y))
                if (i == 0) {
                    drawCircle(Color.White, cell * 0.11f, Offset(x - cell * 0.1f, y - cell * 0.14f))
                    drawCircle(Color.White, cell * 0.11f, Offset(x + cell * 0.12f, y - cell * 0.14f))
                    drawCircle(Color.Black, cell * 0.05f, Offset(x - cell * 0.1f, y - cell * 0.14f))
                    drawCircle(Color.Black, cell * 0.05f, Offset(x + cell * 0.12f, y - cell * 0.14f))
                }
            }
            // elma ve altın yıldız
            val ax = w * 0.06f + (w * 0.05f); val ay = h * 0.3f
            drawCircle(Color(0xFFFF1744), cell * 0.38f, Offset(w * 0.82f, h * 0.28f))
            drawCircle(Color(0xFFFFD54F).copy(alpha = 0.3f + 0.3f * wave(t)), cell * 0.6f, Offset(w * 0.9f, h * 0.75f))
            drawCircle(Color(0xFFFFD54F), cell * 0.3f, Offset(w * 0.9f, h * 0.75f))
            drawCircle(Color.White.copy(alpha = 0.15f), cell * 0.2f, Offset(ax, ay))
        }
    }
}

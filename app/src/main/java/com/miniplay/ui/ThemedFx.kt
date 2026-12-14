package com.miniplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.data.BgStyle
import com.miniplay.data.BoardStyle
import com.miniplay.data.ColorTheme
import com.miniplay.data.FxStyle
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Block Blaster ve 2048'in ortak görsel parçaları: temalı arka plan, tahta stili,
 * efekt parçacık şekilleri ve büyük hamlelerde çıkan "HARİKA!" kutlaması.
 */

// ---------------------------------------------------------------------------
// ŞEKİLLER
// ---------------------------------------------------------------------------

fun DrawScope.drawHeart(center: Offset, size: Float, color: Color) {
    val p = Path().apply {
        val s = size
        moveTo(center.x, center.y + s * 0.35f)
        cubicTo(center.x - s * 0.9f, center.y - s * 0.25f, center.x - s * 0.45f, center.y - s * 0.95f, center.x, center.y - s * 0.4f)
        cubicTo(center.x + s * 0.45f, center.y - s * 0.95f, center.x + s * 0.9f, center.y - s * 0.25f, center.x, center.y + s * 0.35f)
        close()
    }
    drawPath(p, color)
}

fun DrawScope.drawStar(center: Offset, size: Float, color: Color, points: Int = 5) {
    val p = Path()
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) size else size * 0.45f
        val a = -PI / 2 + i * PI / points
        val x = center.x + (cos(a) * r).toFloat(); val y = center.y + (sin(a) * r).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); drawPath(p, color)
}

/** Seçili efekt stiline göre tek bir parçacık çizer. */
fun DrawScope.drawFxParticle(style: FxStyle, x: Float, y: Float, size: Float, color: Color, alpha: Float, rot: Float) {
    val col = color.copy(alpha = alpha.coerceIn(0f, 1f))
    when (style) {
        FxStyle.SPARK, FxStyle.FIREWORKS -> {
            drawCircle(col.copy(alpha = col.alpha * 0.25f), size * 2.2f, Offset(x, y))
            drawCircle(col, size, Offset(x, y))
        }
        FxStyle.CONFETTI -> rotate(rot, Offset(x, y)) { drawRect(col, Offset(x - size * 0.6f, y - size), Size(size * 1.2f, size * 2f)) }
        FxStyle.STARS -> rotate(rot, Offset(x, y)) { drawStar(Offset(x, y), size * 1.5f, col) }
        FxStyle.HEARTS -> drawHeart(Offset(x, y), size * 1.6f, col)
        FxStyle.ROYAL -> rotate(rot, Offset(x, y)) {
            drawStar(Offset(x, y), size * 1.6f, col, points = 4)
            drawCircle(Color.White.copy(alpha = col.alpha * 0.8f), size * 0.35f, Offset(x, y))
        }
    }
}

// ---------------------------------------------------------------------------
// ARKA PLAN
// ---------------------------------------------------------------------------

/** Temanın renk geçişi + gezinen iki ışık küresi + seçili hareketli desen. */
@Composable
fun ThemedBackground(theme: ColorTheme, style: BgStyle, modifier: Modifier = Modifier.fillMaxSize()) {
    val tAnim by rememberInfiniteTransition(label = "bg").animateFloat(
        0f, 1f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "bgT"
    )
    // "Animasyonları azalt" açıksa desen sabit durur
    val t = if (com.miniplay.ui.theme.UiPrefs.reduceMotion) 0.25f else tAnim
    val seeds = remember { List(36) { Random(it * 977).let { r -> floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } } }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(theme.bg))
        val drift = (sin(t * 2 * PI).toFloat() + 1f) / 2f
        val c1 = Offset(size.width * (0.1f + 0.3f * drift), size.height * 0.2f)
        drawCircle(Brush.radialGradient(listOf(theme.glow1, Color.Transparent), center = c1, radius = size.width * 0.75f), radius = size.width * 0.75f, center = c1)
        val c2 = Offset(size.width * (0.9f - 0.3f * drift), size.height * 0.85f)
        drawCircle(Brush.radialGradient(listOf(theme.glow2, Color.Transparent), center = c2, radius = size.width * 0.7f), radius = size.width * 0.7f, center = c2)

        val w = size.width; val h = size.height
        val u = w / 100f
        seeds.forEachIndexed { i, s ->
            val speed = 0.5f + s[2]
            when (style) {
                BgStyle.PLAIN -> return@forEachIndexed
                BgStyle.STARS -> {
                    val tw = (sin((t * 6 + s[3]) * 2 * PI * speed).toFloat() + 1f) / 2f
                    drawStar(Offset(s[0] * w, s[1] * h), u * (0.6f + s[2] * 0.8f), Color.White.copy(alpha = 0.15f + 0.55f * tw), points = 4)
                }
                BgStyle.BUBBLES -> {
                    val y = h - ((s[1] + t * speed * 2f) % 1f) * (h + 80f) + 40f
                    val x = s[0] * w + sin((t * 4 + s[3]) * 2 * PI).toFloat() * u * 3
                    drawCircle(Color.White.copy(alpha = 0.22f), u * (1.5f + s[2] * 3f), Offset(x, y), style = Stroke(u * 0.4f))
                }
                BgStyle.HEARTS -> {
                    val y = h - ((s[1] + t * speed * 1.5f) % 1f) * (h + 80f) + 40f
                    val x = s[0] * w + sin((t * 3 + s[3]) * 2 * PI).toFloat() * u * 4
                    drawHeart(Offset(x, y), u * (1.5f + s[2] * 2f), Color(0xFFFF80AB).copy(alpha = 0.35f))
                }
                BgStyle.SNOW -> {
                    val y = ((s[1] + t * speed * 1.5f) % 1f) * (h + 40f) - 20f
                    val x = s[0] * w + sin((t * 5 + s[3]) * 2 * PI).toFloat() * u * 3
                    drawCircle(Color.White.copy(alpha = 0.55f), u * (0.5f + s[2] * 1.1f), Offset(x, y))
                }
                BgStyle.CONFETTI -> {
                    val y = ((s[1] + t * speed * 1.8f) % 1f) * (h + 40f) - 20f
                    val x = s[0] * w
                    val col = theme.blocks[i % theme.blocks.size].copy(alpha = 0.5f)
                    rotate((t * 720f * speed + s[3] * 360f), Offset(x, y)) { drawRect(col, Offset(x - u, y - u * 0.5f), Size(u * 2f, u)) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// TAHTA
// ---------------------------------------------------------------------------

/** Tahta zemini ve çerçevesi: seçili stile ve temaya göre. [highlight] varsa çerçeve o renge döner. */
fun Modifier.themedBoard(theme: ColorTheme, style: BoardStyle, corner: Dp, highlight: Color? = null): Modifier {
    val shape = RoundedCornerShape(corner)
    val base = this.clip(shape)
    val dark = theme.bg[2]
    return when (style) {
        BoardStyle.GLASS -> base
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.04f))))
            .background(dark.copy(alpha = 0.35f))
            .border(1.5.dp, highlight ?: Color.White.copy(alpha = 0.16f), shape)
        BoardStyle.NEON -> base
            .background(Color.Black.copy(alpha = 0.55f))
            .border(3.dp, Brush.linearGradient(listOf(highlight ?: theme.accent, theme.blocks[1], theme.blocks[2])), shape)
        BoardStyle.WOOD -> base
            .background(Brush.verticalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037), Color(0xFF4E342E))))
            .drawBehind {
                for (i in 0..12) {
                    val y = size.height * i / 12f
                    drawLine(Color.Black.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y + 6f), strokeWidth = 2f)
                }
            }
            .border(4.dp, highlight ?: Color(0xFF3E2723), shape)
        BoardStyle.MARBLE -> base
            .background(Brush.linearGradient(listOf(Color(0xFFECEFF1), Color(0xFFB0BEC5), Color(0xFFE0E0E0), Color(0xFF90A4AE))))
            .background(Color.Black.copy(alpha = 0.18f))
            .border(2.dp, highlight ?: Color.White.copy(alpha = 0.8f), shape)
        BoardStyle.CRYSTAL -> base
            .background(Brush.linearGradient(listOf(theme.accent.copy(alpha = 0.25f), Color.White.copy(alpha = 0.08f), theme.blocks[2].copy(alpha = 0.25f))))
            .background(dark.copy(alpha = 0.3f))
            .border(2.dp, Brush.linearGradient(listOf(Color.White, theme.accent, Color.White.copy(alpha = 0.4f))), shape)
        BoardStyle.GOLD -> base
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2000), Color(0xFF110C00))))
            .border(4.dp, Brush.linearGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFB300), Color(0xFFFFF8E1), Color(0xFFFF8F00))), shape)
    }
}

/** Boş hücre rengi (tahta stiline göre okunur kalsın). */
fun emptyCellColor(style: BoardStyle): Color = when (style) {
    BoardStyle.WOOD -> Color.Black.copy(alpha = 0.18f)
    BoardStyle.MARBLE -> Color.White.copy(alpha = 0.35f)
    else -> Color.White.copy(alpha = 0.06f)
}

/** 2048 taş rengi: küçük taşlar temanın yumuşak tonu, büyüdükçe temanın canlı renkleri, 2048+ vurgu rengi. */
fun themedTileColor(value: Int, theme: ColorTheme): Color {
    if (value == 0) return Color.White.copy(alpha = 0.10f)
    var k = 0; var v = value; while (v > 1) { v = v shr 1; k++ }
    return when {
        k == 1 -> lerp(theme.bg[1], Color.White, 0.30f)
        k == 2 -> lerp(theme.bg[1], Color.White, 0.12f)
        value >= 2048 -> theme.accent
        else -> lerp(theme.blocks[(k - 3) % theme.blocks.size], Color.Black, 0.08f)
    }
}

// ---------------------------------------------------------------------------
// "HARİKA!" KUTLAMASI
// ---------------------------------------------------------------------------

data class Praise(val id: Long, val text: String, val sub: String? = null, val color: Color = Color(0xFFFFD54F), val power: Int = 1)

private class PraiseParticle(var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Color, val size: Float, var rot: Float, val rotV: Float, var life: Float, val decay: Float)

/**
 * Ekran ortasında büyüyerek beliren parlak yazı + ekran parlaması + seçili efekt stilinde parçacık patlaması.
 * [power] arttıkça parçacık sayısı ve yazı boyu artar (2 satır < 3 satır < 4 satır...).
 */
@Composable
fun PraiseOverlay(praise: Praise?, theme: ColorTheme, fx: FxStyle, onDone: () -> Unit) {
    if (praise == null) return
    key(praise.id) {
        val progress = remember { Animatable(0f) }
        val parts = remember { mutableStateListOf<PraiseParticle>() }
        var tick by remember { mutableLongStateOf(0L) }
        var area by remember { mutableStateOf(Size.Zero) }

        LaunchedEffect(Unit) {
            // Parçacıklar: merkezden patlama; havai fişekte birkaç ayrı noktadan
            while (area == Size.Zero) withFrameNanos { }
            val colors = theme.blocks + theme.accent + Color.White
            val centers = if (fx == FxStyle.FIREWORKS) List(3 + praise.power) {
                Offset(area.width * (0.15f + Random.nextFloat() * 0.7f), area.height * (0.2f + Random.nextFloat() * 0.4f))
            } else listOf(Offset(area.width / 2, area.height * 0.42f))
            val per = if (com.miniplay.ui.theme.UiPrefs.reduceMotion) 0 else (40 + praise.power * 25) / centers.size
            val unit = area.width / 100f
            centers.forEach { c ->
                repeat(per) {
                    val a = Random.nextFloat() * 2 * PI.toFloat()
                    val sp = unit * (40f + Random.nextFloat() * 90f) * (if (fx == FxStyle.FIREWORKS) 0.8f else 1f)
                    parts.add(PraiseParticle(c.x, c.y, cos(a) * sp, sin(a) * sp - unit * 40f, colors.random(),
                        unit * (0.9f + Random.nextFloat() * 1.2f), Random.nextFloat() * 360f, (Random.nextFloat() - 0.5f) * 600f, 1f, 0.55f + Random.nextFloat() * 0.4f))
                }
            }
            var last = 0L
            val anim = launch { progress.animateTo(1f, tween(1500, easing = LinearEasing)) }
            while (parts.isNotEmpty() || anim.isActive) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
                        for (p in parts) {
                            p.x += p.vx * dt; p.y += p.vy * dt; p.vy += unit * 160f * dt; p.vx *= (1f - 0.8f * dt)
                            p.rot += p.rotV * dt; p.life -= p.decay * dt
                        }
                        parts.removeAll { it.life <= 0f }
                    }
                    last = now; tick = now
                }
            }
            onDone()
        }

        val t = progress.value
        val scale = when {
            t < 0.12f -> 0.3f + (t / 0.12f) * 1.1f
            t < 0.25f -> 1.4f - ((t - 0.12f) / 0.13f) * 0.4f
            else -> 1f + (t - 0.25f) * 0.08f
        }
        val alpha = if (t > 0.75f) 1f - (t - 0.75f) / 0.25f else 1f
        val flash = if (t < 0.15f) (1f - t / 0.15f) * 0.35f else 0f

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                area = size
                @Suppress("UNUSED_VARIABLE") val k = tick
                if (flash > 0f) drawRect(praise.color.copy(alpha = flash))
                for (p in parts) drawFxParticle(fx, p.x, p.y, p.size, p.color, p.life, p.rot)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset(y = (-60).dp).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha.coerceIn(0f, 1f) }
            ) {
                Text(
                    praise.text,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        color = Color.White, fontWeight = FontWeight.Black,
                        fontSize = (40 + praise.power * 6).coerceAtMost(64).sp,
                        shadow = Shadow(praise.color, Offset.Zero, blurRadius = 36f)
                    )
                )
                praise.sub?.let {
                    Text(it, textAlign = TextAlign.Center, style = TextStyle(color = praise.color, fontWeight = FontWeight.Black, fontSize = 18.sp, shadow = Shadow(Color.Black, Offset(2f, 2f), 6f)))
                }
            }
        }
    }
}

/** Tema adını ve bölümü gösteren küçük çip ("🎀 Bebek Pembesi · Bölüm 3"). */
@Composable
fun ThemeChip(theme: ColorTheme, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.28f))
            .border(1.dp, theme.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${theme.emoji} ${theme.name}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("  ·  $text", color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Black)
    }
}

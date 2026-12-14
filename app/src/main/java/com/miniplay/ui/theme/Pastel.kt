package com.miniplay.ui.theme

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.ui.AnimatedCounter
import kotlin.math.sin

/*
 * PASTEL TASARIM SİSTEMİ ("Playful Pastel")
 * Gökyüzü mavisi arka plan + yumuşak bulutlar, beyaz yuvarlak kartlar, kalın 3D mavi butonlar.
 * Menülerin hepsi buradaki renkleri ve parçaları kullanır; oyunlar kendi renk temalarıyla çizilir.
 */
object Pastel {
    val skyTop = Color(0xFF93AEFF)
    val skyMid = Color(0xFFBFD0FF)
    val skyBottom = Color(0xFFEFF3FF)
    val card = Color.White
    val cardBorder = Color(0xFFDDE5FF)
    val chip = Color(0xFFEEF2FF)
    val ink = Color(0xFF1E2A5A)
    val inkSoft = Color(0xFF4A5680)
    val muted = Color(0xFF8A93B8)
    val primary = Color(0xFF4F6BED)
    val primaryDark = Color(0xFF3346B5)
    val pink = Color(0xFFFF8FAB)
    val lilac = Color(0xFFA99BF5)
    val mint = Color(0xFF8EDDC4)
    val yellow = Color(0xFFFFD27A)
    val cream = Color(0xFFFFF5F5)
    val gold = Color(0xFFFFB300)
    val success = Color(0xFF22B893)
    val danger = Color(0xFFFF4D6D)
}

val PastelColorScheme = lightColorScheme(
    primary = Pastel.primary, onPrimary = Color.White,
    secondary = Pastel.pink, tertiary = Pastel.mint,
    background = Pastel.skyBottom, onBackground = Pastel.ink,
    surface = Color.White, onSurface = Pastel.ink, onSurfaceVariant = Pastel.inkSoft,
    surfaceContainerHigh = Color.White, surfaceContainer = Color.White,
    outline = Pastel.cardBorder
)

// ---------------------------------------------------------------------------
// ARAYÜZ AYARLARI (erişilebilirlik)
// ---------------------------------------------------------------------------

object UiPrefs {
    /** Arka plan desenlerini ve kutlama parçacıklarını azaltır. */
    var reduceMotion by mutableStateOf(false); private set
    /** Space Warrior'daki güç butonlarını sola alır. */
    var leftHand by mutableStateOf(false); private set
    /** Block Blaster bloklarına renk yerine şekil işaretleri ekler. */
    var colorBlind by mutableStateOf(false); private set
    var onboardingDone by mutableStateOf(false); private set

    private fun p(c: Context) = c.getSharedPreferences("MiniPlaySave", Context.MODE_PRIVATE)
    fun load(c: Context) {
        val p = p(c)
        reduceMotion = p.getBoolean("ui_reduce_motion", false)
        leftHand = p.getBoolean("ui_left_hand", false)
        colorBlind = p.getBoolean("ui_color_blind", false)
        onboardingDone = p.getBoolean("ui_onboarding_done", false)
    }
    fun setReduceMotion(c: Context, v: Boolean) { reduceMotion = v; p(c).edit().putBoolean("ui_reduce_motion", v).apply() }
    fun setLeftHand(c: Context, v: Boolean) { leftHand = v; p(c).edit().putBoolean("ui_left_hand", v).apply() }
    fun setColorBlind(c: Context, v: Boolean) { colorBlind = v; p(c).edit().putBoolean("ui_color_blind", v).apply() }
    fun resetOnboarding(c: Context) { onboardingDone = false; p(c).edit().putBoolean("ui_onboarding_done", false).apply() }
    fun finishOnboarding(c: Context) { onboardingDone = true; p(c).edit().putBoolean("ui_onboarding_done", true).apply() }
}

// ---------------------------------------------------------------------------
// ARKA PLAN
// ---------------------------------------------------------------------------

/** Gökyüzü geçişi + yavaşça kayan pamuk bulutlar. */
@Composable
fun PastelBackground(modifier: Modifier = Modifier.fillMaxSize()) {
    val t by rememberInfiniteTransition(label = "clouds").animateFloat(
        0f, 1f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "cloudT"
    )
    val drift = if (UiPrefs.reduceMotion) 0f else t
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Pastel.skyTop, Pastel.skyMid, Pastel.skyBottom)))
        val w = size.width; val h = size.height
        fun cloud(cx: Float, cy: Float, s: Float, a: Float) {
            val c = Color.White.copy(alpha = a)
            drawCircle(c, s * 0.55f, Offset(cx, cy))
            drawCircle(c, s * 0.42f, Offset(cx - s * 0.55f, cy + s * 0.12f))
            drawCircle(c, s * 0.45f, Offset(cx + s * 0.55f, cy + s * 0.1f))
            drawOval(c, Offset(cx - s * 1.0f, cy + s * 0.05f), Size(s * 2.0f, s * 0.6f))
        }
        val clouds = listOf(
            floatArrayOf(0.15f, 0.08f, 0.22f, 0.55f), floatArrayOf(0.75f, 0.16f, 0.28f, 0.5f),
            floatArrayOf(0.4f, 0.32f, 0.18f, 0.35f), floatArrayOf(0.9f, 0.45f, 0.24f, 0.4f),
            floatArrayOf(0.1f, 0.6f, 0.3f, 0.45f), floatArrayOf(0.6f, 0.78f, 0.34f, 0.55f), floatArrayOf(0.25f, 0.92f, 0.26f, 0.6f)
        )
        clouds.forEachIndexed { i, (x, y, s, a) ->
            val dx = ((x + drift * (0.6f + i * 0.08f)) % 1.3f) - 0.15f
            cloud(dx * w, y * h, s * w * 0.5f, a)
        }
    }
}

// ---------------------------------------------------------------------------
// PARÇALAR
// ---------------------------------------------------------------------------

/** Beyaz, yuvarlak, hafif gölgeli kart. */
fun Modifier.pastelCard(corner: Dp = 24.dp, color: Color = Pastel.card, elevation: Dp = 6.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .shadow(elevation, shape, ambientColor = Pastel.primary.copy(alpha = 0.25f), spotColor = Pastel.primary.copy(alpha = 0.3f))
        .clip(shape)
        .background(color)
        .border(1.5.dp, Pastel.cardBorder, shape)
}

/** Kalın, 3D görünümlü buton: basınca aşağı çöker (ekran görüntüsündeki "PLAY / NEW GAME"). */
@Composable
fun ChunkyButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    color: Color = Pastel.primary, edge: Color = Pastel.primaryDark, textColor: Color = Color.White,
    enabled: Boolean = true, height: Dp = 52.dp, fontSize: Int = 18
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val depth = 5.dp
    val push by animateDpAsState(if (pressed && enabled) depth - 1.dp else 0.dp, tween(60), label = "push")
    val face = if (enabled) color else Color(0xFFC9D0E8)
    val shadowEdge = if (enabled) edge else Color(0xFFAEB6D2)
    Box(modifier.height(height + depth).clickable(src, null, enabled = enabled, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(height).offset(y = depth).clip(RoundedCornerShape(50)).background(shadowEdge))
        Box(
            Modifier.fillMaxWidth().height(height).offset(y = push).clip(RoundedCornerShape(50))
                .background(Brush.verticalGradient(listOf(face.copy(alpha = 1f), face)))
                .border(2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            Text(text, style = TextStyle(color = textColor, fontSize = fontSize.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp,
                shadow = Shadow(Color.Black.copy(alpha = 0.18f), Offset(0f, 2f), 2f)))
        }
    }
}

/** Coin göstergesi; konumunu coin uçuş animasyonu için bildirir. */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
    DisposableEffect(Unit) { onDispose { CoinFly.target = null } }
    Row(
        modifier.pastelCard(50.dp, elevation = 3.dp).padding(horizontal = 12.dp, vertical = 6.dp)
            .onGloballyPositioned { val b = it.boundsInRoot(); CoinFly.target = Offset(b.left + 18f, b.center.y) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🪙", fontSize = 18.sp)
        Spacer(Modifier.width(6.dp))
        AnimatedCounter(value = coins, color = Pastel.ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
    }
}

/** Coin uçuşunun hedefi (ekrandaki coin göstergesi). */
object CoinFly { var target: Offset? by mutableStateOf(null) }

/** Bekleyen ödül/işlem var demek: kırmızı nokta. */
@Composable
fun RedDot(modifier: Modifier = Modifier, count: Int? = null) {
    val s by rememberInfiniteTransition(label = "dot").animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "dotS")
    Box(
        modifier.size(if (count != null) 18.dp else 12.dp).graphicsLayer { scaleX = s; scaleY = s }
            .clip(CircleShape).background(Pastel.danger).border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) { if (count != null) Text("$count", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black) }
}

/** Küçük kare kısayol kutusu (emoji + kısa yazı), istenirse kırmızı noktalı. */
@Composable
fun IconTile(emoji: String, label: String, modifier: Modifier = Modifier, dot: Boolean = false, onClick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier.fillMaxSize().pastelCard(18.dp, elevation = 4.dp).clickable(onClick = onClick).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Text(emoji, fontSize = 26.sp)
            Text(label, color = Pastel.inkSoft, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (dot) RedDot(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = Pastel.ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
}

/** Kartın başlığında kullanılan, yumuşak renkli emoji kutusu. */
@Composable
fun EmojiBadge(emoji: String, color: Color, size: Dp = 64.dp) {
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(-3f, 3f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bobY")
    Box(
        Modifier.size(size).graphicsLayer { translationY = if (UiPrefs.reduceMotion) 0f else bob }
            .clip(RoundedCornerShape(size / 4)).background(Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), color)))
            .border(2.dp, Color.White, RoundedCornerShape(size / 4)),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = (size.value * 0.5f).sp) }
}

/** Basit dalga yardımcıları. */
fun wave01(t: Float, phase: Float = 0f) = (sin((t + phase) * 6.2832f) + 1f) / 2f

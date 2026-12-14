package com.miniplay.ui.blockblast

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievements
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.GameIds
import com.miniplay.data.Stats
import com.miniplay.data.continueCost
import com.miniplay.data.Cosmetics
import com.miniplay.data.QuestKind
import com.miniplay.data.Quests
import com.miniplay.data.StageResult
import com.miniplay.ui.Praise
import com.miniplay.ui.PraiseOverlay
import com.miniplay.ui.ThemeChip
import com.miniplay.ui.ThemedBackground
import com.miniplay.ui.drawFxParticle
import com.miniplay.ui.emptyCellColor
import com.miniplay.ui.themedBoard
import com.miniplay.ui.AnimatedCounter
import com.miniplay.ui.GameOverOverlay
import com.miniplay.ui.GamePauseOverlay
import com.miniplay.ui.HowToPlayDialog
import com.miniplay.ui.HowToPlayTexts
import com.miniplay.ui.rememberHowToPlayState
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// ============================================================================
// RENKLER VE BLOK STİLİ
// ============================================================================

private val BlockAccent = Color(0xFFB47CFF)
private val Gold = Color(0xFFFFD54F)

/** Modern blok paleti: (açık üst ton, koyu alt ton). 0 = boş, 1..7 = renkler, 8 = engel bloğu. */
private val BLOCK_PALETTE = listOf(
    Color(0xFFFFFFFF) to Color(0xFFFFFFFF),
    Color(0xFFFF6B8B) to Color(0xFFE8285F), // mercan
    Color(0xFF5CB8FF) to Color(0xFF2F6BF5), // mavi
    Color(0xFF5BF29A) to Color(0xFF17B169), // yeşil
    Color(0xFFFFC15E) to Color(0xFFFF7A30), // turuncu
    Color(0xFFC08BFF) to Color(0xFF7B3DF0), // mor
    Color(0xFF4FF5E6) to Color(0xFF13B4C8), // turkuaz
    Color(0xFFFF9BE0) to Color(0xFFE04FB5), // pembe
    Color(0xFF5A6080) to Color(0xFF363A52), // engel (gri-lacivert)
)
// Aktif temanın paleti (ekran her çizimde temaya göre günceller)
private var activePalette: List<Pair<Color, Color>> = BLOCK_PALETTE
private var activeEmptyColor: Color = Color.White.copy(alpha = 0.045f)
private fun blockTop(i: Int) = activePalette[i.coerceIn(0, 8)].first
private fun blockBottom(i: Int) = activePalette[i.coerceIn(0, 8)].second

/** Modern blok görünümü: dikey renk geçişi + üstte parlama izi + altta hafif gölge. */
private fun Modifier.blockStyle(colorIdx: Int, corner: Dp = 7.dp): Modifier = this
    .clip(RoundedCornerShape(corner))
    .background(Brush.verticalGradient(listOf(blockTop(colorIdx), blockBottom(colorIdx))))
    .drawWithContent {
        drawContent()
        drawRoundRect(
            Color.White.copy(alpha = 0.38f),
            topLeft = Offset(size.width * 0.14f, size.height * 0.1f),
            size = Size(size.width * 0.72f, size.height * 0.16f),
            cornerRadius = CornerRadius(size.height * 0.08f)
        )
        drawRect(Color.Black.copy(alpha = 0.16f), topLeft = Offset(0f, size.height * 0.84f), size = Size(size.width, size.height * 0.16f))
        // Renk körü modu: her renge ayrı bir şekil işareti
        if (com.miniplay.ui.theme.UiPrefs.colorBlind && colorIdx in 1..7) {
            val c = Offset(size.width / 2, size.height / 2); val r = size.minDimension * 0.2f
            val mark = Color.White.copy(alpha = 0.85f); val stroke = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.35f)
            when (colorIdx) {
                1 -> drawCircle(mark, r, c)
                2 -> drawRect(mark, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
                3 -> drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y + r); lineTo(c.x - r, c.y + r); close() }, mark)
                4 -> drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(c.x, c.y - r * 1.2f); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r * 1.2f); lineTo(c.x - r, c.y); close() }, mark)
                5 -> { drawRect(mark, Offset(c.x - r, c.y - r * 0.3f), Size(r * 2, r * 0.6f)); drawRect(mark, Offset(c.x - r * 0.3f, c.y - r), Size(r * 0.6f, r * 2)) }
                6 -> drawCircle(mark, r, c, style = stroke)
                else -> { drawLine(mark, Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r), r * 0.4f); drawLine(mark, Offset(c.x + r, c.y - r), Offset(c.x - r, c.y + r), r * 0.4f) }
            }
        }
    }

// ============================================================================
// EFEKT SİSTEMİ (parçacıklar + ışık hüzmeleri)
// ============================================================================

private class Fx {
    class P(var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Color, var life: Float, val size: Float, val decay: Float)
    class Beam(val isRow: Boolean, val index: Int, var life: Float = 1f)

    val parts = ArrayList<P>()
    val beams = ArrayList<Beam>()
    val active get() = parts.isNotEmpty() || beams.isNotEmpty()

    fun burst(cx: Float, cy: Float, color: Color, count: Int, speed: Float, sizePx: Float) {
        repeat(count) {
            val a = Random.nextFloat() * 6.2832f
            val s = speed * (0.4f + Random.nextFloat() * 0.8f)
            parts.add(P(cx, cy, cos(a) * s, sin(a) * s - speed * 0.5f, color, 1f, sizePx * (0.6f + Random.nextFloat() * 0.7f), 1.3f + Random.nextFloat() * 0.8f))
        }
    }

    fun update(dt: Float, gravity: Float) {
        for (p in parts) {
            p.x += p.vx * dt; p.y += p.vy * dt
            p.vy += gravity * dt
            p.vx *= (1f - 1.2f * dt)
            p.life -= p.decay * dt
        }
        parts.removeAll { it.life <= 0f }
        for (b in beams) b.life -= 2.6f * dt
        beams.removeAll { it.life <= 0f }
    }
}

/** Tahtanın üstünde süzülen yazı ("+120", "Harika!"). x/y tahta içi piksel konumu. */
private data class Popup(val id: Long, val text: String, val color: Color, val x: Float, val y: Float, val big: Boolean)

// ============================================================================
// EKRAN
// ============================================================================

/** "Günün Tahtası" için ayrı ViewModel (kendi kayıt dosyası, tarih tohumlu başlangıç). */
@Composable
fun dailyBlockViewModel(): BlockBlastViewModel {
    val app = LocalContext.current.applicationContext as android.app.Application
    return viewModel(key = "bb_daily", factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = BlockBlastViewModel(app, daily = true) as T
    })
}

@Composable
fun BlockBlastScreen(
    coinsVm: CoinsViewModel? = null, onBack: () -> Unit, daily: Boolean = false,
    vm: BlockBlastViewModel = if (daily) dailyBlockViewModel() else viewModel()
) {
    val state by vm.state.collectAsState()
    val density = LocalDensity.current
    val context = LocalContext.current

    // Titreşim, ana ekrandaki ayara uyar (kapalıysa hiç titremez)
    val systemHaptic = LocalHapticFeedback.current
    val haptic = remember(systemHaptic, coinsVm) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                if (coinsVm?.vibrationEnabled?.value != false) systemHaptic.performHapticFeedback(hapticFeedbackType)
            }
        }
    }
    var isPaused by remember { mutableStateOf(false) }
    var showHelp by rememberHowToPlayState("blockblaster")

    // --- Tema, bölüm ve kişiselleştirme ---
    // Her yeni oyunda rastgele renk teması; bölüm hedefine ulaşılırsa renk kalır, ulaşılamazsa değişir.
    var themeVersion by remember { mutableIntStateOf(0) }
    val theme = remember(themeVersion) { Cosmetics.currentTheme(context, GameIds.BLOCK) }
    val boardStyle = remember { Cosmetics.board(context) }
    val bgStyle = remember { Cosmetics.bg(context) }
    val fxStyle = remember { Cosmetics.fx(context) }
    activePalette = theme.palette
    activeEmptyColor = emptyCellColor(boardStyle)
    val stage = remember(themeVersion) { Cosmetics.stage(context, GameIds.BLOCK) }
    var stageWon by remember(themeVersion) { mutableStateOf(!daily && Cosmetics.result(context, GameIds.BLOCK) == StageResult.WON) }
    // Günün tahtası: bugünkü en iyi skor
    val dailyKey = "bb_daily_" + java.time.LocalDate.now()
    var dailyBest by remember { mutableIntStateOf(Stats.max(context, dailyKey)) }
    val target = Cosmetics.blockTarget(stage)
    var praise by remember { mutableStateOf<Praise?>(null) }
    val startNewGame: () -> Unit = { if (!daily) { Cosmetics.onNewGame(context, GameIds.BLOCK); themeVersion++ }; vm.newGame() }
    BackHandler(enabled = !isPaused && !state.isGameOver) { isPaused = true }

    // --- Sürükle-bırak durumu ---
    var rootBoxPosition by remember { mutableStateOf(Offset.Zero) }
    var boardPosition by remember { mutableStateOf(Offset.Zero) }
    val trayCenters = remember { mutableStateMapOf<Int, Offset>() }
    var draggedShape by remember { mutableStateOf<BlockShape?>(null) }
    var dragGlobalOffset by remember { mutableStateOf(Offset.Zero) }
    var hoverRow by remember { mutableIntStateOf(-1) }
    var hoverCol by remember { mutableIntStateOf(-1) }
    var isValidHover by remember { mutableStateOf(false) }
    var previewLines by remember { mutableStateOf<Pair<List<Int>, List<Int>>?>(null) }
    var cellSizePx by remember { mutableFloatStateOf(0f) }
    val gapPx = with(density) { 3.dp.toPx() }
    val liftPx = with(density) { 90.dp.toPx() } // sürüklenen blok parmağın bu kadar üstünde durur

    // --- Efektler ---
    val fx = remember { Fx() }
    var fxTick by remember { mutableLongStateOf(0L) }
    val gravityPx = with(density) { 900.dp.toPx() }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L && fx.active) {
                    fx.update(((now - last) / 1e9f).coerceAtMost(0.05f), gravityPx)
                    fxTick = now
                }
                last = now
            }
        }
    }
    val popups = remember { mutableStateListOf<Popup>() }
    var lastDropCenter by remember { mutableStateOf<Offset?>(null) }
    val shake = remember { Animatable(0f) }
    val boardGlow = remember { Animatable(0f) }

    // Yanıp sönen vurgu (silinecek satır önizlemesi, aktif güç)
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.15f, 0.45f, infiniteRepeatable(tween(480), RepeatMode.Reverse), label = "pulseA"
    )

    // Satır/sütun silinince: ışık hüzmesi, parçacık patlaması, tahta sarsıntısı ve parlaması
    LaunchedEffect(state.isAnimating) {
        if (!state.isAnimating || cellSizePx <= 0f) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val cellPx = cellSizePx - gapPx
        val cleared = mutableSetOf<Int>()
        state.lastClearedLines.forEach { r -> fx.beams.add(Fx.Beam(true, r)); for (c in 0..7) cleared.add(r * 8 + c) }
        state.lastClearedCols.forEach { c -> fx.beams.add(Fx.Beam(false, c)); for (r in 0..7) cleared.add(r * 8 + c) }
        cleared.addAll(state.explodedCells)
        cleared.forEach { idx ->
            val color = state.grid[idx]
            if (color != 0) {
                val cx = (idx % 8) * cellSizePx + cellPx / 2; val cy = (idx / 8) * cellSizePx + cellPx / 2
                fx.burst(cx, cy, blockTop(color), 6, with(density) { 260.dp.toPx() }, cellPx * 0.16f)
            }
        }
        launch { boardGlow.snapTo(1f); boardGlow.animateTo(0f, tween(600)) }
        shake.snapTo(0f)
        for (v in listOf(9f, -7f, 5f, -3f, 0f)) shake.animateTo(v, tween(30))
    }

    // Puan artınca süzülen yazılar
    var lastScore by remember { mutableIntStateOf(state.score) }
    var lastLines by remember { mutableIntStateOf(state.totalClearedLines + state.totalClearedCols) }
    LaunchedEffect(state.score) {
        val delta = state.score - lastScore
        val lines = state.totalClearedLines + state.totalClearedCols
        val newLines = lines - lastLines
        lastScore = state.score; lastLines = lines
        if (delta <= 0 || cellSizePx <= 0f) return@LaunchedEffect
        val boardPx = cellSizePx * 8
        val drop = lastDropCenter ?: Offset(boardPx / 2, boardPx / 2)
        popups.add(Popup(System.nanoTime(), "+$delta", Color.White, drop.x, drop.y, big = false))
        if (newLines == 1) {
            val text = if (state.combo >= 2) "Güzel!  •  KOMBO x${state.combo}" else "Güzel!"
            popups.add(Popup(System.nanoTime() + 1, text, if (state.combo >= 2) Color(0xFFFFB347) else theme.accent, boardPx / 2, boardPx * 0.42f, big = true))
        }
        if (newLines > 0) { Stats.inc(context, "bb_lines", newLines); Quests.add(context, QuestKind.LINES, newLines) }
        // Büyük hamle: aynı anda 2+ satır/sütun → ekran ortasında kutlama
        val boardEmpty = newLines > 0 && state.grid.all { it == 0 }
        if (newLines >= 2 || boardEmpty) {
            Stats.inc(context, "big_moves"); Quests.add(context, QuestKind.BIG_MOVE, 1)
            val text = when {
                boardEmpty -> "TERTEMİZ!"
                newLines >= 5 -> "İNANILMAZ!"
                newLines == 4 -> "MUHTEŞEM!"
                newLines == 3 -> "HARİKA!"
                else -> "SÜPER!"
            }
            val sub = if (state.combo >= 2) "🔥 KOMBO x${state.combo}" else "$newLines hat birden!"
            praise = Praise(System.nanoTime(), text, sub, theme.accent, newLines.coerceAtLeast(3))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            Sfx.play(Sfx.Sound.POWER_UP)
        }
        Quests.reportMax(context, QuestKind.SCORE_BLOCK, state.score)
        // Bölüm hedefi: geçilirse bu renk seninle kalır
        if (!daily && !stageWon && state.score >= target) {
            stageWon = true
            Cosmetics.stageCleared(context, GameIds.BLOCK)
            coinsVm?.addCoins(20 + stage * 5)
            praise = Praise(System.nanoTime() + 2, "BÖLÜM $stage GEÇİLDİ!", "${theme.emoji} ${theme.name} seninle kalıyor  ·  +${20 + stage * 5} 🪙", theme.accent, 4)
        }
    }

    // Kombo rozeti her artışta zıplar + "Kombo Kralı" başarımı için en yüksek komboyu kaydet
    val comboPop = remember { Animatable(1f) }
    LaunchedEffect(state.combo) {
        if (state.combo > 0) {
            comboPop.snapTo(1.5f)
            launch { comboPop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f)) }
            Stats.recordMax(context, "bb_max_combo", state.combo)
            Quests.reportMax(context, QuestKind.COMBO, state.combo)
            coinsVm?.let { Achievements.evaluate(context, it) }
        }
    }

    // Oyun bitince coin (her 50 puan = 1); devam edilip tekrar bitince sadece yeni puanlar sayılır
    LaunchedEffect(state.isGameOver, state.coinsPaidForScore) {
        if (state.isGameOver && state.score > state.coinsPaidForScore) {
            Stats.recordGameOver(context, GameIds.BLOCK, state.score, state.score - state.coinsPaidForScore, isNewGame = state.continuesUsed == 0)
            coinsVm?.let { Achievements.evaluate(context, it) }
            coinsVm?.addCoins((state.score - state.coinsPaidForScore) / 50)
            vm.markCoinsPaid()
        }
    }
    LaunchedEffect(state.isGameOver) {
        if (!state.isGameOver) return@LaunchedEffect
        if (!daily) Cosmetics.gameLost(context, GameIds.BLOCK)
        else {
            // Günün ilk bitişi +50 coin; bugünkü en iyi skor kaydedilir
            if (!Stats.flag(context, dailyKey + "_done")) { Stats.setFlag(context, dailyKey + "_done"); coinsVm?.addCoins(50) }
            Stats.recordMax(context, dailyKey, state.score); Stats.recordMax(context, "bb_daily_best", state.score)
            dailyBest = Stats.max(context, dailyKey)
        }
    }
    val coins by (coinsVm?.coins ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0) }).collectAsState()
    val continuePrice = continueCost(state.continuesUsed)
    var powerHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(powerHint) { if (powerHint != null) { kotlinx.coroutines.delay(2200); powerHint = null } }

    Box(Modifier.fillMaxSize().onGloballyPositioned { rootBoxPosition = it.positionInRoot() }) {
        ThemedBackground(theme, bgStyle)

        // Yatay ekran / tablet: tahta solda, skor-güçler-tepsi sağda. Dikeyde alt alta.
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val wide = maxWidth > maxHeight
        val fullW = maxWidth
        val controls: @Composable () -> Unit = {
            // --- ÜST: geri | skor | duraklat ---
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton("‹", onBack)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BLOCK BLASTER", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    AnimatedCounter(value = state.score, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
                    Text("🏆 ${state.bestScore}", color = Gold.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (!daily) {
                    // Geri al: son yerleştirmeyi coin'le geri alır (her kullanımda fiyat artar)
                    val undoPrice = 30 * (state.undosUsed + 1)
                    RoundIconButton("↶") {
                        when {
                            !state.canUndo -> powerHint = "Geri alınacak hamle yok"
                            coinsVm?.spendCoins(undoPrice) == true -> { vm.undo(); Sfx.play(Sfx.Sound.CLICK); powerHint = "Hamle geri alındı (-$undoPrice 🪙)" }
                            else -> powerHint = "Geri almak için $undoPrice coin lazım"
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
                RoundIconButton("❚❚") { isPaused = true }
            }
            Spacer(Modifier.height(4.dp))
            if (daily) ThemeChip(theme, "📅 Günün Tahtası · bugün en iyi ${maxOf(dailyBest, if (state.isGameOver) state.score else 0)}")
            else ThemeChip(theme, if (stageWon) "Bölüm $stage ✔" else "Bölüm $stage · ${state.score.coerceAtMost(target)}/$target")

            // --- Kombo rozeti (yer sabit; görünmezken tahtayı itmez) ---
            Box(Modifier.height(34.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val comboAlpha by animateFloatAsState(if (state.combo > 0) 1f else 0f, tween(200), label = "comboA")
                Box(
                    Modifier.alpha(comboAlpha)
                        .graphicsLayer { scaleX = comboPop.value; scaleY = comboPop.value }
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFF7A30), Color(0xFFE04FB5))))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) { Text("🔥 KOMBO x${state.combo}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp) }
            }

            // --- Güç çipleri ---
            Row(Modifier.fillMaxWidth().height(62.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val tryPower = { mode: BlockPowerMode, count: Int, name: String ->
                    if (count > 0 || state.activePower == mode) { Sfx.play(Sfx.Sound.CLICK); vm.setPowerMode(mode) }
                    else powerHint = "$name bitti. Mağazadan alabilirsin 🛒"
                }
                PowerChip("🧨", "C4", state.dynamiteCount, Color(0xFFFF6B8B), state.activePower == BlockPowerMode.DYNAMITE, Modifier.weight(1f)) { tryPower(BlockPowerMode.DYNAMITE, state.dynamiteCount, "C4") }
                PowerChip("🌊", "Tsunami", state.rowBombCount, Color(0xFF5CB8FF), state.activePower == BlockPowerMode.ROW_BOMB, Modifier.weight(1f)) { tryPower(BlockPowerMode.ROW_BOMB, state.rowBombCount, "Tsunami") }
                PowerChip("⚡", "Yıldırım", state.colBombCount, Gold, state.activePower == BlockPowerMode.COL_BOMB, Modifier.weight(1f)) { tryPower(BlockPowerMode.COL_BOMB, state.colBombCount, "Yıldırım") }
            }

            // --- İpucu satırı (sabit yükseklik) ---
            Box(Modifier.fillMaxWidth().height(30.dp), contentAlignment = Alignment.Center) {
                val hint = powerHint ?: when (state.activePower) {
                    BlockPowerMode.DYNAMITE -> "Patlatmak için bir bloğa dokun"
                    BlockPowerMode.ROW_BOMB -> "Silinecek satırdaki bir bloğa dokun"
                    BlockPowerMode.COL_BOMB -> "Silinecek sütundaki bir bloğa dokun"
                    BlockPowerMode.NONE -> null
                }
                val hintAlpha by animateFloatAsState(if (hint != null) 1f else 0f, tween(180), label = "hintA")
                Text(hint ?: "", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.alpha(hintAlpha))
            }

        }
        val boardView: @Composable (Modifier) -> Unit = { boardMod ->
            // --- TAHTA: kalan alana sığan en büyük kare ---
            Box(boardMod, contentAlignment = if (wide) Alignment.Center else Alignment.TopCenter) {
                val borderColor by animateColorAsState(
                    when {
                        previewLines?.let { it.first.isNotEmpty() || it.second.isNotEmpty() } == true -> Color(0xFF7CF5FF)
                        state.activePower != BlockPowerMode.NONE -> Color(0xFFFF6B8B)
                        else -> Color.Transparent
                    }, tween(200), label = "boardBorder"
                )
                Box(
                    Modifier.aspectRatio(1f)
                        .graphicsLayer { translationX = shake.value * density.density }
                        .themedBoard(theme, boardStyle, 22.dp, highlight = borderColor.takeIf { it.alpha > 0.05f })
                        .background(theme.accent.copy(alpha = boardGlow.value * 0.18f))
                        .padding(8.dp)
                        .onGloballyPositioned { boardPosition = it.positionInRoot() }
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val gap = 3.dp
                        val cellDp = (maxWidth - gap * 7) / 8
                        cellSizePx = with(density) { cellDp.toPx() + gap.toPx() }

                        repeat(64) { index ->
                            val r = index / 8; val c = index % 8
                            val colorIdx = state.grid[index]
                            val isGhostCell = draggedShape?.cells?.any { (sr, sc) -> hoverRow + sr == r && hoverCol + sc == c } == true
                            val isPreviewClear = previewLines?.first?.contains(r) == true || previewLines?.second?.contains(c) == true
                            val isClearing = state.lastClearedLines.contains(r) || state.lastClearedCols.contains(c) || state.explodedCells.contains(index)
                            val cellMod = Modifier.size(cellDp).graphicsLayer { translationX = c * cellSizePx; translationY = r * cellSizePx }

                            if (colorIdx == 0) {
                                EmptyCell(cellMod, isGhostCell, isValidHover, draggedShape?.colorIndex ?: 1, isPreviewClear, pulse)
                            } else {
                                FilledCell(
                                    cellMod, colorIdx, isClearing, isPreviewClear, pulse,
                                    powerActive = state.activePower != BlockPowerMode.NONE,
                                    clickable = state.activePower != BlockPowerMode.NONE && !isPaused,
                                    onClick = { vm.usePowerOn(index) }
                                )
                            }
                        }

                        // Parçacıklar ve ışık hüzmeleri
                        Canvas(Modifier.fillMaxSize()) {
                            @Suppress("UNUSED_VARIABLE") val tick = fxTick // her karede yeniden çiz
                            val cellPx = cellSizePx - gapPx
                            for (b in fx.beams) {
                                val spread = cellPx * (0.5f + (1f - b.life) * 0.8f)
                                if (b.isRow) {
                                    val cy = b.index * cellSizePx + cellPx / 2
                                    drawRect(
                                        Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = b.life * 0.85f), Color.Transparent), startY = cy - spread, endY = cy + spread),
                                        topLeft = Offset(0f, cy - spread), size = Size(size.width, spread * 2)
                                    )
                                } else {
                                    val cx = b.index * cellSizePx + cellPx / 2
                                    drawRect(
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = b.life * 0.85f), Color.Transparent), startX = cx - spread, endX = cx + spread),
                                        topLeft = Offset(cx - spread, 0f), size = Size(spread * 2, size.height)
                                    )
                                }
                            }
                            for (p in fx.parts) {
                                val a = p.life.coerceIn(0f, 1f)
                                drawFxParticle(fxStyle, p.x, p.y, p.size * (0.5f + 0.5f * a), p.color, a, (p.x + p.y) * 2f)
                            }
                        }

                        // Süzülen puan/övgü yazıları
                        popups.forEach { p -> key(p.id) { ScorePopup(p) { popups.remove(p) } } }
                    }
                }
            }

        }
        val trayView: @Composable () -> Unit = {
            // --- TEPSİ: sıradaki 3 blok ---
            Row(
                Modifier.fillMaxWidth().height(128.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
            ) {
                state.hand.forEachIndexed { idx, shape ->
                    if (shape != null) {
                        val canPlace = remember(state.grid, shape.id) {
                            (0..7).any { rr -> (0..7).any { cc -> vm.simulatePlacement(shape, rr, cc) != null } }
                        }
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight()
                                .onGloballyPositioned { val pos = it.positionInRoot(); trayCenters[shape.id] = Offset(pos.x + it.size.width / 2f, pos.y + it.size.height / 2f) }
                                .pointerInput(shape.id) {
                                    detectDragGestures(
                                        onDragStart = { _ ->
                                            if (state.isAnimating || state.activePower != BlockPowerMode.NONE || isPaused) return@detectDragGestures
                                            draggedShape = shape; dragGlobalOffset = trayCenters[shape.id] ?: Offset.Zero
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        onDrag = { change, dragAmount ->
                                            if (draggedShape?.id != shape.id) return@detectDragGestures
                                            change.consume(); dragGlobalOffset += dragAmount
                                            val shapeCols = shape.cells.maxOf { it.second } + 1; val shapeRows = shape.cells.maxOf { it.first } + 1
                                            val boardLocalX = dragGlobalOffset.x - boardPosition.x; val boardLocalY = (dragGlobalOffset.y - liftPx) - boardPosition.y
                                            val tCol = Math.round((boardLocalX - (shapeCols * cellSizePx) / 2f) / cellSizePx); val tRow = Math.round((boardLocalY - (shapeRows * cellSizePx) / 2f) / cellSizePx)
                                            if (tRow != hoverRow || tCol != hoverCol) {
                                                hoverRow = tRow; hoverCol = tCol
                                                val sim = vm.simulatePlacement(shape, tRow, tCol)
                                                isValidHover = sim != null; previewLines = sim
                                                if (isValidHover) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            if (draggedShape?.id == shape.id && isValidHover) {
                                                val shapeCols = shape.cells.maxOf { it.second } + 1; val shapeRows = shape.cells.maxOf { it.first } + 1
                                                lastDropCenter = Offset((hoverCol + shapeCols / 2f) * cellSizePx, (hoverRow + shapeRows / 2f) * cellSizePx)
                                                vm.placeBlock(shape.id, hoverRow, hoverCol)
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            draggedShape = null; hoverRow = -1; hoverCol = -1; previewLines = null
                                        },
                                        onDragCancel = { draggedShape = null; hoverRow = -1; hoverCol = -1; previewLines = null }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            key(shape.id) {
                                TrayShape(shape, appearDelay = idx * 70L, dimmed = !canPlace, beingDragged = draggedShape?.id == shape.id)
                            }
                        }
                    } else Spacer(Modifier.weight(1f))
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                boardView(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(minOf(400.dp, fullW * 0.42f)).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    controls()
                    Spacer(Modifier.weight(1f))
                    trayView()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                controls()
                boardView(Modifier.fillMaxWidth().weight(1f))
                Spacer(Modifier.height(12.dp))
                trayView()
                Spacer(Modifier.height(14.dp))
            }
        }
        }

        // --- Sürüklenen blok (parmağı takip eder, geçerli yerde hücreye oturur) ---
        draggedShape?.let { shape ->
            val cellDp = with(density) { (cellSizePx - gapPx).toDp() }
            val shapeCols = shape.cells.maxOf { it.second } + 1; val shapeRows = shape.cells.maxOf { it.first } + 1
            val liftScale by animateFloatAsState(if (isValidHover) 1f else 1.08f, spring(stiffness = 600f), label = "lift")
            Box(Modifier.graphicsLayer {
                val followX = dragGlobalOffset.x - (shapeCols * cellSizePx) / 2f
                val followY = dragGlobalOffset.y - liftPx - (shapeRows * cellSizePx) / 2f
                translationX = if (isValidHover) (boardPosition.x + hoverCol * cellSizePx) - rootBoxPosition.x else followX - rootBoxPosition.x
                translationY = if (isValidHover) (boardPosition.y + hoverRow * cellSizePx) - rootBoxPosition.y else followY - rootBoxPosition.y
                scaleX = liftScale; scaleY = liftScale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
            }) {
                shape.cells.forEach { (r, c) ->
                    Box(
                        Modifier.offset(x = with(density) { (c * cellSizePx).toDp() }, y = with(density) { (r * cellSizePx).toDp() })
                            .size(cellDp)
                            .graphicsLayer { shadowElevation = 16f; shape.colorIndex.let { spotShadowColor = blockBottom(it); ambientShadowColor = blockBottom(it) }; this.shape = RoundedCornerShape(7.dp) }
                            .blockStyle(shape.colorIndex)
                    )
                }
            }
        }

        PraiseOverlay(praise, theme, fxStyle) { praise = null }

        GameOverOverlay(
            visible = state.isGameOver,
            title = if (daily) "Günün Tahtası bitti!" else "Hamle kalmadı!",
            score = state.score,
            bestScore = state.bestScore,
            accent = theme.accent,
            extra = when {
                daily -> "📅 Günün Tahtası · bugünkü en iyin: ${maxOf(dailyBest, state.score)}\nAynı tahtayla tekrar deneyebilirsin. Yarın yeni tahta!"
                stageWon -> "✔ Bölüm $stage geçildi! ${theme.emoji} ${theme.name} seninle kalıyor."
                else -> "Bölüm $stage geçilemedi (hedef $target). Yeni oyunda renk değişecek."
            },
            continuePrice = continuePrice,
            coins = coins,
            onContinue = { if (coinsVm?.spendCoins(continuePrice) == true) { Sfx.play(Sfx.Sound.POWER_UP); vm.continueGame() } },
            onRestart = startNewGame,
            onHome = onBack
        )

        if (isPaused) {
            GamePauseOverlay(
                accent = theme.accent,
                onResume = { isPaused = false },
                onRestart = { isPaused = false; startNewGame() },
                onHelp = { showHelp = true },
                onHome = onBack
            )
        }

        if (showHelp) HowToPlayDialog(HowToPlayTexts.blockBlaster) { showHelp = false }
    }
}

// ============================================================================
// PARÇALAR
// ============================================================================

@Composable
private fun RoundIconButton(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(symbol, color = Color.White, fontSize = if (symbol == "‹") 26.sp else 14.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PowerChip(icon: String, name: String, count: Int, accent: Color, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (active) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f), tween(180), label = "chipBg")
    val border by animateColorAsState(if (active) accent else Color.White.copy(alpha = 0.10f), tween(180), label = "chipBorder")
    val scale by animateFloatAsState(if (active) 1.04f else 1f, spring(dampingRatio = 0.5f), label = "chipScale")
    Box(
        modifier.fillMaxHeight()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .alpha(if (count > 0 || active) 1f else 0.45f)
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Text(icon, fontSize = 17.sp)
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("x$count", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun EmptyCell(modifier: Modifier, isGhost: Boolean, validHover: Boolean, ghostColor: Int, isPreviewClear: Boolean, pulse: Float) {
    val bg = when {
        isGhost && validHover -> blockTop(ghostColor).copy(alpha = 0.35f)
        isGhost -> Color(0xFFFF5470).copy(alpha = 0.25f)
        isPreviewClear -> Color(0xFF7CF5FF).copy(alpha = pulse * 0.6f)
        else -> activeEmptyColor
    }
    Box(
        modifier.clip(RoundedCornerShape(7.dp)).background(bg)
            .then(if (isGhost && validHover) Modifier.border(1.5.dp, blockTop(ghostColor).copy(alpha = 0.9f), RoundedCornerShape(7.dp)) else Modifier)
    )
}

@Composable
private fun FilledCell(
    modifier: Modifier, colorIdx: Int, isClearing: Boolean, isPreviewClear: Boolean, pulse: Float,
    powerActive: Boolean, clickable: Boolean, onClick: () -> Unit
) {
    // Yerleşince küçük bir "pop"
    val appear = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 700f)) }
    // Silinirken önce şişip beyaz parlar, sonra küçülerek kaybolur
    val clearScale by animateFloatAsState(
        if (isClearing) 0f else 1f,
        if (isClearing) keyframes { durationMillis = 260; 1.18f at 70; 0f at 260 } else snap(),
        label = "clearScale"
    )
    val flash by animateFloatAsState(if (isClearing) 0.9f else 0f, tween(70), label = "flash")

    Box(
        modifier
            .graphicsLayer { val s = appear.value * clearScale; scaleX = s; scaleY = s }
            .blockStyle(colorIdx)
            .clickable(enabled = clickable, onClick = onClick)
    ) {
        if (flash > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash)))
        if (isPreviewClear) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = pulse)))
        if (powerActive) Box(Modifier.fillMaxSize().border(2.dp, Color(0xFFFF5470).copy(alpha = 0.5f + pulse), RoundedCornerShape(7.dp)))
    }
}

/** Tepsideki blok: sırayla "pop" yaparak gelir; hiçbir yere sığmıyorsa soluk görünür. */
@Composable
private fun TrayShape(shape: BlockShape, appearDelay: Long, dimmed: Boolean, beingDragged: Boolean) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(appearDelay); appear.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 400f)) }
    val alpha by animateFloatAsState(if (beingDragged) 0.15f else if (dimmed) 0.35f else 1f, tween(150), label = "trayAlpha")

    val rows = shape.cells.maxOf { it.first } + 1; val cols = shape.cells.maxOf { it.second } + 1
    BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
        val cell = minOf(maxWidth / 5, maxHeight / 5)
        Box(
            Modifier.size(cell * cols, cell * rows)
                .graphicsLayer { scaleX = appear.value; scaleY = appear.value; this.alpha = alpha }
        ) {
            shape.cells.forEach { (r, c) ->
                Box(Modifier.offset(cell * c, cell * r).padding(1.5.dp).size(cell - 3.dp).blockStyle(shape.colorIndex, 5.dp))
            }
        }
    }
}

@Composable
private fun ScorePopup(p: Popup, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (p.big) 1200 else 850, easing = LinearOutSlowInEasing))
        onDone()
    }
    val density = LocalDensity.current
    val t = progress.value
    val scale = when {
        !p.big -> 1f
        t < 0.15f -> 0.5f + (t / 0.15f) * 0.7f
        t < 0.3f -> 1.2f - ((t - 0.15f) / 0.15f) * 0.2f
        else -> 1f
    }
    val alpha = if (t > 0.65f) 1f - (t - 0.65f) / 0.35f else 1f
    val rise = with(density) { (if (p.big) 24.dp else 46.dp).toPx() } * t

    Text(
        p.text,
        color = p.color,
        style = TextStyle(
            fontSize = if (p.big) 28.sp else 20.sp,
            fontWeight = FontWeight.Black,
            shadow = Shadow(p.color.copy(alpha = 0.9f), Offset.Zero, blurRadius = 18f)
        ),
        maxLines = 1,
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = Int.MAX_VALUE))
                layout(0, 0) {
                    placeable.place((p.x - placeable.width / 2f).roundToInt(), (p.y - placeable.height / 2f - rise).roundToInt())
                }
            }
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha.coerceIn(0f, 1f) }
    )
}

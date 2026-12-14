package com.miniplay.ui.snake

import android.app.Application
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievements
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.Cosmetics
import com.miniplay.data.GameIds
import com.miniplay.data.QuestKind
import com.miniplay.data.Quests
import com.miniplay.data.SaveFiles
import com.miniplay.data.Stats
import com.miniplay.data.continueCost
import com.miniplay.ui.AnimatedCounter
import com.miniplay.ui.GameOverOverlay
import com.miniplay.ui.GamePauseOverlay
import com.miniplay.ui.HowToPlayDialog
import com.miniplay.ui.HowToPlayTexts
import com.miniplay.ui.Praise
import com.miniplay.ui.PraiseOverlay
import com.miniplay.ui.ThemeChip
import com.miniplay.ui.ThemedBackground
import com.miniplay.ui.drawStar
import com.miniplay.ui.rememberHowToPlayState
import com.miniplay.ui.themedBoard
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

// ============================================================================
// OYUN MANTIĞI
// ============================================================================

const val SNAKE_N = 17

data class SnakeState(
    val body: List<Int> = emptyList(),   // baş = ilk eleman (hücre indeksi r*N+c)
    val dir: Int = 0,                    // 0 yukarı, 1 sağ, 2 aşağı, 3 sol
    val food: Int = -1,
    val golden: Int = -1,                // altın elma (+50), kısa süre kalır
    val goldenTicks: Int = 0,
    val rocks: Set<Int> = emptySet(),    // puan arttıkça çıkan kayalar
    val score: Int = 0,
    val best: Int = 0,
    val eaten: Int = 0,
    val goldenEaten: Int = 0,
    val isGameOver: Boolean = false,
    val started: Boolean = false,        // ilk kaydırmaya kadar bekler
    val continuesUsed: Int = 0,
    val coinsPaidForScore: Int = 0,
    val tick: Long = 0
) {
    val length get() = body.size
    /** Yılan uzadıkça hızlanır. */
    val intervalMs get() = (165 - (length - 3) * 3).coerceAtLeast(62).toLong()
}

class SnakeViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(SaveFiles.SNAKE, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(SnakeState(best = prefs.getInt("best", 0)))
    val state = _state.asStateFlow()
    private val queued = ArrayDeque<Int>()   // hızlı kaydırmalarda en fazla 2 dönüş sıraya alınır
    private var loop: Job? = null
    var paused = false

    init { newGame() }

    private fun dr(d: Int) = when (d) { 0 -> -1; 2 -> 1; else -> 0 }
    private fun dc(d: Int) = when (d) { 1 -> 1; 3 -> -1; else -> 0 }

    fun newGame() {
        val mid = SNAKE_N / 2
        val body = listOf(mid * SNAKE_N + mid, (mid + 1) * SNAKE_N + mid, (mid + 2) * SNAKE_N + mid)
        queued.clear()
        _state.value = SnakeState(body = body, best = _state.value.best).let { it.copy(food = freeCell(it)) }
        startLoop()
    }

    private fun freeCell(st: SnakeState, avoidNearHead: Boolean = false): Int {
        val head = st.body.firstOrNull() ?: 0
        val free = (0 until SNAKE_N * SNAKE_N).filter {
            it !in st.body && it !in st.rocks && it != st.food && it != st.golden &&
                (!avoidNearHead || abs(it / SNAKE_N - head / SNAKE_N) + abs(it % SNAKE_N - head % SNAKE_N) > 4)
        }
        return if (free.isEmpty()) -1 else free.random()
    }

    fun turn(d: Int) {
        val st = _state.value
        if (st.isGameOver) return
        val last = queued.lastOrNull() ?: st.dir
        if ((d + 2) % 4 == last) return            // geri dönüş yok
        if (!st.started) { _state.value = st.copy(started = true); if (d == st.dir) return }
        if (d == last) return
        if (queued.size < 2) queued.addLast(d)
    }

    private fun startLoop() {
        loop?.cancel()
        loop = viewModelScope.launch {
            while (true) {
                delay(_state.value.intervalMs)
                if (!paused && _state.value.started && !_state.value.isGameOver) step()
            }
        }
    }

    private fun step() {
        var st = _state.value
        val d = queued.removeFirstOrNull() ?: st.dir
        val head = st.body.first()
        val r = head / SNAKE_N + dr(d); val c = head % SNAKE_N + dc(d)
        val next = r * SNAKE_N + c
        val eating = next == st.food
        val bodyToCheck = if (eating) st.body else st.body.dropLast(1)
        if (r !in 0 until SNAKE_N || c !in 0 until SNAKE_N || next in bodyToCheck || next in st.rocks) {
            Sfx.play(Sfx.Sound.GAME_OVER)
            val best = maxOf(st.best, st.score)
            prefs.edit().putInt("best", best).apply()
            _state.value = st.copy(isGameOver = true, best = best, dir = d)
            return
        }
        var body = listOf(next) + st.body
        var score = st.score; var eaten = st.eaten; var gEaten = st.goldenEaten
        var golden = st.golden; var gTicks = st.goldenTicks - 1
        if (eating) {
            score += 10; eaten++
            Sfx.play(Sfx.Sound.MERGE)
        } else body = body.dropLast(1)
        if (next == st.golden) {
            score += 50; gEaten++; golden = -1
            body = body + List(2) { body.last() }   // altın elma 2 boğum daha uzatır
            Sfx.play(Sfx.Sound.POWER_UP)
        }
        if (gTicks <= 0) golden = -1
        st = st.copy(body = body, dir = d, score = score, eaten = eaten, goldenEaten = gEaten, golden = golden, goldenTicks = gTicks, tick = st.tick + 1)
        if (eating) {
            st = st.copy(food = freeCell(st))
            // Her 6 elmada bir altın elma; her 100 puanda bir kaya
            if (eaten % 6 == 0) st = st.copy(golden = freeCell(st), goldenTicks = 45)
            if (score / 100 > (score - 10) / 100 && st.rocks.size < 14) st = st.copy(rocks = st.rocks + freeCell(st, avoidNearHead = true))
        }
        _state.value = st
    }

    /** Coin ile devam: yılan ortada yarı boyunda yeniden doğar, yolundaki kayalar kalkar. */
    fun revive() {
        val st = _state.value
        val len = (st.length / 2).coerceIn(3, SNAKE_N - 4)
        val mid = SNAKE_N / 2
        val body = List(len) { i -> (mid + i).coerceAtMost(SNAKE_N - 1) * SNAKE_N + mid }
        queued.clear()
        _state.value = st.copy(body = body, dir = 0, isGameOver = false, started = false,
            rocks = st.rocks.filter { it % SNAKE_N != mid }.toSet(), continuesUsed = st.continuesUsed + 1)
    }

    fun markCoinsPaid() { _state.value = _state.value.copy(coinsPaidForScore = _state.value.score) }
}

// ============================================================================
// EKRAN
// ============================================================================

@Composable
fun SnakeScreen(coinsVm: CoinsViewModel? = null, onBack: () -> Unit, vm: SnakeViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var isPaused by remember { mutableStateOf(false) }
    var showHelp by rememberHowToPlayState("snake")
    BackHandler(enabled = !isPaused && !state.isGameOver) { isPaused = true }
    LaunchedEffect(isPaused, showHelp) { vm.paused = isPaused || showHelp }

    var themeVersion by remember { mutableIntStateOf(0) }
    val theme = remember(themeVersion) { Cosmetics.currentTheme(context, GameIds.SNAKE) }
    val boardStyle = remember { Cosmetics.board(context) }
    val bgStyle = remember { Cosmetics.bg(context) }
    val fxStyle = remember { Cosmetics.fx(context) }
    var praise by remember { mutableStateOf<Praise?>(null) }
    val newGame: () -> Unit = {
        if (state.score >= 300) Cosmetics.stageCleared(context, GameIds.SNAKE) // 300 puan = bölüm: renk kalır
        Cosmetics.onNewGame(context, GameIds.SNAKE); themeVersion++; vm.newGame()
    }

    // Uzunluk dönüm noktaları → kutlama; rozet/görev kaydı
    LaunchedEffect(state.length) {
        Stats.recordMax(context, "snake_len", state.length)
        val text = when (state.length) { 10 -> "SÜPER!"; 20 -> "HARİKA!"; 35 -> "MUHTEŞEM!"; 50, 75, 100 -> "İNANILMAZ!"; else -> null }
        if (text != null && state.started) {
            praise = Praise(System.nanoTime(), text, "Uzunluk ${state.length}!", theme.accent, if (state.length >= 50) 5 else 3)
            Stats.inc(context, "big_moves"); Quests.add(context, QuestKind.BIG_MOVE, 1)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    LaunchedEffect(state.goldenEaten) { if (state.goldenEaten > 0) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    LaunchedEffect(state.score) {
        if (state.score > 0) Quests.reportMax(context, QuestKind.SCORE_SNAKE, state.score)
        if (state.score >= 300) com.miniplay.data.Streak.onStageCleared(context) // bölüm = 300 puan (seri günde bir kez sayar)
    }

    // Oyun sonu: coin (her 10 puan = 1), istatistik
    LaunchedEffect(state.isGameOver, state.coinsPaidForScore) {
        if (state.isGameOver && state.score > state.coinsPaidForScore) {
            Stats.recordGameOver(context, GameIds.SNAKE, state.score, state.score - state.coinsPaidForScore, isNewGame = state.continuesUsed == 0)
            coinsVm?.addCoins((state.score - state.coinsPaidForScore) / 10)
            coinsVm?.let { Achievements.evaluate(context, it) }
            vm.markCoinsPaid()
        }
        if (state.isGameOver && state.score < 300) Cosmetics.gameLost(context, GameIds.SNAKE)
    }
    val coins by (coinsVm?.coins ?: remember { MutableStateFlow(0) }).collectAsState()

    val pulse by rememberInfiniteTransition(label = "snake").animateFloat(0.8f, 1.15f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "p")
    val swipe = with(density) { 24.dp.toPx() }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            var acc = Offset.Zero
            detectDragGestures(onDragStart = { acc = Offset.Zero }) { change, d ->
                change.consume(); acc += d
                if (acc.getDistance() > swipe) {
                    vm.turn(if (abs(acc.x) > abs(acc.y)) (if (acc.x > 0) 1 else 3) else (if (acc.y > 0) 2 else 0))
                    acc = Offset.Zero
                }
            }
        }
    ) {
        ThemedBackground(theme, bgStyle)
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        val wide = maxWidth > maxHeight
        val header: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CircleBtn("‹", onBack)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("YILAN", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    AnimatedCounter(value = state.score, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    Text("🏆 ${maxOf(state.best, state.score)}", color = Color(0xFFFFD54F), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                CircleBtn("❚❚") { isPaused = true }
            }
            Spacer(Modifier.height(6.dp))
            ThemeChip(theme, "Uzunluk ${state.length}" + if (state.score >= 300) " · Bölüm ✔" else " · Hedef 300 puan")
            Spacer(Modifier.height(12.dp))

        }
        val boardView: @Composable (Modifier) -> Unit = { boardMod ->
            BoxWithConstraints(boardMod, contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                Box(Modifier.size(side).themedBoard(theme, boardStyle, 18.dp).padding(6.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cell = size.width / SNAKE_N
                        val gap = cell * 0.08f
                        fun at(i: Int) = Offset((i % SNAKE_N) * cell, (i / SNAKE_N) * cell)
                        // ızgara
                        for (i in 0 until SNAKE_N * SNAKE_N) if ((i / SNAKE_N + i % SNAKE_N) % 2 == 0)
                            drawRect(Color.White.copy(alpha = 0.035f), at(i), Size(cell, cell))
                        // kayalar
                        state.rocks.forEach { i ->
                            drawRoundRect(Color(0xFF3E3A4A), at(i) + Offset(gap, gap), Size(cell - 2 * gap, cell - 2 * gap), CornerRadius(cell * 0.25f))
                            drawRoundRect(Color.White.copy(alpha = 0.12f), at(i) + Offset(gap * 2, gap * 2), Size(cell * 0.4f, cell * 0.2f), CornerRadius(cell * 0.1f))
                        }
                        // elma
                        if (state.food >= 0) {
                            val c = at(state.food) + Offset(cell / 2, cell / 2)
                            drawCircle(Color(0xFFFF5252).copy(alpha = 0.3f), cell * 0.55f * pulse, c)
                            drawCircle(Color(0xFFFF1744), cell * 0.36f, c)
                            drawCircle(Color.White.copy(alpha = 0.5f), cell * 0.1f, c + Offset(-cell * 0.12f, -cell * 0.12f))
                            drawOval(Color(0xFF66BB6A), c + Offset(cell * 0.02f, -cell * 0.5f), Size(cell * 0.22f, cell * 0.14f))
                        }
                        // altın elma (yanıp söner)
                        if (state.golden >= 0 && (state.goldenTicks > 12 || state.tick % 2 == 0L)) {
                            val c = at(state.golden) + Offset(cell / 2, cell / 2)
                            drawCircle(Color(0xFFFFD54F).copy(alpha = 0.35f), cell * 0.65f * pulse, c)
                            drawStar(c, cell * 0.45f, Color(0xFFFFD54F))
                        }
                        // yılan: baştan kuyruğa renk geçişi
                        val n = state.body.size
                        state.body.asReversed().forEachIndexed { k, i ->
                            val idx = n - 1 - k
                            val t = if (n <= 1) 0f else idx.toFloat() / (n - 1)
                            val col = lerp(theme.blocks[0], theme.blocks[1], t)
                            val inset = gap + t * cell * 0.08f
                            drawRoundRect(col, at(i) + Offset(inset, inset), Size(cell - 2 * inset, cell - 2 * inset), CornerRadius(cell * 0.3f))
                        }
                        // baş + gözler
                        state.body.firstOrNull()?.let { h ->
                            val o = at(h)
                            drawRoundRect(theme.accent, o + Offset(gap * 0.5f, gap * 0.5f), Size(cell - gap, cell - gap), CornerRadius(cell * 0.35f))
                            val (ex, ey) = when (state.dir) { 0 -> 0f to -0.15f; 1 -> 0.15f to 0f; 2 -> 0f to 0.15f; else -> -0.15f to 0f }
                            val side1 = if (state.dir % 2 == 0) Offset(cell * 0.22f, 0f) else Offset(0f, cell * 0.22f)
                            val center = o + Offset(cell / 2 + ex * cell, cell / 2 + ey * cell)
                            listOf(center + side1, center - side1).forEach { e ->
                                drawCircle(Color.White, cell * 0.13f, e)
                                drawCircle(Color.Black, cell * 0.065f, e + Offset(ex * cell * 0.2f, ey * cell * 0.2f))
                            }
                        }
                    }
                    if (!state.started && !state.isGameOver) {
                        Text("Başlamak için kaydır 👆", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                }
            }

        }
        val dpad: @Composable () -> Unit = {
            // Yön tuşları (kaydırmak yerine dokunarak da oynanabilir)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DirBtn("▲") { vm.turn(0) }
                Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) { DirBtn("◀") { vm.turn(3) }; DirBtn("▶") { vm.turn(1) } }
                DirBtn("▼") { vm.turn(2) }
            }
        }
        // Yatay ekran / tablet: tahta solda, skor ve yön tuşları sağda
        if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            boardView(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(300.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                header(); Spacer(Modifier.weight(1f)); dpad()
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            header()
            boardView(Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(12.dp))
            dpad()
        }
        }

        PraiseOverlay(praise, theme, fxStyle) { praise = null }

        val price = continueCost(state.continuesUsed)
        GameOverOverlay(
            visible = state.isGameOver,
            title = "Yılan çarptı!",
            score = state.score,
            bestScore = state.best,
            accent = theme.accent,
            continuePrice = price,
            coins = coins,
            onContinue = { if (coinsVm?.spendCoins(price) == true) { Sfx.play(Sfx.Sound.POWER_UP); vm.revive() } },
            onRestart = newGame,
            onHome = onBack,
            extra = "Uzunluk: ${state.length}" + if (state.score >= 300) "  ·  ✔ Bölüm geçildi, ${theme.emoji} ${theme.name} kalıyor" else "  ·  300 puana ulaşırsan renk kalır"
        )
        if (isPaused) GamePauseOverlay(theme.accent, onResume = { isPaused = false }, onRestart = { isPaused = false; newGame() }, onHelp = { showHelp = true }, onHome = onBack)
        if (showHelp) HowToPlayDialog(HowToPlayTexts.snake) { showHelp = false }
    }
}

@Composable
private fun CircleBtn(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(symbol, color = Color.White, fontSize = if (symbol == "‹") 26.sp else 14.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun DirBtn(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.3f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(symbol, color = Color.White, fontSize = 20.sp) }
}

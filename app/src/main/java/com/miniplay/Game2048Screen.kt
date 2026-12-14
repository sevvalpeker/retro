package com.miniplay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miniplay.audio.Sfx
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.continueCost
import com.miniplay.data.Achievements
import com.miniplay.data.GameIds
import com.miniplay.data.Stats
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import com.miniplay.ui.GameOverOverlay
import com.miniplay.ui.GamePauseOverlay
import com.miniplay.ui.HowToPlayDialog
import com.miniplay.ui.HowToPlayTexts
import com.miniplay.ui.rememberHowToPlayState
import kotlin.math.abs
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.miniplay.ui.AnimatedCounter
import com.miniplay.data.ColorTheme
import com.miniplay.data.Cosmetics
import com.miniplay.data.QuestKind
import com.miniplay.data.Quests
import com.miniplay.data.StageResult
import com.miniplay.ui.Praise
import com.miniplay.ui.PraiseOverlay
import com.miniplay.ui.ThemeChip
import com.miniplay.ui.ThemedBackground
import com.miniplay.ui.emptyCellColor
import com.miniplay.ui.themedBoard
import com.miniplay.ui.themedTileColor
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay

private val Accent2048 = Color(0xFFFFAB40)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Game2048Screen(coinsVm: CoinsViewModel? = null, onBack: () -> Unit, vm: Game2048ViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val maxTile = state.grid.maxOrNull() ?: 0
    var isPaused by remember { mutableStateOf(false) }
    var showHelp by rememberHowToPlayState("2048")
    val context = LocalContext.current
    // Geri tuşu oyundan atmak yerine duraklatır
    BackHandler(enabled = !isPaused && !state.isGameOver) { isPaused = true }

    // --- Tema, bölüm ve kişiselleştirme (Block Blaster ile aynı kurallar) ---
    var themeVersion by remember { mutableIntStateOf(0) }
    val theme = remember(themeVersion) { Cosmetics.currentTheme(context, GameIds.G2048) }
    val boardStyle = remember { Cosmetics.board(context) }
    val bgStyle = remember { Cosmetics.bg(context) }
    val fxStyle = remember { Cosmetics.fx(context) }
    val stage = remember(themeVersion) { Cosmetics.stage(context, GameIds.G2048) }
    var stageWon by remember(themeVersion) { mutableStateOf(Cosmetics.result(context, GameIds.G2048) == StageResult.WON) }
    val tileTarget = Cosmetics.tileTarget(stage)
    var praise by remember { mutableStateOf<Praise?>(null) }
    val startNewGame: () -> Unit = { Cosmetics.onNewGame(context, GameIds.G2048); themeVersion++; vm.newGame() }
    var askSize by remember { mutableStateOf<Int?>(null) }
    val changeSize: (Int) -> Unit = { size -> Cosmetics.onNewGame(context, GameIds.G2048); themeVersion++; vm.newGame(size) }

    // En büyük taş: rozet/görev kaydı ve bölüm hedefi
    LaunchedEffect(maxTile) {
        Stats.recordMax(context, "2048_max_tile", maxTile)
        Quests.reportMax(context, QuestKind.TILE, maxTile)
        if (!stageWon && maxTile >= tileTarget) {
            stageWon = true
            Cosmetics.stageCleared(context, GameIds.G2048)
            coinsVm?.addCoins(20 + stage * 10)
            praise = Praise(System.nanoTime() + 2, "BÖLÜM $stage GEÇİLDİ!", "${theme.emoji} ${theme.name} seninle kalıyor  ·  +${20 + stage * 10} 🪙", theme.accent, 4)
        }
    }
    LaunchedEffect(state.score) { if (state.score > 0) Quests.reportMax(context, QuestKind.SCORE_2048, state.score) }
    LaunchedEffect(state.isGameOver) { if (state.isGameOver) Cosmetics.gameLost(context, GameIds.G2048) }

    // Büyük hamle: aynı anda çok birleşme ya da yeni büyük taş → "HARİKA!"
    var prevMax by remember { mutableIntStateOf(maxTile) }
    LaunchedEffect(state.moveCount) {
        val merges = state.mergedIds.size
        val biggest = state.grid.indices.filter { state.ids[it] in state.mergedIds }.maxOfOrNull { state.grid[it] } ?: 0
        val newBig = biggest > prevMax
        prevMax = maxOf(prevMax, maxTile)
        // Bölüm kutlaması ekrandayken üstüne başka kutlama yazma
        if (merges == 0 || praise?.text?.startsWith("BÖLÜM") == true) return@LaunchedEffect
        val p = when {
            biggest >= 2048 -> Praise(System.nanoTime(), "İNANILMAZ!", "$biggest taşı!", theme.accent, 6)
            biggest >= 512 && newBig -> Praise(System.nanoTime(), "MUHTEŞEM!", "$biggest taşı yaptın!", theme.accent, 4)
            biggest >= 128 && newBig -> Praise(System.nanoTime(), "HARİKA!", "$biggest taşı yaptın!", theme.accent, 3)
            merges >= 4 -> Praise(System.nanoTime(), "HARİKA!", "$merges birleşme birden!", theme.accent, 3)
            merges == 3 -> Praise(System.nanoTime(), "SÜPER!", "3 birleşme birden!", theme.accent, 2)
            else -> null
        }
        if (p != null) {
            praise = p
            Stats.inc(context, "big_moves"); Quests.add(context, QuestKind.BIG_MOVE, 1)
        }
    }

    // Tahta boyutu ekrana göre: küçük telefonda taşmaz, büyük ekranda devasa olmaz
    val config = LocalConfiguration.current
    // Yatay ekran / tablette tahta solda büyük durur, kontroller sağda
    val landscape = config.screenWidthDp > config.screenHeightDp
    val boardSide = (if (landscape) minOf(config.screenHeightDp - 110, (config.screenWidthDp * 0.55f).toInt(), 620)
                     else minOf(config.screenWidthDp - 32, config.screenHeightDp - 300, if (config.screenWidthDp >= 600) 560 else 440)).coerceAtLeast(240).dp
    val n = state.size
    val tileSize = (boardSide - 16.dp) / n - 8.dp
    val density = LocalDensity.current
    val tileFont = with(density) { (tileSize * 0.34f).toSp() }
    val tileFontSmall = with(density) { (tileSize * 0.27f).toSp() }

    val boardBgColor by animateColorAsState(
        targetValue = when {
            maxTile >= 2048 -> Color(0xFF000000)
            maxTile >= 1024 -> Color(0xFF311B92)
            maxTile >= 512 -> Color(0xFF4A148C)
            maxTile >= 256 -> Color(0xFF880E4F)
            maxTile >= 128 -> Color(0xFFB71C1C)
            maxTile >= 64 -> Color(0xFFE65100)
            else -> Color(0xFF2B2B3A)
        }, animationSpec = tween(700), label = "boardTheme"
    )

    // Uygulamanın geri kalanıyla uyumlu: her zaman koyu tema
    val screenBgColor = Color(0xFF050505)
    val textColor = Color.White

    // YENİ: 2048 ÖDÜL ANİMASYONU
    val rewardScale = remember { Animatable(1f) }
    var rewardFlash by remember { mutableStateOf(false) }

    LaunchedEffect(state.rewardTrigger) {
        if (state.rewardTrigger > 0) {
            Stats.setFlag(context, "made_2048") // "2048!" başarımı
            coinsVm?.addCoins(50)
            rewardFlash = true
            rewardScale.animateTo(1.3f, tween(150))
            rewardScale.animateTo(1f, tween(150))
            rewardFlash = false
        }
    }

    // Oyun bitince skora göre coin (her 100 puan = 1 coin); devam edilip tekrar bitince sadece yeni puanlar sayılır
    LaunchedEffect(state.isGameOver, state.coinsPaidForScore) {
        if (state.isGameOver && state.score > state.coinsPaidForScore) {
            Stats.recordGameOver(context, GameIds.G2048, state.score, state.score - state.coinsPaidForScore, isNewGame = state.continuesUsed == 0)
            coinsVm?.let { Achievements.evaluate(context, it) }
            coinsVm?.addCoins((state.score - state.coinsPaidForScore) / 100)
            vm.markCoinsPaid()
        }
    }
    val coins by (coinsVm?.coins ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0) }).collectAsState()
    val continuePrice = continueCost(state.continuesUsed)
    var undoHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(undoHint) { if (undoHint != null) { kotlinx.coroutines.delay(2000); undoHint = null } }

    val hammerColor by animateColorAsState(if (rewardFlash) Color(0xFF00E676) else if (state.activePower == PowerMode.HAMMER) Color(0xFFFFB300) else Color(0xFF2E2E3A), tween(100))
    val dynColor by animateColorAsState(if (rewardFlash) Color(0xFF00E676) else if (state.activePower == PowerMode.DYNAMITE) Color.Red else Color(0xFF2E2E3A), tween(100))

    Box(Modifier.fillMaxSize()) {
    ThemedBackground(theme, bgStyle)
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("2048 PRO", fontWeight = FontWeight.Black, color = textColor, fontSize = 24.sp) },
                navigationIcon = { IconButton(onClick = onBack) { Text("⬅", fontSize = 28.sp, color = textColor) } },
                actions = {
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 16.dp)) {
                        AnimatedCounter(value = state.score, color = textColor, fontSize = 16.sp, prefix = "SKOR: ")
                        Text("EN İYİ: ${state.bestScore}", fontSize = 12.sp, color = textColor.copy(alpha=0.7f))
                    }
                    // Geri al: son hamleyi coin'le geri alır (30, 60, 90... her kullanımda fiyat artar)
                    val undoPrice = 30 * (state.undosUsed + 1)
                    IconButton(onClick = {
                        undoHint = when {
                            !state.canUndo -> "Geri alınacak hamle yok"
                            coinsVm?.spendCoins(undoPrice) == true -> { vm.undo(); Sfx.play(Sfx.Sound.CLICK); "Hamle geri alındı (-$undoPrice 🪙)" }
                            else -> "Geri almak için $undoPrice coin lazım"
                        }
                    }) { Text("↶", fontSize = 26.sp, fontWeight = FontWeight.Black, color = if (state.canUndo) textColor else textColor.copy(alpha = 0.35f)) }
                    IconButton(onClick = { isPaused = true }) { Text("||", fontSize = 24.sp, fontWeight = FontWeight.Black, color = textColor) }
                }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            val controls: @Composable () -> Unit = {

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(onClick = { vm.toggleHammer() }, colors = ButtonDefaults.buttonColors(containerColor = hammerColor), modifier = Modifier.scale(rewardScale.value), shape = RoundedCornerShape(12.dp)) {
                        Text("🔨 ÇEKİÇ (${state.hammerCount})", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Button(onClick = { vm.toggleDynamite() }, colors = ButtonDefaults.buttonColors(containerColor = dynColor), modifier = Modifier.scale(rewardScale.value), shape = RoundedCornerShape(12.dp)) {
                        Text("💣 DİNAMİT (${state.dynamiteCount})", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                Spacer(Modifier.height(10.dp))
                // Tahta boyutu: 4x4 klasik, 5x5 ve 6x6 daha uzun oyunlar
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 5, 6).forEach { size ->
                        val sel = size == state.size
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(if (sel) theme.accent else Color.Black.copy(alpha = 0.3f))
                                .clickable { if (!sel) { if (state.score > 0 && !state.isGameOver) askSize = size else changeSize(size) } }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) { Text("${size}x$size", color = if (sel) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                ThemeChip(theme, if (stageWon) "Bölüm $stage ✔" else "Bölüm $stage · Hedef: $tileTarget taşı")

                undoHint?.let { Spacer(Modifier.height(8.dp)); Text(it, color = textColor.copy(alpha = 0.9f), fontWeight = FontWeight.Bold, fontSize = 14.sp) }

                if (state.activePower != PowerMode.NONE) {
                    Spacer(Modifier.height(8.dp)); Text(if (state.activePower == PowerMode.HAMMER) "Nokta atışı için bir taşa dokun!" else "Alan hasarı için bir taşa dokun!", color = if (state.activePower == PowerMode.HAMMER) Color(0xFFF57F17) else Color.Red, fontWeight = FontWeight.Bold)
                }

            }
            val boardView: @Composable () -> Unit = {
                val cellStep = tileSize + 8.dp
                val swipeThreshold = with(density) { 28.dp.toPx() }
                Box(
                    modifier = Modifier.padding(16.dp).themedBoard(theme, boardStyle, 16.dp).padding(8.dp)
                        .size(cellStep * n)
                        .pointerInput(Unit) {
                            // Bir kaydırma = tek hamle (parmak eşiği geçince tetiklenir, bırakana kadar tekrar etmez)
                            var acc = Offset.Zero; var fired = false
                            detectDragGestures(
                                onDragStart = { acc = Offset.Zero; fired = false },
                                onDrag = { change, d ->
                                    change.consume()
                                    if (fired || isPaused) return@detectDragGestures
                                    acc += d
                                    if (acc.getDistance() > swipeThreshold) {
                                        fired = true
                                        if (abs(acc.x) > abs(acc.y)) vm.move(if (acc.x > 0) 1 else -1, 0)
                                        else vm.move(0, if (acc.y > 0) 1 else -1)
                                    }
                                }
                            )
                        }
                ) {
                    // Boş hücreler (patlayan hücreler beyaz parlar)
                    for (i in 0 until n * n) {
                        val flash by animateColorAsState(if (i in state.explodedCells) Color.White else emptyCellColor(boardStyle), tween(150), label = "cell")
                        Box(Modifier.offset(cellStep * (i % n), cellStep * (i / n)).padding(4.dp).size(tileSize).clip(RoundedCornerShape(8.dp)).background(flash))
                    }
                    // Taşlar: önce birleşmede yutulan "hayaletler" (altta), sonra gerçek taşlar.
                    // Hepsi tek döngüde ve kimlikle çizilir ki bir taş hayalete dönüşünce kayma animasyonu kesilmesin.
                    val render = state.ghosts.map { Triple(it.id, it.index, it.value) } +
                        state.grid.indices.filter { state.ids[it] != 0 }.map { Triple(state.ids[it], it, state.grid[it]) }
                    render.forEach { (id, index, value) ->
                        key(id) {
                            Tile2048(
                                index = index, n = n, value = value, cellStep = cellStep, tileSize = tileSize, maxTile = maxTile, theme = theme,
                                font = if (value > 1000) tileFontSmall else tileFont,
                                bumpKey = if (id in state.mergedIds) state.moveCount else -1,
                                power = state.activePower,
                                clickable = state.activePower != PowerMode.NONE && !isPaused,
                                onClick = { vm.usePowerOn(index) }
                            )
                        }
                    }
                }

            }
            if (landscape) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    boardView()
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 360.dp)) {
                        controls()
                        Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = startNewGame, colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.35f))) { Text("YENİ OYUN", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                    }
                }
            } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                controls()
                Spacer(modifier = Modifier.height(24.dp))
                boardView()
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = startNewGame, colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.35f))) { Text("YENİ OYUN", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }

            GameOverOverlay(
                visible = state.isGameOver,
                title = "Hamle kalmadı!",
                score = state.score,
                bestScore = state.bestScore,
                accent = theme.accent,
                extra = if (stageWon) "✔ Bölüm $stage geçildi! ${theme.emoji} ${theme.name} seninle kalıyor."
                        else "Bölüm $stage geçilemedi (hedef $tileTarget taşı). Yeni oyunda renk değişecek.",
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

            if (showHelp) HowToPlayDialog(HowToPlayTexts.game2048) { showHelp = false }

            askSize?.let { size ->
                AlertDialog(
                    onDismissRequest = { askSize = null },
                    title = { Text("${size}x$size tahtaya geç?") },
                    text = { Text("Mevcut oyun biter ve ${size}x$size tahtada yeni oyun başlar. Her boyutun rekoru ayrı tutulur.") },
                    confirmButton = { TextButton(onClick = { changeSize(size); askSize = null }) { Text("Geç") } },
                    dismissButton = { TextButton(onClick = { askSize = null }) { Text("Vazgeç") } }
                )
            }
        }
    }
    PraiseOverlay(praise, theme, fxStyle) { praise = null }
    }
}

/** Tek bir 2048 taşı: yeni konumuna kayar, ilk çıkışta "pop" yapar, birleşince zıplar. */
@Composable
private fun Tile2048(
    index: Int, n: Int, value: Int, cellStep: Dp, tileSize: Dp, maxTile: Int, theme: ColorTheme, font: TextUnit,
    bumpKey: Int, power: PowerMode, clickable: Boolean, onClick: () -> Unit
) {
    val x by animateDpAsState(cellStep * (index % n), tween(110, easing = FastOutSlowInEasing), label = "tileX")
    val y by animateDpAsState(cellStep * (index / n), tween(110, easing = FastOutSlowInEasing), label = "tileY")
    val scale = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(80); scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 700f)) }
    LaunchedEffect(bumpKey) {
        if (bumpKey > 0) {
            delay(100)
            scale.animateTo(1.2f, tween(70))
            scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f))
        }
    }
    Box(
        modifier = Modifier.offset(x, y).padding(4.dp).size(tileSize)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(RoundedCornerShape(8.dp))
            .background(themedTileColor(value, theme))
            .clickable(enabled = clickable, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val bg = themedTileColor(value, theme)
        Text(value.toString(), fontSize = font, fontWeight = FontWeight.Black, color = if (bg.luminance() > 0.6f) Color(0xFF3A2A35) else Color.White)
        if (power == PowerMode.HAMMER) Box(Modifier.fillMaxSize().border(2.dp, Color(0xFFFFB300), RoundedCornerShape(8.dp)).background(Color(0xFFFFB300).copy(alpha = 0.3f)))
        else if (power == PowerMode.DYNAMITE) Box(Modifier.fillMaxSize().border(3.dp, Color.Red, RoundedCornerShape(8.dp)).background(Color.Red.copy(alpha = 0.4f)))
    }
}

fun getTileColor(value: Int, maxTile: Int): Color {
    val isDarkTheme = true // tüm uygulama koyu temada
    return when (value) {
        0 -> if (isDarkTheme) Color(0x33FFFFFF) else Color(0x55CDC1B4); 2 -> if (isDarkTheme) Color(0xFF455A64) else Color(0xFFEEE4DA); 4 -> if (isDarkTheme) Color(0xFF546E7A) else Color(0xFFEDE0C8)
        8 -> if (isDarkTheme) Color(0xFFF57C00) else Color(0xFFF2B179); 16 -> Color(0xFFF59563); 32 -> Color(0xFFF67C5F); 64 -> Color(0xFFF65E3B)
        128 -> Color(0xFFEDCF72); 256 -> Color(0xFFEDCC61); 512 -> Color(0xFFEDC850); 1024 -> Color(0xFFEDC53F); 2048 -> Color(0xFFEDC22E); else -> Color(0xFF3C3A32)
    }
}

fun getTileTextColor(value: Int, maxTile: Int): Color {
    val isDarkTheme = true
    return if (value <= 4 && !isDarkTheme) Color(0xFF776E65) else Color.White
}
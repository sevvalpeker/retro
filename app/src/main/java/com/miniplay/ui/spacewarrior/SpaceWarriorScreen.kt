package com.miniplay.ui.spacewarrior

import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import java.util.concurrent.ConcurrentLinkedQueue
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.miniplay.audio.Sfx
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.continueCost
import com.miniplay.data.Achievements
import com.miniplay.data.GameIds
import com.miniplay.data.Stats
import com.miniplay.ui.GameOverOverlay
import com.miniplay.ui.GamePauseOverlay
import com.miniplay.ui.HowToPlayDialog
import com.miniplay.ui.HowToPlayTexts
import com.miniplay.ui.rememberHowToPlayState

private val SpaceAccent = Color(0xFF00E5FF)

@Composable
fun SpaceWarriorScreen(coinsVm: CoinsViewModel? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    // Space Warrior dikey tasarlandı: oyun açıkken ekran dikeyde kalır (tablette de)
    DisposableEffect(Unit) {
        val act = context as? android.app.Activity
        act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        onDispose { act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    val prefs = context.getSharedPreferences("SpaceWarriorProSave", Context.MODE_PRIVATE)
    val hasSave = prefs.getBoolean("has_saved_game", false)
    val checkpoint = prefs.getInt("checkpoint", 1)   // her 25 seviyede bir kayıt noktası

    var screenState by remember { mutableStateOf(if (hasSave || checkpoint > 1) "MENU" else "PLAY") }
    var isResume by remember { mutableStateOf(false) }

    if (screenState == "MENU") {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0C10)), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp)) {
                Text("⬅", fontSize = 28.sp, color = Color.White)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SPACE WARRIOR", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(8.dp))
                Text(if (hasSave) "Kaldığın yerden devam edebilirsin." else "Kayıt noktandan devam edebilirsin.", color = Color.Gray, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(40.dp))

                if (hasSave) {
                    Button(
                        onClick = { isResume = true; screenState = "PLAY" },
                        modifier = Modifier.fillMaxWidth(0.7f).height(55.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2962FF))
                    ) {
                        Text("🚀 DEVAM ET", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (checkpoint > 1) {
                    Button(
                        onClick = {
                            prefs.edit().putBoolean("has_saved_game", false).putInt("start_level", checkpoint).apply()
                            isResume = false
                            screenState = "PLAY"
                        },
                        modifier = Modifier.fillMaxWidth(0.7f).height(55.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BFA5))
                    ) {
                        Text("📍 SEVİYE $checkpoint'DEN BAŞLA", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                OutlinedButton(
                    onClick = {
                        prefs.edit().putBoolean("has_saved_game", false).apply()
                        isResume = false
                        screenState = "PLAY"
                    },
                    modifier = Modifier.fillMaxWidth(0.7f).height(55.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("YENİ OYUN (SEVİYE 1)")
                }
            }
        }
    } else {
        // OYUN DURUMU (PLAY)
        var isPaused by remember { mutableStateOf(false) }
        var restartTrigger by remember { mutableStateOf(0) }
        var showHelp by rememberHowToPlayState("spacewarrior")

        // Oyun sonu durumu (null = oyun sürüyor)
        var gameOverScore by remember { mutableStateOf<Int?>(null) }
        var continuesUsed by remember { mutableIntStateOf(0) }
        var coinsPaidForScore by remember { mutableIntStateOf(0) }
        var bestScore by remember { mutableIntStateOf(prefs.getLong("bestScore", 0L).toInt()) }
        var surfaceView by remember { mutableStateOf<GameSurfaceView?>(null) }
        val coins by (coinsVm?.coins ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0) }).collectAsState()
        val continuePrice = continueCost(continuesUsed)

        // Hikâye: bölüm kartı (oyunu durdurur), kısa duyuru, zafer
        var storyCard by remember { mutableStateOf<SwEvent.Story?>(null) }
        var banner by remember { mutableStateOf<String?>(null) }
        var victoryScore by remember { mutableStateOf<Int?>(null) }
        var showVictoryStory by remember { mutableStateOf(false) }
        LaunchedEffect(banner) { if (banner != null) { kotlinx.coroutines.delay(2600); banner = null } }

        // Zafer: coin (puan + 300 bonus), başarım, rekor
        LaunchedEffect(victoryScore) {
            val score = victoryScore ?: return@LaunchedEffect
            showVictoryStory = true
            Stats.recordGameOver(context, GameIds.SPACE, score, newPoints = score - coinsPaidForScore, isNewGame = continuesUsed == 0)
            Stats.setFlag(context, "sw_victory")
            coinsVm?.addCoins((score - coinsPaidForScore).coerceAtLeast(0) / 20 + 300)
            coinsPaidForScore = score
            coinsVm?.let { Achievements.evaluate(context, it) }
            if (score > bestScore) { bestScore = score; prefs.edit().putLong("bestScore", score.toLong()).apply() }
        }

        // Oyun bitince coin ver (devamdan sonra tekrar bitince sadece yeni puanlar) ve rekoru kaydet
        LaunchedEffect(gameOverScore) {
            val score = gameOverScore ?: return@LaunchedEffect
            Stats.recordGameOver(context, GameIds.SPACE, score, newPoints = score - coinsPaidForScore, isNewGame = continuesUsed == 0)
            coinsVm?.let { Achievements.evaluate(context, it) }
            if (score > coinsPaidForScore) { coinsVm?.addCoins((score - coinsPaidForScore) / 20); coinsPaidForScore = score }
            if (score > bestScore) { bestScore = score; prefs.edit().putLong("bestScore", score.toLong()).apply() }
        }

        // Geri tuşu oyundan atmak yerine duraklatma menüsünü açar
        BackHandler(enabled = !isPaused && gameOverScore == null && victoryScore == null && storyCard == null) { isPaused = true }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    GameSurfaceView(
                        ctx, isResume,
                        onGameOverScore = { finalScore -> gameOverScore = finalScore },
                        // Uygulama arka plana atılınca oyun duraklatılmış olarak geri gelsin
                        onSurfaceLost = { isPaused = true },
                        onEvent = { ev ->
                            when (ev) {
                                is SwEvent.Story -> storyCard = ev
                                is SwEvent.Banner -> banner = ev.text
                                is SwEvent.Victory -> victoryScore = ev.score
                            }
                        }
                    ).also { surfaceView = it }
                },
                update = { view ->
                    view.setPausedState(isPaused || showHelp || storyCard != null)
                    if (view.currentRestartTrigger != restartTrigger) {
                        view.triggerRestart()
                        view.currentRestartTrigger = restartTrigger
                    }
                }
            )

            // SAĞ ÜSTTEKİ DURAKLATMA (PAUSE) BUTONU
            // Kısa duyuru şeridi (boss uyarısı, bölüm tamamlandı...)
            StoryBanner(banner, Modifier.align(Alignment.TopCenter))

            if (gameOverScore == null && victoryScore == null && storyCard == null) {
                IconButton(
                    onClick = { isPaused = true },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)
                ) {
                    Text("||", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                }
            }

            val restart: () -> Unit = {
                isPaused = false; gameOverScore = null; continuesUsed = 0; coinsPaidForScore = 0
                storyCard = null; banner = null; victoryScore = null; showVictoryStory = false
                // Kayıt noktası varsa menüye dön ki oyuncu nereden başlayacağını seçsin
                if (prefs.getInt("checkpoint", 1) > 1) screenState = "MENU" else restartTrigger++
            }

            // Bölüm hikâye kartı
            storyCard?.let { card ->
                StoryCard(
                    kicker = if (card.total > 0) "SEVİYE ${card.chapterNo}  ·  EN İYİ ${card.total}" else "SEVİYE ${card.chapterNo}",
                    title = card.title,
                    prologue = card.prologue,
                    text = card.text,
                    button = if (card.prologue != null) "🚀  Göreve başla" else "▶  Savaşa devam",
                    onContinue = { storyCard = null }
                )
            }

            // Zafer: önce hikâye kartı, sonra skor ekranı
            if (showVictoryStory) {
                StoryCard(
                    kicker = "ZAFER", title = "Kraal düştü!", prologue = null, text = SpaceStory.VICTORY,
                    button = "🏆  Sonuçları gör", onContinue = { showVictoryStory = false }
                )
            }
            GameOverOverlay(
                visible = victoryScore != null && !showVictoryStory,
                title = "Galaksi kurtarıldı! 🏆",
                score = victoryScore ?: 0,
                bestScore = bestScore,
                accent = Color(0xFFFFD54F),
                continuePrice = null,
                coins = coins,
                onContinue = {},
                onRestart = restart,
                onHome = onBack
            )

            GameOverOverlay(
                visible = gameOverScore != null,
                title = "Gemin düştü! · Seviye ${prefs.getInt("last_level", 1)}",
                score = gameOverScore ?: 0,
                bestScore = bestScore,
                accent = SpaceAccent,
                continuePrice = continuePrice,
                coins = coins,
                onContinue = {
                    if (coinsVm?.spendCoins(continuePrice) == true) {
                        Sfx.play(Sfx.Sound.POWER_UP)
                        surfaceView?.revive()
                        continuesUsed++
                        gameOverScore = null
                    }
                },
                onRestart = restart,
                onHome = onBack
            )

            if (isPaused) {
                GamePauseOverlay(
                    accent = SpaceAccent,
                    onResume = { isPaused = false },
                    onRestart = restart,
                    onHelp = { showHelp = true },
                    onHome = onBack
                )
            }

            if (showHelp) HowToPlayDialog(HowToPlayTexts.spaceWarrior) { showHelp = false }
        }
    }
}

class GameSurfaceView(
    context: Context,
    private val isResume: Boolean,
    private val onGameOverScore: (Int) -> Unit = {},
    private val onSurfaceLost: () -> Unit = {},
    private val onEvent: (SwEvent) -> Unit = {}
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var thread: Thread? = null
    @Volatile private var isRunning = false
    @Volatile private var engine: GameEngine? = null

    // Dokunmalar ana iş parçacığında gelir; oyun ise kendi iş parçacığında çalışır.
    // Aynı listelere iki taraftan aynı anda dokunulup çökmesin diye dokunmalar kuyruğa alınır
    // ve oyun döngüsünde işlenir.
    private val touchQueue = ConcurrentLinkedQueue<MotionEvent>()
    // Arayüzden gelen komutlar (ör. coin ile canlanma) da oyun iş parçacığında çalıştırılır
    private val actions = ConcurrentLinkedQueue<(GameEngine) -> Unit>()

    fun revive() { actions.add { it.revive() } }

    // DURAKLATMA MANTIĞI BURADAN YÖNETİLİYOR
    @Volatile private var isPaused = false
    var currentRestartTrigger = 0

    fun setPausedState(paused: Boolean) { isPaused = paused }

    // Oyun her ekranda 1080 birim genişliğinde "sanal" bir alanda çalışır ve çizim ekrana ölçeklenir.
    // Böylece tüm boyutlar/konumlar her telefonda aynı oranda görünür.
    private val virtualWidth = 1080f
    @Volatile private var scale = 1f

    private fun newEngine(resume: Boolean): GameEngine {
        val w = if (width > 0) width else holder.surfaceFrame.width()
        val h = if (height > 0) height else holder.surfaceFrame.height()
        scale = w / virtualWidth
        val statusBarPx = ViewCompat.getRootWindowInsets(this)
            ?.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())?.top ?: 0
        return GameEngine(context, virtualWidth, h / scale, resume, onGameOverScore, hudTop = statusBarPx / scale, onEvent = onEvent)
    }

    fun triggerRestart() {
        engine?.saveState()
        engine = newEngine(false)
    }

    init { holder.addCallback(this) }

    override fun surfaceCreated(holder: SurfaceHolder) {
        // Uygulama arka plandan dönünce yüzey yeniden oluşur; mevcut oyunu koru, sıfırdan başlatma
        if (engine == null) engine = newEngine(isResume)
        isRunning = true
        thread = Thread(this).apply { start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isRunning = false
        engine?.saveState()
        try { thread?.join() } catch (e: Exception) {}
        onSurfaceLost()
    }

    override fun run() {
        var lastTime = System.currentTimeMillis()
        while (isRunning) {
            val now = System.currentTimeMillis()
            // Takılma/duraklatma sonrası dev bir zaman sıçraması olmasın (en fazla 50 ms)
            val deltaTime = minOf((now - lastTime) / 1000f, 0.05f)
            lastTime = now

            // Bekleyen komutları ve dokunmaları oyun iş parçacığında işle
            while (true) {
                val action = actions.poll() ?: break
                engine?.let(action)
            }
            while (true) {
                val e = touchQueue.poll() ?: break
                if (!isPaused) engine?.onTouchEvent(e)
                e.recycle()
            }

            // EĞER OYUN DURAKLATILMADIYSA MOTORU GÜNCELLE
            if (!isPaused) {
                engine?.update(deltaTime)
            }

            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    canvas.save()
                    canvas.scale(scale, scale)
                    engine?.draw(canvas)
                    canvas.restore()
                }
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }

            val sleepTime = GameConstants.FRAME_TIME_MS - (System.currentTimeMillis() - now)
            if (sleepTime > 0) Thread.sleep(sleepTime)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isPaused) {
            // Dokunma koordinatlarını sanal alana çevir
            val e = MotionEvent.obtain(event)
            e.setLocation(event.x / scale, event.y / scale)
            touchQueue.add(e) // oyun döngüsü işleyip geri dönüştürür
        }
        return true
    }
}

// ============================================================================
// HİKÂYE ARAYÜZÜ
// ============================================================================

/** Bölüm başı / zafer hikâye kartı: yavaşça belirir, metin okunduktan sonra butonla devam edilir. */
@Composable
private fun StoryCard(kicker: String, title: String, prologue: String?, text: String, button: String, onContinue: () -> Unit) {
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(450)) }
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f * appear.value))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 60f }
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF14183A), Color(0xFF0B0D22))),
                    RoundedCornerShape(22.dp)
                )
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(kicker, color = SpaceAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.height(6.dp))
            Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            if (prologue != null) {
                Text(prologue, color = Color(0xFFB0BEC5), fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
                Spacer(Modifier.height(16.dp))
            }
            Text(text, color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SpaceAccent, contentColor = Color.Black)
            ) { Text(button, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    }
}

/** Ekranın üstünde kısa süre görünen duyuru şeridi. */
@Composable
private fun StoryBanner(text: String?, modifier: Modifier) {
    var last by remember { mutableStateOf("") }
    if (text != null) last = text
    androidx.compose.animation.AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut()
    ) {
        val warn = last.startsWith("⚠") || last.contains("ÖFKE") || last.contains("SON AŞAMA")
        Box(
            Modifier.statusBarsPadding().padding(top = 96.dp)
                .background(if (warn) Color(0xE6B71C1C) else Color(0xE61B5E20), RoundedCornerShape(50))
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) { Text(last, color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp) }
    }
}

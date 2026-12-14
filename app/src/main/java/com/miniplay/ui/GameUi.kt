package com.miniplay.ui

import android.content.Context
import com.miniplay.ui.theme.Pastel
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

/*
 * Üç oyunun ortak arayüz parçaları: duraklatma menüsü, oyun sonu ekranı, "Nasıl oynanır?" penceresi.
 * Böylece tüm oyunlar aynı görünür ve tek yerden değiştirilir.
 */

private val PanelColor = Color.White
private val CoinGold = Color(0xFFFFD54F)

/** Arkadaki oyunu karartan ve dokunmaları engelleyen tam ekran katman. */
@Composable
private fun Scrim(visibleAlpha: Float = 1f, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(visibleAlpha)
            .background(Pastel.ink.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    // Açılırken hafif yaylanarak büyür
    val appear = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer { scaleX = appear.value; scaleY = appear.value }
            .padding(28.dp)
            .widthIn(max = 380.dp)
            .background(PanelColor, RoundedCornerShape(20.dp))
            .padding(24.dp),
        content = content
    )
}

@Composable
private fun PrimaryButton(text: String, color: Color, onClick: () -> Unit) {
    com.miniplay.ui.theme.ChunkyButton(text, onClick, Modifier.fillMaxWidth(), color = color,
        edge = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.28f), height = 50.dp, fontSize = 16)
}

@Composable
private fun SecondaryButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text(text, color = Pastel.inkSoft, fontSize = 15.sp)
    }
}

/** Duraklatma menüsü. */
@Composable
fun GamePauseOverlay(
    accent: Color,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onHelp: () -> Unit,
    onHome: () -> Unit
) {
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(160)) }
    Scrim(visibleAlpha = fade.value) {
        Panel {
            Text("Duraklatıldı", color = Pastel.ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(24.dp))
            PrimaryButton("▶  Devam et", accent, onResume)
            Spacer(Modifier.height(10.dp))
            SecondaryButton("🔄  Yeni oyun", onRestart)
            SecondaryButton("❓  Nasıl oynanır?", onHelp)
            SecondaryButton("🏠  Ana menü", onHome)
        }
    }
}

/**
 * Oyun sonu ekranı. [continuePrice] null ise "coin ile devam" butonu gösterilmez.
 * Yavaşça belirir ki oyuncu son hamlesini görebilsin.
 */
@Composable
fun GameOverOverlay(
    visible: Boolean,
    title: String,
    score: Int,
    bestScore: Int?,
    accent: Color,
    continuePrice: Int?,
    coins: Int,
    onContinue: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit,
    extra: String? = null
) {
    val fade by animateFloatAsState(if (visible) 1f else 0f, tween(600), label = "gameOverFade")
    if (fade <= 0f) return
    val context = LocalContext.current
    val isRecord = bestScore != null && score > 0 && score >= bestScore
    // Yıldızlar: rekor = 3, rekorun %70'i = 2, puan aldıysan 1
    val stars = when {
        score <= 0 -> 0
        isRecord -> 3
        bestScore != null && score >= bestScore * 0.7f -> 2
        else -> 1
    }
    val quests = remember(visible) { com.miniplay.data.Quests.today(context) }

    Scrim(visibleAlpha = fade) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 24.dp)
        ) {
            // --- Yıldızlar ---
            Row(verticalAlignment = Alignment.Bottom) {
                for (k in 0..2) GameOverStar(filled = k < stars, big = k == 1, delayMs = 250 + k * 220, show = visible)
            }
            // --- Kurdele başlık ---
            Ribbon(if (isRecord) "Yeni rekor!" else title, if (isRecord) title else "Skor: $score")
            Spacer(Modifier.height(4.dp))
            Panel {
                Text("SKOR", color = Pastel.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                AnimatedCounter(value = if (visible) score else 0, color = accent, fontSize = 44.sp, fontWeight = FontWeight.Black)
                if (bestScore != null) {
                    Text(
                        if (isRecord) "🏆 Rekorunu kırdın!" else "En iyi: $bestScore",
                        color = if (isRecord) CoinGold else Pastel.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                }
                if (extra != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(extra, color = Pastel.ink.copy(alpha = 0.85f), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp)
                }
                // --- Günlük görevler (ekran görüntüsündeki "Daily Goals") ---
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().background(Pastel.chip, RoundedCornerShape(18.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Günlük Görevler", color = Pastel.ink, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quests.forEach { q ->
                            Column(
                                Modifier.weight(1f).background(Color.White, RoundedCornerShape(14.dp)).padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(if (q.done) "✅" else q.quest.kind.emoji, fontSize = 22.sp)
                                Text("${q.progress.coerceAtMost(q.quest.target)}/${q.quest.target}", color = Pastel.ink, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                Text(q.quest.title, color = Pastel.muted, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 10.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (continuePrice != null) {
                    CoinContinueButton(price = continuePrice, coins = coins, onContinue = onContinue)
                    Spacer(Modifier.height(10.dp))
                }
                PrimaryButton("🔄  Yeniden başla", if (continuePrice != null) Color(0xFF69F0AE) else accent, onRestart)
                SecondaryButton("🏠  Ana menü", onHome)
            }
        }
    }
}

/** Oyun sonu yıldızı: sırayla büyüyerek "pop" yapar; dolu yıldız altın, boş yıldız soluk. */
@Composable
private fun GameOverStar(filled: Boolean, big: Boolean, delayMs: Int, show: Boolean) {
    val s = remember { Animatable(0f) }
    LaunchedEffect(show) {
        if (!show) { s.snapTo(0f); return@LaunchedEffect }
        kotlinx.coroutines.delay(delayMs.toLong())
        if (filled) com.miniplay.audio.Sfx.play(com.miniplay.audio.Sfx.Sound.POWER_UP)
        s.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 300f))
    }
    val size = if (big) 92.dp else 70.dp
    androidx.compose.foundation.Canvas(
        Modifier.padding(horizontal = 2.dp).size(size).offset(y = if (big) 0.dp else 10.dp)
            .graphicsLayer { scaleX = s.value; scaleY = s.value; rotationZ = (1f - s.value) * -90f }
    ) {
        val c = androidx.compose.ui.geometry.Offset(this.size.width / 2, this.size.height / 2)
        val r = this.size.minDimension / 2
        if (filled) {
            drawStar(c + androidx.compose.ui.geometry.Offset(0f, r * 0.08f), r, Color(0xFFE09A00))
            drawStar(c, r, Color(0xFFFFC928))
            drawStar(c - androidx.compose.ui.geometry.Offset(r * 0.08f, r * 0.12f), r * 0.45f, Color(0xFFFFF1A8).copy(alpha = 0.8f))
        } else {
            drawStar(c, r, Color.White.copy(alpha = 0.35f))
        }
    }
}

/** Mavi kurdele başlık ("Great job!" tarzı). */
@Composable
private fun Ribbon(title: String, subtitle: String) {
    Box(Modifier.padding(horizontal = 24.dp).widthIn(max = 380.dp).fillMaxWidth().height(86.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val tail = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h * 0.3f); lineTo(w * 0.14f, h * 0.3f); lineTo(w * 0.14f, h * 0.95f); lineTo(0f, h * 0.95f); lineTo(w * 0.05f, h * 0.62f); close()
                moveTo(w, h * 0.3f); lineTo(w * 0.86f, h * 0.3f); lineTo(w * 0.86f, h * 0.95f); lineTo(w, h * 0.95f); lineTo(w * 0.95f, h * 0.62f); close()
            }
            drawPath(tail, Pastel.primaryDark)
            drawRoundRect(Pastel.primaryDark, androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.12f), androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.74f), androidx.compose.ui.geometry.CornerRadius(18f))
            drawRoundRect(Pastel.primary, androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.06f), androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.7f), androidx.compose.ui.geometry.CornerRadius(18f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.offset(y = (-4).dp)) {
            Text(title, style = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black,
                shadow = androidx.compose.ui.graphics.Shadow(Pastel.primaryDark, androidx.compose.ui.geometry.Offset(0f, 3f), 2f)), maxLines = 1)
            Text(subtitle, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Oyun sonu ekranındaki "coin ile devam et" butonu. */
@Composable
fun CoinContinueButton(price: Int, coins: Int, onContinue: () -> Unit) {
    val affordable = coins >= price
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Button(
            onClick = onContinue,
            enabled = affordable,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CoinGold,
                contentColor = Color.Black,
                disabledContainerColor = Pastel.chip,
                disabledContentColor = Pastel.muted
            )
        ) {
            Text("🪙 $price coin ile devam et", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (affordable) "Bakiyen: $coins coin" else "Yetersiz coin (bakiyen: $coins)",
            color = Pastel.muted, fontSize = 12.sp
        )
    }
}

// ---------------------------------------------------------------------------
// NASIL OYNANIR?
// ---------------------------------------------------------------------------

data class HowToPlay(val title: String, val steps: List<String>)

object HowToPlayTexts {
    val spaceWarrior = HowToPlay(
        "Space Warrior",
        listOf(
            "📖  10 sektör, 1000 seviye! İlk 3 seviye ısınma, sonra düşmanlar hızlanır ve filolar halinde gelir. Her seviyenin kendi kuralı var; her 5 seviyede bir boss. 1000. seviyede Tiran Kraal seni bekliyor.",
            "🚀  Gemiyi parmağınla sürükle, otomatik ateş eder. Düşman mermilerinden (parlak küreler) kaç.",
            "🛡️  Arkandaki kalkanı koru: öldüremediğin her düşman ona çarpar (ağır ve elit gemiler daha çok vurur). Kalkan biterse oyun biter. 🔧 kapsülü kalkanı onarır.",
            "⏩ 💥 🔱  Yolda süreli güçler topla: Hızlı atış, Sert atış (x2.5 hasar), Çoklu atış. 8 saniye sürer.",
            "▲ 🛡 ❤  Silah yükseltmesi, kalkan ve can kapsülleri de düşer.",
            "🪞 ✖3  İkiz Gemi: ekranın simetriğinde seninle birlikte ateş eden klon. ✖3 Güç: üçlü ateş (sadece zorlu bölümlerde düşer).",
            "💣 🔆 ⏱  Sağdaki butonlar: bomba, mega lazer ve zaman dondurma.",
            "🪙  Her 20 puan = 1 coin; ileri seviyelerde seviye bonusu da büyür."
        )
    )
    val blockBlaster = HowToPlay(
        "Block Blaster",
        listOf(
            "🧱  Alttaki blokları tahtaya sürükle.",
            "✨  Bir satırı ya da sütunu doldurunca silinir; art arda silersen kombo yaparsın.",
            "🚫  Hiçbir blok sığmazsa oyun biter.",
            "🧨 🌊 ⚡  Güç butonuna bas, sonra hedef hücreye dokun: C4 3x3 alanı, Tsunami satırı, Yıldırım sütunu siler.",
            "🎨  Her oyunda rastgele bir renk teması gelir. Bölüm hedef puanına ulaşırsan o renk seninle kalır, ulaşamazsan değişir.",
            "💫  Aynı anda 2+ satır/sütun sil: SÜPER! · HARİKA! · MUHTEŞEM!",
            "🪙  Her 50 puan = 1 coin."
        )
    )
    val snake = HowToPlay(
        "Yılan",
        listOf(
            "👆  Ekranı kaydır ya da alttaki yön tuşlarına bas; yılan o yöne döner.",
            "🍎  Elma = +10 puan ve 1 boğum. ⭐ Altın elma = +50 puan, kısa süre kalır!",
            "🪨  Her 100 puanda bir kaya çıkar. Duvara, kayaya ya da kendine çarparsan oyun biter.",
            "⚡  Uzadıkça hızlanırsın. 300 puana ulaşırsan renk teması seninle kalır.",
            "🪙  Her 10 puan = 1 coin."
        )
    )
    val game2048 = HowToPlay(
        "2048 Pro",
        listOf(
            "👆  Tahtayı kaydır; tüm taşlar o yöne gider.",
            "➕  Aynı sayılar çarpışınca birleşir (2+2=4, 4+4=8...).",
            "🎯  Hedef: 2048 taşını yapmak! Yapınca +50 coin ve bonus güç kazanırsın.",
            "🔨 💣  Çekiç tek taşı kırar, dinamit artı şeklinde 5 taşı patlatır.",
            "🎨  Her oyunda rastgele bir renk teması gelir. Bölümün hedef taşını yaparsan o renk seninle kalır, yapamazsan değişir.",
            "💫  Tek hamlede çok birleşme ya da yeni büyük taş: HARİKA!",
            "🪙  Her 100 puan = 1 coin."
        )
    )
}

@Composable
fun HowToPlayDialog(info: HowToPlay, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelColor,
        title = { Text("Nasıl oynanır? · ${info.title}", color = Pastel.ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                info.steps.forEach { Text(it, color = Pastel.inkSoft, fontSize = 15.sp, lineHeight = 21.sp) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Anladım", color = Pastel.primary, fontWeight = FontWeight.Bold) } }
    )
}

/**
 * Oyun ilk kez açıldığında "Nasıl oynanır?" penceresini otomatik gösterir.
 * Dönen state'i true yaparak (ör. "?" butonu) istendiğinde tekrar gösterebilirsin.
 */
@Composable
fun rememberHowToPlayState(gameKey: String): MutableState<Boolean> {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("MiniPlaySave", Context.MODE_PRIVATE) }
    val key = "tutorial_seen_$gameKey"
    val state = remember { mutableStateOf(!prefs.getBoolean(key, false)) }
    LaunchedEffect(state.value) {
        if (state.value) prefs.edit().putBoolean(key, true).apply()
    }
    return state
}

package com.miniplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievements
import com.miniplay.data.BadgeChest
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.Profile
import com.miniplay.data.Quests
import com.miniplay.data.Themes
import com.miniplay.data.FxStyle
import com.miniplay.data.Weekly
import com.miniplay.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class MainTab(val emoji: String, val label: String) {
    HOME("🏠", "Oyunlar"), QUESTS("🎯", "Görevler"), SHOP("🛍", "Mağaza"), BADGES("🏅", "Rozetler"), PROFILE("👤", "Profil")
}

/**
 * Uygulamanın ana iskeleti: telefonda altta yüzen menü çubuğu, tablette/yatayda solda dikey menü.
 * Bekleyen ödülü olan sekmelerde kırmızı nokta görünür.
 */
@Composable
fun MainShell(coinsVm: CoinsViewModel, onGameClick: (Int) -> Unit, onDailyClick: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    BackHandler(enabled = tab != MainTab.HOME) { tab = MainTab.HOME }
    val context = LocalContext.current
    val coins by coinsVm.coins.collectAsState()
    val canClaim by coinsVm.canClaimDaily.collectAsState()
    val qv by Quests.version.collectAsState(); val wv by Weekly.version.collectAsState(); val av by Achievements.version.collectAsState()
    val dots = remember(qv, wv, av, coins, canClaim) {
        mapOf(
            MainTab.HOME to canClaim,
            MainTab.QUESTS to (Quests.today(context).any { it.done && !it.claimed } || Quests.bonusReady(context) || (0..2).any { Weekly.ready(context, it) }),
            MainTab.BADGES to BadgeChest.entries.any { Achievements.chestReady(context, it) }
        )
    }
    val select: (MainTab) -> Unit = { if (it != tab) { Sfx.play(Sfx.Sound.CLICK); tab = it } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val content: @Composable () -> Unit = {
            AnimatedContent(tab, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) }, label = "tab") { t ->
                when (t) {
                    MainTab.HOME -> ArcadeHomeScreen(coinsVm, onGameClick, onDailyClick) { select(it) }
                    MainTab.QUESTS -> QuestsScreen(coinsVm, onDailyClick)
                    MainTab.SHOP -> ShopScreen(coinsVm) { tab = MainTab.HOME }
                    MainTab.BADGES -> AchievementsScreen(coinsVm) { tab = MainTab.HOME }
                    MainTab.PROFILE -> ProfileScreen(coinsVm) { tab = MainTab.HOME }
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                SideRail(tab, dots, select)
                Box(Modifier.weight(1f).fillMaxHeight()) { content() }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                content()
                BottomBar(tab, dots, select, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun NavItem(t: MainTab, selected: Boolean, dot: Boolean, showLabel: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1.12f else 1f, spring(dampingRatio = 0.5f), label = "navS")
    Box(contentAlignment = Alignment.Center) {
        Column(
            Modifier.clip(RoundedCornerShape(18.dp)).background(if (selected) Pastel.primary.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(t.emoji, fontSize = 22.sp, modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
            if (showLabel || selected) Text(t.label, color = if (selected) Pastel.primary else Pastel.muted, fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
        if (dot) RedDot(Modifier.align(Alignment.TopEnd).offset((-4).dp, 2.dp))
    }
}

@Composable
private fun BottomBar(tab: MainTab, dots: Map<MainTab, Boolean>, onSelect: (MainTab) -> Unit, modifier: Modifier) {
    Row(
        modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).widthIn(max = 520.dp).fillMaxWidth()
            .pastelCard(30.dp, elevation = 10.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        MainTab.entries.forEach { t -> NavItem(t, t == tab, dots[t] == true, showLabel = false) { onSelect(t) } }
    }
}

@Composable
private fun SideRail(tab: MainTab, dots: Map<MainTab, Boolean>, onSelect: (MainTab) -> Unit) {
    Column(
        Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(12.dp).width(92.dp)
            .pastelCard(30.dp, elevation = 10.dp).padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("MP", color = Pastel.primary, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        MainTab.entries.forEach { t -> NavItem(t, t == tab, dots[t] == true, showLabel = true) { onSelect(t) } }
    }
}

// ============================================================================
// AÇILIŞ EKRANI VE TANITIM
// ============================================================================

/** Uygulama açılırken: zıplayan harflerle logo ve oyun simgeleri. */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(1700, easing = LinearEasing)); onDone() }
    val t = p.value
    val alpha = if (t > 0.82f) 1f - (t - 0.82f) / 0.18f else 1f
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        PastelBackground()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                "MINIPLAY".forEachIndexed { i, ch ->
                    val local = ((t * 1.8f) - i * 0.07f).coerceIn(0f, 1f)
                    val bounce = if (local < 0.5f) local * 2f * 1.25f else 1.25f - (local - 0.5f) * 0.5f
                    Text(
                        ch.toString(),
                        style = TextStyle(color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black, shadow = Shadow(Pastel.primaryDark, Offset(0f, 6f), 0f)),
                        modifier = Modifier.graphicsLayer { scaleX = bounce; scaleY = bounce; this.alpha = local.coerceIn(0f, 1f) }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf("🚀" to Pastel.lilac, "🧱" to Pastel.pink, "🐍" to Pastel.mint, "🔢" to Pastel.yellow).forEachIndexed { i, (e, c) ->
                    val local = ((t - 0.35f - i * 0.08f) * 4f).coerceIn(0f, 1f)
                    Box(Modifier.graphicsLayer { scaleX = local; scaleY = local }) { EmojiBadge(e, c, 58.dp) }
                }
            }
        }
    }
}

private data class OnbPage(val emoji: String, val color: Color, val title: String, val text: String)

private val onboardingPages = listOf(
    OnbPage("👋", Pastel.yellow, "MiniPlay'e hoş geldin!", "Dört oyun, tek uygulama: Space Warrior, Block Blaster, Yılan ve 2048. Hepsi internetsiz çalışır."),
    OnbPage("🪙", Pastel.pink, "Oyna, coin kazan", "Her oyunda puanın coin'e dönüşür. Coin'lerle güçlendirme, gemi ve renk teması alabilirsin."),
    OnbPage("🎯", Pastel.mint, "Her gün yeni görevler", "Günlük 3 görevi bitir, bonusu kap. Haftalık etkinlikte sadece o hafta alınabilen temaları kazan!"),
    OnbPage("🏅", Pastel.lilac, "Rozetleri topla", "Yaygından efsaneviye 44 rozet var. Koleksiyonu tamamla, sandıkları aç, en büyük ödülü kazan."),
    OnbPage("🎨", Pastel.primary, "Renk senin seçimin", "Block Blaster, 2048 ve Yılan'da her oyunda yeni bir renk gelir. Bölümü geçersen o renk seninle kalır!")
)

/** İlk açılışta 5 adımlık tanıtım. */
@Composable
fun OnboardingOverlay(onDone: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(Pastel.ink.copy(alpha = 0.35f)).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 420.dp).fillMaxWidth().pastelCard(32.dp).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedContent(page, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "onb") { i ->
                val pg = onboardingPages[i]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmojiBadge(pg.emoji, pg.color, 110.dp)
                    Spacer(Modifier.height(18.dp))
                    Text(pg.title, color = Pastel.ink, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(pg.text, color = Pastel.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp, modifier = Modifier.heightIn(min = 84.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                onboardingPages.indices.forEach { i ->
                    Box(Modifier.height(8.dp).width(if (i == page) 22.dp else 8.dp).clip(CircleShape).background(if (i == page) Pastel.primary else Pastel.cardBorder))
                }
            }
            Spacer(Modifier.height(18.dp))
            val last = page == onboardingPages.lastIndex
            ChunkyButton(if (last) "BAŞLAYALIM!" else "İLERİ", { Sfx.play(Sfx.Sound.CLICK); if (last) onDone() else page++ }, Modifier.fillMaxWidth())
            if (!last) Text("Atla", color = Pastel.muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp).clickable { onDone() })
            else Text("İpucu: ilk görevin için ana sayfadaki 🎯 kutusuna bak!", color = Pastel.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

// ============================================================================
// COIN UÇUŞU VE SEVİYE ATLAMA
// ============================================================================

private class FlyingCoin(val id: Long, val start: Offset, val end: Offset, val delayMs: Int, val arc: Float)

/**
 * Coin kazanılınca ekranın ortasından coin'ler kavis çizerek üstteki coin göstergesine uçar.
 * Gösterge ekranda değilse (oyun içindeyken) animasyon atlanır.
 */
@Composable
fun CoinFlyHost(coinsVm: CoinsViewModel) {
    val coins by coinsVm.coins.collectAsState()
    var last by remember { mutableIntStateOf(coins) }
    val flying = remember { mutableStateListOf<FlyingCoin>() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        LaunchedEffect(coins) {
            val gained = coins - last
            last = coins
            val target = CoinFly.target ?: return@LaunchedEffect
            if (gained <= 0 || UiPrefs.reduceMotion) return@LaunchedEffect
            val n = (3 + gained / 25).coerceAtMost(12)
            repeat(n) { i ->
                flying.add(FlyingCoin(System.nanoTime() + i, Offset(w / 2 + Random.nextFloat() * 120f - 60f, h * 0.55f + Random.nextFloat() * 80f), target, i * 60, Random.nextFloat() * 0.4f + 0.2f))
            }
        }
        flying.forEach { c -> key(c.id) { FlyingCoinView(c) { flying.remove(c) } } }
    }
}

@Composable
private fun FlyingCoinView(c: FlyingCoin, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(c.delayMs.toLong())
        p.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        Sfx.play(Sfx.Sound.COIN)
        onDone()
    }
    val t = p.value
    // ikinci dereceden Bezier: yukarı doğru kavis
    val ctrl = Offset((c.start.x + c.end.x) / 2 - c.arc * 300f, minOf(c.start.y, c.end.y) - 200f)
    val x = (1 - t) * (1 - t) * c.start.x + 2 * (1 - t) * t * ctrl.x + t * t * c.end.x
    val y = (1 - t) * (1 - t) * c.start.y + 2 * (1 - t) * t * ctrl.y + t * t * c.end.y
    val s = if (t < 0.2f) t / 0.2f * 1.3f else 1.3f - (t - 0.2f) * 0.5f
    Text("🪙", fontSize = 26.sp, modifier = Modifier.graphicsLayer { translationX = x - 30f; translationY = y - 30f; scaleX = s; scaleY = s; alpha = if (p.value == 0f) 0f else 1f })
}

/** Profil seviyesi yükselince büyük kutlama. */
@Composable
fun LevelUpHost(coinsVm: CoinsViewModel) {
    val context = LocalContext.current
    val coins by coinsVm.coins.collectAsState()
    val av by Achievements.version.collectAsState()
    var praise by remember { mutableStateOf<Praise?>(null) }
    LaunchedEffect(coins, av) {
        val prefs = context.getSharedPreferences("MiniPlaySave", android.content.Context.MODE_PRIVATE)
        val lvl = Profile.level(Profile.xp(context))
        val seen = prefs.getInt("level_seen", 0)
        if (seen == 0) { prefs.edit().putInt("level_seen", lvl).apply(); return@LaunchedEffect }
        if (lvl > seen) {
            prefs.edit().putInt("level_seen", lvl).apply()
            delay(600)
            praise = Praise(System.nanoTime(), "SEVİYE $lvl!", "Profil seviyen yükseldi 🎉", Pastel.primary, 5)
        }
    }
    PraiseOverlay(praise, Themes.byId("bebek_mavi"), FxStyle.STARS) { praise = null }
}

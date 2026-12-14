package com.miniplay.ui

import androidx.compose.animation.core.*
import com.miniplay.ui.theme.Pastel
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievement
import com.miniplay.data.Achievements
import com.miniplay.data.BadgeChest
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.Notice
import com.miniplay.data.Notify
import com.miniplay.data.Rarity
import com.miniplay.data.StatsView
import com.miniplay.data.Themes
import com.miniplay.data.FxStyle
import java.text.NumberFormat
import java.util.Locale

private val Gold = Color(0xFFFFD54F)
private val Card = Color.White
internal fun fmt(n: Number): String = NumberFormat.getIntegerInstance(Locale.forLanguageTag("tr")).format(n)

private enum class BadgeFilter(val label: String) { ALL("Tümü"), OWNED("Kazanılan"), LOCKED("Kilitli") }

/** Rozet koleksiyonu: nadirliğe göre renkli rozetler, ilerleme halkaları ve koleksiyon sandıkları. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsScreen(coinsVm: CoinsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val coins by coinsVm.coins.collectAsState()
    val streak by coinsVm.dailyStreak.collectAsState()
    val version by Achievements.version.collectAsState()
    val view = remember(coins, streak, version) { StatsView(context, coins, streak) }
    val unlocked = remember(coins, streak, version) { Achievements.unlockedCount(context) }
    val total = Achievements.total
    var filter by remember { mutableStateOf(BadgeFilter.ALL) }
    var selected by remember { mutableStateOf<Achievement?>(null) }
    var bigReward by remember { mutableStateOf<BadgeChest?>(null) }
    var praise by remember { mutableStateOf<Praise?>(null) }

    val list = remember(filter, version) {
        Achievement.entries.filter {
            when (filter) {
                BadgeFilter.ALL -> true
                BadgeFilter.OWNED -> Achievements.isUnlocked(context, it)
                BadgeFilter.LOCKED -> !Achievements.isUnlocked(context, it)
            }
        }.sortedWith(compareByDescending<Achievement> { Achievements.isUnlocked(context, it) }.thenByDescending { it.rarity.ordinal })
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text("Rozet Koleksiyonu", color = Pastel.ink, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Text("⬅", fontSize = 24.sp, color = Pastel.ink) } },
                    actions = { Text("🏅 $unlocked/$total", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 16.dp)) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(3) }) {
                    CollectionHeader(unlocked, total, onClaim = { chest ->
                        if (Achievements.claimChest(context, coinsVm, chest)) {
                            praise = Praise(System.nanoTime(), chest.emoji + " " + chest.title.uppercase(), "+${fmt(chest.coins)} 🪙", Gold, if (chest == BadgeChest.LEGEND) 6 else 4)
                            if (chest == BadgeChest.LEGEND) bigReward = chest
                        }
                    })
                }
                item(span = { GridItemSpan(3) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BadgeFilter.entries.forEach { f ->
                            FilterChip(
                                selected = filter == f, onClick = { filter = f },
                                label = { Text(f.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Card, labelColor = Pastel.inkSoft,
                                    selectedContainerColor = Pastel.primary, selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
                items(list, key = { it.name }) { a ->
                    val isOn = Achievements.isUnlocked(context, a)
                    val (cur, tgt) = a.progress(view)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { Sfx.play(Sfx.Sound.CLICK); selected = a }.padding(vertical = 6.dp)
                    ) {
                        BadgeMedal(a, isOn, (cur.toFloat() / tgt).coerceIn(0f, 1f), 86.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (!isOn && a.secret) "???" else a.title,
                            color = if (isOn) Pastel.ink else Pastel.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center, maxLines = 2, lineHeight = 14.sp
                        )
                        Text(a.rarity.label, color = Color(a.rarity.ring).copy(alpha = if (isOn) 1f else 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        PraiseOverlay(praise, Themes.byId("altin"), FxStyle.ROYAL) { praise = null }
    }

    selected?.let { a -> BadgeDialog(a, Achievements.isUnlocked(context, a), a.progress(view)) { selected = null } }

    bigReward?.let {
        AlertDialog(
            onDismissRequest = { bigReward = null },
            containerColor = Color.White,
            title = { Text("👑 Koleksiyon tamamlandı!", color = Gold, fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "Bütün rozetleri topladın, sen gerçek bir efsanesin!\n\n+${fmt(it.coins)} coin\n👑 Efsane Altın tema\n🏆 Altın Çerçeve tahta\n✨ Kraliyet efekti\n\nHepsi otomatik olarak takıldı.",
                    color = Pastel.ink, lineHeight = 20.sp
                )
            },
            confirmButton = { TextButton(onClick = { bigReward = null }) { Text("Muhteşem!", color = Gold, fontWeight = FontWeight.Bold) } }
        )
    }
}

@Composable
private fun CollectionHeader(unlocked: Int, total: Int, onClaim: (BadgeChest) -> Unit) {
    val context = LocalContext.current
    val version by Achievements.version.collectAsState()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFE3E9FF), Color(0xFFF7F0FF))))
            .padding(16.dp)
    ) {
        Text("Koleksiyonun", color = Pastel.ink.copy(alpha = 0.7f), fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$unlocked", color = Pastel.ink, fontSize = 34.sp, fontWeight = FontWeight.Black)
            Text(" / $total rozet", color = Pastel.inkSoft, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { unlocked.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = Gold, trackColor = Pastel.chip, strokeCap = StrokeCap.Round
        )
        Spacer(Modifier.height(4.dp))
        Text(
            Rarity.entries.joinToString("   ") { r -> "${r.label}: ${Achievement.entries.count { it.rarity == r && Achievements.isUnlocked(context, it) }}/${Achievement.entries.count { it.rarity == r }}" },
            color = Pastel.muted, fontSize = 11.sp
        )
        Spacer(Modifier.height(14.dp))
        Text("Koleksiyon sandıkları", color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BadgeChest.entries.forEach { chest ->
                @Suppress("UNUSED_VARIABLE") val v = version
                val claimed = Achievements.chestClaimed(context, chest)
                val ready = Achievements.chestReady(context, chest)
                val wiggle by rememberInfiniteTransition(label = "chest").animateFloat(-8f, 8f, infiniteRepeatable(tween(200), RepeatMode.Reverse), label = "w")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (ready) Gold.copy(alpha = 0.18f) else Pastel.chip)
                        .border(1.dp, if (ready) Gold else Pastel.ink.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .clickable(enabled = ready) { onClaim(chest) }
                        .padding(8.dp)
                ) {
                    Text(if (claimed) "✅" else chest.emoji, fontSize = 24.sp,
                        modifier = Modifier.alpha(if (ready || claimed) 1f else 0.4f).graphicsLayer { rotationZ = if (ready) wiggle else 0f })
                    Text("%${chest.percent}", color = Pastel.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(if (ready) "AÇ!" else "+${fmt(chest.coins)}", color = if (ready) Gold else Pastel.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("👑 Hepsini topla: ${fmt(BadgeChest.LEGEND.coins)} coin + özel tema, tahta ve efekt!", color = Gold.copy(alpha = 0.85f), fontSize = 11.sp)
    }
}

/** Rozet madalyası: nadirlik renginde parlak daire + çerçeve; kilitliyse soluk ve ilerleme halkası. */
@Composable
fun BadgeMedal(a: Achievement, unlocked: Boolean, progress: Float, size: Dp) {
    val spin by rememberInfiniteTransition(label = "medal").animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "spin")
    val cols = a.rarity.colors.map { Color(it) }
    val ring = Color(a.rarity.ring)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            val c = Offset(this.size.width / 2, this.size.height / 2)
            if (unlocked) {
                // Efsanevi ve epik rozetlerin etrafında dönen ışık
                if (a.rarity == Rarity.LEGENDARY || a.rarity == Rarity.EPIC) {
                    rotate(spin, c) {
                        drawCircle(Brush.sweepGradient(listOf(Color.Transparent, ring.copy(alpha = 0.7f), Color.Transparent, ring.copy(alpha = 0.7f), Color.Transparent), c), r, c)
                    }
                }
                drawCircle(Brush.radialGradient(listOf(cols[0], cols[1]), c, r * 0.9f), r * 0.86f, c)
                drawCircle(ring, r * 0.86f, c, style = Stroke(r * 0.09f))
                drawCircle(Color.White.copy(alpha = 0.5f), r * 0.72f, c, style = Stroke(r * 0.025f))
                // parlama
                drawArc(Color.White.copy(alpha = 0.35f), 200f, 70f, false, Offset(c.x - r * 0.62f, c.y - r * 0.62f), Size(r * 1.24f, r * 1.24f), style = Stroke(r * 0.08f, cap = StrokeCap.Round))
            } else {
                drawCircle(Color(0xFF1C1C24), r * 0.86f, c)
                drawCircle(Color.White.copy(alpha = 0.08f), r * 0.86f, c, style = Stroke(r * 0.07f))
                if (progress > 0f) drawArc(ring.copy(alpha = 0.8f), -90f, 360f * progress, false, Offset(c.x - r * 0.86f, c.y - r * 0.86f), Size(r * 1.72f, r * 1.72f), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
            }
        }
        Text(
            if (unlocked) a.emoji else if (a.secret) "❓" else a.emoji,
            fontSize = (size.value * 0.38f).sp,
            modifier = Modifier.alpha(if (unlocked) 1f else 0.28f)
        )
        if (!unlocked) Text("🔒", fontSize = (size.value * 0.16f).sp, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
    }
}

@Composable
private fun BadgeDialog(a: Achievement, unlocked: Boolean, progress: Pair<Int, Int>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = null,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                BadgeMedal(a, unlocked, (progress.first.toFloat() / progress.second).coerceIn(0f, 1f), 130.dp)
                Spacer(Modifier.height(12.dp))
                Text(if (!unlocked && a.secret) "Gizli Rozet" else a.title, color = Pastel.ink, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text(a.rarity.label.uppercase(), color = Color(a.rarity.ring), fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Spacer(Modifier.height(10.dp))
                Text(if (!unlocked && a.secret) "Bu rozetin koşulu gizli. Oynadıkça keşfedeceksin!" else a.description, color = Pastel.inkSoft, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                if (unlocked) Text("✓ Kazanıldı", color = Color(0xFF69F0AE), fontWeight = FontWeight.Bold)
                else if (!a.secret && progress.second > 1) Text("İlerleme: ${fmt(progress.first)} / ${fmt(progress.second)}", color = Pastel.muted)
                Text("Ödül: 🪙 ${a.reward}", color = Gold, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat", color = Gold) } }
    )
}

/** Rozet, görev ve rekor bildirimleri ekranın üstünde birkaç saniye görünür (MainActivity'de tüm ekranların üstünde). */
@Composable
fun AchievementToastHost(modifier: Modifier = Modifier) {
    var current by remember { mutableStateOf<Notice?>(null) }
    LaunchedEffect(Unit) {
        Notify.notices.collect { n ->
            current = n
            kotlinx.coroutines.delay(2800)
            current = null
            kotlinx.coroutines.delay(250)
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = current != null,
        modifier = modifier,
        enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut()
    ) {
        val n = current ?: return@AnimatedVisibility
        val accent = Color(n.color)
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Text(n.emoji, fontSize = 24.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.widthIn(max = 220.dp)) {
                Text(n.kicker, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(n.title, color = Pastel.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
            }
            if (n.reward > 0) {
                Spacer(Modifier.width(14.dp))
                Text("+${n.reward} 🪙", color = Gold, fontWeight = FontWeight.Bold)
            }
        }
    }
}

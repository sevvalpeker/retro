package com.miniplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievement
import com.miniplay.data.Achievements
import com.miniplay.data.BadgeChest
import com.miniplay.data.GoldenHour
import com.miniplay.data.Inbox
import com.miniplay.data.Quests
import com.miniplay.data.Rarity
import com.miniplay.data.Streak
import com.miniplay.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ============================================================================
// EPİK / EFSANEVİ ROZET KUTLAMASI
// ============================================================================

/**
 * Epik ve efsanevi rozet kazanılınca: ekran kararır, arkada ışınlar döner, madalya dönerek
 * ekranın ortasına gelir, etrafında parıltılar çakar. Birden fazla rozet aynı anda gelirse sırayla gösterilir.
 */
@Composable
fun BadgeCelebrationHost() {
    val queue = remember { mutableStateListOf<Achievement>() }
    LaunchedEffect(Unit) {
        Achievements.unlocks.collect { a -> if (a.rarity >= Rarity.EPIC) queue.add(a) }
    }
    val current = queue.firstOrNull() ?: return
    key(current) { BadgeCelebration(current) { queue.removeAt(0) } }
}

@Composable
private fun BadgeCelebration(a: Achievement, onDone: () -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { Sfx.play(Sfx.Sound.CLEAR); enter.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val inf = rememberInfiniteTransition(label = "cele")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "rays")
    val twinkle by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "tw")
    val ring = Color(a.rarity.ring)
    val legendary = a.rarity == Rarity.LEGENDARY
    val t = enter.value
    val sparks = remember { List(14) { floatArrayOf(Random.nextFloat() * 2 * PI.toFloat(), 0.55f + Random.nextFloat() * 0.45f, Random.nextFloat()) } }

    Box(
        Modifier.fillMaxSize().background(Pastel.ink.copy(alpha = 0.72f * t.coerceAtMost(1f)))
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center
    ) {
        // Dönen ışınlar ve parıltılar
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.4f)
            val r = size.maxDimension
            rotate(if (UiPrefs.reduceMotion) 0f else spin, c) {
                val rays = if (legendary) 16 else 12
                for (i in 0 until rays) {
                    val a0 = (i * 2 * PI / rays).toFloat(); val a1 = a0 + (PI / rays * 0.6).toFloat()
                    val p = Path().apply { moveTo(c.x, c.y); lineTo(c.x + cos(a0) * r, c.y + sin(a0) * r); lineTo(c.x + cos(a1) * r, c.y + sin(a1) * r); close() }
                    drawPath(p, ring.copy(alpha = 0.16f * t))
                }
            }
            val unit = size.minDimension
            sparks.forEach { (ang, dist, ph) ->
                val k = ((twinkle + ph) % 1f)
                val pos = Offset(c.x + cos(ang) * unit * 0.32f * dist, c.y + sin(ang) * unit * 0.32f * dist)
                drawStar(pos, unit * 0.022f * (0.5f + k), Color.White.copy(alpha = (0.3f + 0.7f * k) * t), points = 4)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp).offset(y = (-20).dp)) {
            Text(
                if (legendary) "EFSANEVİ ROZET!" else "EPİK ROZET!",
                style = TextStyle(color = ring, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp, shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 8f)),
                modifier = Modifier.graphicsLayer { alpha = ((t - 0.3f) / 0.4f).coerceIn(0f, 1f); translationY = (1f - t) * -60f }
            )
            Spacer(Modifier.height(18.dp))
            // Madalya: dönerek ve büyüyerek gelir
            val scale = if (t < 0.7f) t / 0.7f * 1.25f else 1.25f - (t - 0.7f) / 0.3f * 0.25f
            Box(Modifier.graphicsLayer { rotationY = (1f - t) * 720f; scaleX = scale; scaleY = scale; cameraDistance = 14f * density }) {
                BadgeMedal(a, true, 1f, 170.dp)
            }
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.widthIn(max = 360.dp).graphicsLayer { alpha = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f) }
                    .pastelCard(28.dp).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(a.title, color = Pastel.ink, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text(a.description, color = Pastel.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text("+${a.reward} 🪙", color = Pastel.gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(14.dp))
                ChunkyButton("MUHTEŞEM!", onDone, Modifier.fillMaxWidth(), color = if (legendary) Pastel.gold else Pastel.lilac,
                    edge = if (legendary) Color(0xFFC98A00) else Color(0xFF7A6BD1))
            }
        }
    }
}

// ============================================================================
// BİLDİRİM MERKEZİ
// ============================================================================

private data class StatusLine(val emoji: String, val text: String, val color: Color)

/** 🔔 penceresi: üstte canlı durumlar (Altın Saat, seri, bekleyen ödüller), altta bildirim geçmişi. */
@Composable
fun InboxDialog(onDismiss: () -> Unit, onOpenQuests: () -> Unit, onOpenBadges: () -> Unit) {
    val context = LocalContext.current
    val version by Inbox.version.collectAsState()
    val items = remember(version) { Inbox.items(context) }
    val seenBefore = remember { context.getSharedPreferences("MiniPlayInbox", android.content.Context.MODE_PRIVATE).getLong("seen", 0) }
    LaunchedEffect(Unit) { Inbox.markAllRead(context) }

    val status = remember(version) {
        buildList {
            if (GoldenHour.active()) add(StatusLine("✨", "Altın Saat şu an aktif: tüm coinler ×2 (${GoldenHour.minutesLeft()} dk)", Color(0xFFFFB300)))
            else GoldenHour.minutesLeft().let { if (it < 24 * 60) add(StatusLine("✨", "Altın Saat ${it / 60} sa ${it % 60} dk sonra başlıyor", Color(0xFFFFB300))) }
            if (Streak.atRisk(context)) add(StatusLine("🔥", "${Streak.count(context)} günlük serin tehlikede! Bugün bir bölüm geç.", Color(0xFFFF6D00)))
            if (Streak.pendingReward(context) > 0) add(StatusLine("🔥", "Seri ödülün ana ekranda seni bekliyor.", Color(0xFFFF6D00)))
            val claimable = Quests.today(context).count { it.done && !it.claimed }
            if (claimable > 0) add(StatusLine("🎯", "$claimable görev ödülü alınmayı bekliyor.", Pastel.success))
            if (BadgeChest.entries.any { Achievements.chestReady(context, it) }) add(StatusLine("🏅", "Açılmayı bekleyen bir rozet sandığın var!", Pastel.lilac))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🔔 Bildirimler", fontWeight = FontWeight.Black, color = Pastel.ink) },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status.isNotEmpty()) {
                    item { Text("Şimdi", color = Pastel.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    items(status) { s ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(s.color.copy(alpha = 0.14f))
                                .clickable { when (s.emoji) { "🎯" -> onOpenQuests(); "🏅" -> onOpenBadges() } }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.emoji, fontSize = 22.sp); Spacer(Modifier.width(10.dp))
                            Text(s.text, color = Pastel.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item { Text("Geçmiş", color = Pastel.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                if (items.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📭", fontSize = 40.sp)
                        Text("Henüz bildirim yok. Oyna, rozet ve görev bildirimleri burada birikecek!", color = Pastel.inkSoft, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
                items(items) { n ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (n.time > seenBefore) Pastel.chip else Color.Transparent).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(n.color).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) { Text(n.emoji, fontSize = 20.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.kicker, color = Pastel.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(n.title, color = Pastel.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(timeAgo(n.time), color = Pastel.muted, fontSize = 10.sp)
                        }
                        if (n.reward > 0) Text("+${n.reward} 🪙", color = Pastel.gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        if (n.time > seenBefore) { Spacer(Modifier.width(6.dp)); Box(Modifier.size(8.dp).clip(CircleShape).background(Pastel.danger)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat", fontWeight = FontWeight.Bold) } },
        dismissButton = { if (items.isNotEmpty()) TextButton(onClick = { Inbox.clear(context) }) { Text("Temizle", color = Pastel.muted) } }
    )
}

private fun timeAgo(t: Long): String {
    val m = (System.currentTimeMillis() - t) / 60000
    return when { m < 1 -> "az önce"; m < 60 -> "$m dk önce"; m < 24 * 60 -> "${m / 60} sa önce"; else -> "${m / (24 * 60)} gün önce" }
}

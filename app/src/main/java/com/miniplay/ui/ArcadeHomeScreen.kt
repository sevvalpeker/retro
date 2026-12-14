package com.miniplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievements
import com.miniplay.data.BadgeChest
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.Profile
import com.miniplay.data.QuestState
import com.miniplay.data.Quests
import com.miniplay.data.Stats
import com.miniplay.data.Weekly
import com.miniplay.ui.theme.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

/** Ana sayfa (Oyunlar sekmesi): coin, bugünün etkinlikleri, kısayollar ve oyun ızgarası. */
@Composable
fun ArcadeHomeScreen(
    coinsVm: CoinsViewModel,
    onGameClick: (Int) -> Unit,
    onDailyClick: () -> Unit,
    onOpenTab: (MainTab) -> Unit
) {
    val context = LocalContext.current
    val coins by coinsVm.coins.collectAsState()
    val canClaimDaily by coinsVm.canClaimDaily.collectAsState()
    val streak by coinsVm.dailyStreak.collectAsState()
    val qv by Quests.version.collectAsState()
    val wv by Weekly.version.collectAsState()
    val av by Achievements.version.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    var showInbox by remember { mutableStateOf(false) }
    var claimedReward by remember { mutableStateOf<Int?>(null) }

    val quests = remember(qv) { Quests.today(context) }
    val questsDone = quests.count { it.claimed }
    val questDot = quests.any { it.done && !it.claimed } || remember(qv) { Quests.bonusReady(context) }
    val chestDot = remember(av, coins) { BadgeChest.entries.any { Achievements.chestReady(context, it) } }
    val name = remember(av, coins) { "${Profile.avatar(context)} ${Profile.name(context)}" }
    val level = remember(av, coins) { Profile.level(Profile.xp(context)) }

    val sv by com.miniplay.data.Streak.version.collectAsState()
    Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- Üst çubuk ---
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.enterStagger(0), verticalAlignment = Alignment.CenterVertically) {
                CoinPill(coins)
                Spacer(Modifier.width(8.dp))
                StreakChip(sv)
                Spacer(Modifier.weight(1f))
                // Bildirim merkezi: okunmamışlar için kırmızı noktalı sayı
                val iv by com.miniplay.data.Inbox.version.collectAsState()
                val unread = remember(iv) { com.miniplay.data.Inbox.unread(context) }
                Box {
                    RoundIcon("🔔") { Sfx.play(Sfx.Sound.CLICK); showInbox = true }
                    if (unread > 0) RedDot(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp), count = unread.coerceAtMost(9))
                }
                Spacer(Modifier.width(8.dp))
                RoundIcon("🛍") { Sfx.play(Sfx.Sound.CLICK); onOpenTab(MainTab.SHOP) }
                Spacer(Modifier.width(8.dp))
                RoundIcon("⚙️") { showSettings = true }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.enterStagger(1)) {
                Text("Merhaba, $name!", color = Pastel.ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("Seviye $level · bugün $questsDone/3 görev tamam", color = Pastel.inkSoft, fontSize = 14.sp)
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) { GoldenHourBanner() }
        item(span = { GridItemSpan(maxLineSpan) }) { StreakCard(coinsVm, sv) }

        // --- Bugün: iki büyük kart ---
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.enterStagger(2).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val today = LocalDate.now()
                TodayCard(
                    "Günün Tahtası", "🏆", Pastel.yellow,
                    "${today.dayOfMonth} ${today.month.getDisplayName(JTextStyle.FULL, Locale.forLanguageTag("tr"))}",
                    "OYNA", Modifier.weight(1f).fillMaxHeight()
                ) { Sfx.play(Sfx.Sound.CLICK); onDailyClick() }
                val kind = remember(wv) { Weekly.kind() }
                val prog = remember(wv) { Weekly.progress(context) }
                val weeklyDot = remember(wv) { (0..2).any { Weekly.ready(context, it) } }
                TodayCard(
                    "Haftalık Etkinlik", kind.emoji, Pastel.lilac,
                    "⏳ ${Weekly.daysLeft()} gün · %${(prog * 100L / kind.tiers[2]).coerceAtMost(100)}",
                    "GÖR", Modifier.weight(1f).fillMaxHeight(), dot = weeklyDot
                ) { Sfx.play(Sfx.Sound.CLICK); onOpenTab(MainTab.QUESTS) }
            }
        }

        // --- Kısayollar ---
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.enterStagger(3), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val tile = Modifier.weight(1f).height(78.dp)
                IconTile("🎁", if (canClaimDaily) "Ödül hazır!" else "Seri $streak gün", tile, dot = canClaimDaily) {
                    val r = coinsVm.claimDailyReward(); if (r > 0) claimedReward = r
                }
                IconTile("🎯", "Görev $questsDone/3", tile, dot = questDot) { onOpenTab(MainTab.QUESTS) }
                IconTile("🏅", "Rozetler", tile, dot = chestDot) { onOpenTab(MainTab.BADGES) }
                IconTile("🏆", "Rekorlar", tile) { onOpenTab(MainTab.PROFILE) }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Oyunlar", Modifier.enterStagger(4).padding(top = 4.dp)) }
        itemsIndexed(ArcadeGames, key = { _, g -> g.id }) { i, game ->
            Box(Modifier.enterStagger(5 + i)) { GameCard(game, Stats.best(context, gameKey(game.id))) { Sfx.play(Sfx.Sound.CLICK); onGameClick(game.id) } }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(90.dp)) }
    }
    FloatingCritter(coinsVm)
    }

    if (showSettings) SettingsDialog(coinsVm) { showSettings = false }
    if (showInbox) InboxDialog(onDismiss = { showInbox = false },
        onOpenQuests = { showInbox = false; onOpenTab(MainTab.QUESTS) }, onOpenBadges = { showInbox = false; onOpenTab(MainTab.BADGES) })
    claimedReward?.let { reward ->
        AlertDialog(
            onDismissRequest = { claimedReward = null },
            confirmButton = { TextButton(onClick = { claimedReward = null }) { Text("Harika!", fontWeight = FontWeight.Bold) } },
            title = { Text("🎁 Günlük Ödül", fontWeight = FontWeight.Black) },
            text = { Text("+$reward coin kazandın! Seri: $streak gün") }
        )
    }
}

private fun gameKey(id: Int) = when (id) { 0 -> "sw"; 1 -> "bb"; 2 -> "snake"; else -> "2048" }

@Composable
private fun RoundIcon(emoji: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).pastelCard(50.dp, elevation = 3.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = 20.sp)
    }
}

/** "Daily Challenge" tarzı kart: başlık, büyük emoji kutusu, alt bilgi ve buton. */
@Composable
private fun TodayCard(title: String, emoji: String, color: Color, sub: String, button: String, modifier: Modifier, dot: Boolean = false, onClick: () -> Unit) {
    Box(modifier) {
        Column(Modifier.fillMaxSize().pastelCard(26.dp).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            EmojiBadge(emoji, color, 78.dp)
            Spacer(Modifier.height(8.dp))
            Text(sub, color = Pastel.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f).heightIn(min = 8.dp))
            ChunkyButton(button, onClick, Modifier.fillMaxWidth(), height = 38.dp, fontSize = 15)
        }
        if (dot) RedDot(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
    }
}

@Composable
private fun GameCard(game: ArcadeGame, best: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().pastelCard(24.dp).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(120.dp).padding(8.dp).clip(RoundedCornerShape(18.dp))) {
            GameArt(game.id, Modifier.fillMaxSize())
        }
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Text(game.title, color = Pastel.ink, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(if (best > 0) "🏆 En iyi: ${fmt(best)}" else game.category, color = Pastel.muted, fontSize = 12.sp, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            ChunkyButton("OYNA", onClick, Modifier.fillMaxWidth(), height = 38.dp, fontSize = 15)
        }
    }
}

// ============================================================================
// GÖREVLER SEKMESİ
// ============================================================================

/** Görevler: günlük ödül, 3 günlük görev, haftalık etkinlik ve Günün Tahtası. */
@Composable
fun QuestsScreen(coinsVm: CoinsViewModel, onDailyClick: () -> Unit) {
    val coins by coinsVm.coins.collectAsState()
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Görevler", Modifier.weight(1f)); CoinPill(coins)
            }
        }
        item { Box(Modifier.widthIn(max = 640.dp)) { DailyRewardCard(coinsVm) } }
        item { Box(Modifier.widthIn(max = 640.dp)) { DailyQuestsCard(coinsVm) } }
        item { Box(Modifier.widthIn(max = 640.dp)) { WeeklyEventCard(coinsVm) } }
        item { Box(Modifier.widthIn(max = 640.dp)) { DailyBoardCard(onDailyClick) } }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
private fun DailyRewardCard(coinsVm: CoinsViewModel) {
    val canClaim by coinsVm.canClaimDaily.collectAsState()
    val streak by coinsVm.dailyStreak.collectAsState()
    var msg by remember { mutableStateOf<Int?>(null) }
    Row(Modifier.fillMaxWidth().pastelCard().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        EmojiBadge("🎁", Pastel.pink, 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Günlük Ödül", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text(if (canClaim) "Bugün +${coinsVm.previewDailyReward()} coin seni bekliyor" else "Yarın tekrar gel · Seri: $streak gün", color = Pastel.inkSoft, fontSize = 13.sp)
        }
        ChunkyButton(if (canClaim) "AL" else "✓", { val r = coinsVm.claimDailyReward(); if (r > 0) msg = r }, Modifier.width(76.dp), enabled = canClaim, height = 40.dp, fontSize = 15)
    }
    msg?.let { AlertDialog(onDismissRequest = { msg = null }, confirmButton = { TextButton(onClick = { msg = null }) { Text("Harika!") } }, title = { Text("🎁 +$it coin") }, text = { Text("Seri: $streak gün. Yarın daha fazlası!") }) }
}

@Composable
private fun DailyQuestsCard(coinsVm: CoinsViewModel) {
    val context = LocalContext.current
    val version by Quests.version.collectAsState()
    val quests = remember(version) { Quests.today(context) }
    val bonusReady = remember(version) { Quests.bonusReady(context) }
    val bonusDone = remember(version) { Quests.bonusClaimed(context) }
    val left = remember(version) {
        val mins = java.time.Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay()).toMinutes()
        "${mins / 60} sa ${mins % 60} dk"
    }
    Column(Modifier.fillMaxWidth().pastelCard().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎯 Günlük Görevler", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text("⏳ $left", color = Pastel.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            quests.forEachIndexed { i, q -> QuestBox(q, Modifier.weight(1f)) { Quests.claim(context, coinsVm, i) } }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (bonusReady) Pastel.yellow.copy(alpha = 0.35f) else Pastel.chip).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (bonusDone) "✅" else "🎁", fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Text(if (bonusDone) "Bugünün bonusu alındı. Yarın yeni görevler!" else "Üçünü de bitir: +${Quests.BONUS} coin bonus",
                color = Pastel.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (bonusReady) ChunkyButton("AÇ", { Quests.claimBonus(context, coinsVm) }, Modifier.width(70.dp), color = Pastel.gold, edge = Color(0xFFC98A00), height = 36.dp, fontSize = 14)
        }
    }
}

/** Ekran görüntüsündeki "Daily Goals" kutuları gibi: emoji, ilerleme, ödül. */
@Composable
private fun QuestBox(q: QuestState, modifier: Modifier, onClaim: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(if (q.done && !q.claimed) Pastel.mint.copy(alpha = 0.3f) else Pastel.chip).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (q.claimed) "✅" else q.quest.kind.emoji, fontSize = 26.sp)
        Text("${q.progress.coerceAtMost(q.quest.target)}/${q.quest.target}", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1)
        Text(q.quest.title, color = Pastel.inkSoft, fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 12.sp, maxLines = 3, modifier = Modifier.heightIn(min = 36.dp))
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (q.progress.toFloat() / q.quest.target).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = if (q.done) Pastel.success else Pastel.primary, trackColor = Color.White
        )
        Spacer(Modifier.height(6.dp))
        when {
            q.claimed -> Text("Alındı", color = Pastel.muted, fontSize = 11.sp)
            q.done -> ChunkyButton("+${q.quest.reward}", onClaim, Modifier.fillMaxWidth(), color = Pastel.success, edge = Color(0xFF168A6E), height = 30.dp, fontSize = 12)
            else -> Text("🪙 ${q.quest.reward}", color = Pastel.gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun WeeklyEventCard(coinsVm: CoinsViewModel) {
    val context = LocalContext.current
    val version by Weekly.version.collectAsState()
    val kind = remember(version) { Weekly.kind() }
    val progress = remember(version) { Weekly.progress(context) }
    val theme = remember(version) { Weekly.rewardTheme() }
    var msg by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().pastelCard().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(kind.emoji, Pastel.lilac, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Haftalık Etkinlik", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text(kind.title(kind.tiers[2]), color = Pastel.inkSoft, fontSize = 13.sp)
            }
            Text("${Weekly.daysLeft()} gün", color = Pastel.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (progress.toFloat() / kind.tiers[2]).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
            color = Pastel.primary, trackColor = Pastel.chip
        )
        Text("${fmt(progress)} / ${fmt(kind.tiers[2])}", color = Pastel.muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("🥉" to "+${Weekly.tierCoins[0]} 🪙", "🥈" to "+${Weekly.tierCoins[1]} 🪙", "🥇" to "${theme.emoji} ${theme.name}").forEachIndexed { i, (medal, reward) ->
                val claimed = remember(version) { Weekly.claimed(context, i) }
                val ready = remember(version) { Weekly.ready(context, i) }
                Box(Modifier.weight(1f)) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (ready) Pastel.yellow.copy(alpha = 0.4f) else Pastel.chip)
                            .clickable(enabled = ready) { msg = Weekly.claim(context, coinsVm, i) }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (claimed) "✅" else medal, fontSize = 22.sp)
                        Text(fmt(kind.tiers[i]), color = Pastel.ink, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text(if (ready) "AL!" else reward, color = if (ready) Pastel.primary else Pastel.inkSoft, fontSize = 10.sp, maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                    if (ready) RedDot(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
                }
            }
        }
        Text("🥇 Altın ödül sadece bu hafta: ${theme.emoji} ${theme.name} teması!", color = Pastel.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
    }
    msg?.let { m ->
        AlertDialog(onDismissRequest = { msg = null }, title = { Text("🗓 Etkinlik ödülü") }, text = { Text(m) },
            confirmButton = { TextButton(onClick = { msg = null }) { Text("Harika!") } })
    }
}

@Composable
private fun DailyBoardCard(onClick: () -> Unit) {
    val context = LocalContext.current
    val key = "bb_daily_" + LocalDate.now()
    val best = remember { Stats.max(context, key) }
    val done = remember { Stats.flag(context, key + "_done") }
    Row(Modifier.fillMaxWidth().pastelCard().clickable { Sfx.play(Sfx.Sound.CLICK); onClick() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        EmojiBadge("📅", Pastel.yellow, 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Günün Tahtası", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text(if (done) "Bugünkü en iyin: $best · Rekorunu geliştir!" else "Bugün herkes aynı tahtayla yarışıyor · ilk bitiş +50 🪙", color = Pastel.inkSoft, fontSize = 12.sp)
        }
        ChunkyButton("OYNA", onClick, Modifier.width(84.dp), height = 40.dp, fontSize = 14)
    }
}

// ============================================================================
// AYARLAR
// ============================================================================

@Composable
fun SettingsDialog(coinsVm: CoinsViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sfxEnabled by coinsVm.sfxEnabled.collectAsState()
    val musicEnabled by coinsVm.musicEnabled.collectAsState()
    val vibrationEnabled by coinsVm.vibrationEnabled.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Verileri Sıfırla") },
            text = { Text("Coin bakiyen, rozetlerin, rekorların, görevlerin, satın aldığın temalar, hangar geliştirmeleri ve tüm oyun kayıtların silinecek. Bu geri alınamaz.") },
            confirmButton = { TextButton(onClick = { coinsVm.resetAll(); UiPrefs.load(context); confirmReset = false; onDismiss() }) { Text("Sıfırla", color = Pastel.danger) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Vazgeç") } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ayarlar", fontWeight = FontWeight.Black) },
        text = {
            Column {
                SettingRow("🎵 Müzik", musicEnabled) { coinsVm.setMusicEnabled(it) }
                SettingRow("🔊 Ses efektleri", sfxEnabled) { coinsVm.setSfxEnabled(it) }
                SettingRow("📳 Titreşim", vibrationEnabled) { coinsVm.setVibrationEnabled(it) }
                var notif by remember { mutableStateOf(com.miniplay.data.Reminders.enabled(context)) }
                SettingRow("🔔 Bildirimler", notif) { notif = it; com.miniplay.data.Reminders.setEnabled(context, it) }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Pastel.cardBorder)
                Text("Erişilebilirlik", color = Pastel.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                SettingRow("🌙 Animasyonları azalt", UiPrefs.reduceMotion) { UiPrefs.setReduceMotion(context, it) }
                SettingRow("🤚 Sol el modu (Space)", UiPrefs.leftHand) { UiPrefs.setLeftHand(context, it) }
                SettingRow("🔷 Renk körü dostu bloklar", UiPrefs.colorBlind) { UiPrefs.setColorBlind(context, it) }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { UiPrefs.resetOnboarding(context); onDismiss() }) { Text("📖 Tanıtımı tekrar göster") }
                TextButton(onClick = { confirmReset = true }) { Text("Verileri sıfırla", color = Pastel.danger) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = Pastel.ink)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}


// ============================================================================
// SERİ, ALTIN SAAT, UÇAN BALON
// ============================================================================

/** Üstteki 🔥 seri göstergesi: bugün bölüm geçildiyse turuncu, seri tehlikedeyse kırmızı noktalı. */
@Composable
private fun StreakChip(version: Int) {
    val context = LocalContext.current
    val count = remember(version) { com.miniplay.data.Streak.count(context) }
    val done = remember(version) { com.miniplay.data.Streak.doneToday(context) }
    Box {
        Row(Modifier.pastelCard(50.dp, color = if (done) Color(0xFFFFE6D5) else Color.White, elevation = 3.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", fontSize = 17.sp, modifier = Modifier.graphicsLayer { alpha = if (done || count == 0) 1f else 0.5f })
            Spacer(Modifier.width(4.dp))
            Text("$count", color = if (done) Color(0xFFE65100) else Pastel.ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
        if (count > 0 && !done) RedDot(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
    }
}

/** Seri durumu: ödül bekliyorsa al butonu, tehlikedeyse uyarı, yoksa kısa açıklama. */
@Composable
private fun StreakCard(coinsVm: CoinsViewModel, version: Int) {
    val context = LocalContext.current
    val count = remember(version) { com.miniplay.data.Streak.count(context) }
    val pending = remember(version) { com.miniplay.data.Streak.pendingReward(context) }
    val atRisk = remember(version) { com.miniplay.data.Streak.atRisk(context) }
    val done = remember(version) { com.miniplay.data.Streak.doneToday(context) }
    val next = com.miniplay.data.Streak.milestones.keys.firstOrNull { it > count }
    Row(
        Modifier.fillMaxWidth().pastelCard(22.dp, color = if (atRisk) Color(0xFFFFF0E8) else Color.White).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiBadge("🔥", Color(0xFFFFAB73), 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (count > 0) "$count günlük seri" else "Seri başlat!", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text(
                when {
                    pending > 0 -> "Seri ödülün hazır: +$pending 🪙"
                    atRisk -> "Serin tehlikede! Bugün herhangi bir oyunda bir bölüm geç."
                    done -> "Bugün tamam ✓" + (next?.let { " · $it. günde +${com.miniplay.data.Streak.milestones[it]} 🪙" } ?: "")
                    else -> "Herhangi bir oyunda bölüm geçtiğin her gün seri bir gün uzar."
                },
                color = if (atRisk && pending == 0) Color(0xFFE65100) else Pastel.inkSoft, fontSize = 12.sp
            )
        }
        if (pending > 0) ChunkyButton("AL", { com.miniplay.data.Streak.claimReward(context, coinsVm) }, Modifier.width(70.dp),
            color = Color(0xFFFF8A3D), edge = Color(0xFFC85A12), height = 38.dp, fontSize = 14)
    }
}

/** Hafta sonu 22:00–23:00 Altın Saat: aktifken parlayan altın bant, aynı gün yaklaşırken geri sayım. */
@Composable
private fun GoldenHourBanner() {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    val active = remember(tick) { com.miniplay.data.GoldenHour.active() }
    val mins = remember(tick) { com.miniplay.data.GoldenHour.minutesLeft() }
    if (!active && mins > 24 * 60) return
    val shine by androidx.compose.animation.core.rememberInfiniteTransition(label = "gold").animateFloat(0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1600)), label = "shine")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(
                if (active) listOf(Color(0xFFFFE082), Color(0xFFFFB300), Color(0xFFFFF3C4), Color(0xFFFFB300)) else listOf(Color(0xFFFFF6DC), Color(0xFFFFEBB0)),
                start = androidx.compose.ui.geometry.Offset(shine * 900f - 300f, 0f), end = androidx.compose.ui.geometry.Offset(shine * 900f + 300f, 200f)))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("✨", fontSize = 30.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (active) "ALTIN SAAT!" else "Altın Saat yaklaşıyor", color = Color(0xFF6D4C00), fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(if (active) "Tüm coin kazançları ×2 · $mins dk kaldı" else "22:00'de tüm coinler ×2 · ${mins / 60} sa ${mins % 60} dk sonra",
                color = Color(0xFF8D6E00), fontSize = 12.sp)
        }
        if (active) Text("×2", color = Color(0xFF6D4C00), fontWeight = FontWeight.Black, fontSize = 26.sp)
    }
}

/** Ana ekranda ara sıra bulutların arasından geçen balon/kuş: dokununca +5 coin (günde en fazla 10). */
@Composable
private fun FloatingCritter(coinsVm: CoinsViewModel) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("MiniPlaySave", android.content.Context.MODE_PRIVATE) }
    var flight by remember { mutableStateOf<Long?>(null) }
    var pop by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    val today = LocalDate.now().toString()
    fun tapsToday() = if (prefs.getString("critter_day", "") == today) prefs.getInt("critter_taps", 0) else 0
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay((14_000L..30_000L).random())
            if (!UiPrefs.reduceMotion && tapsToday() < 10 && flight == null) flight = System.nanoTime()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        flight?.let { id ->
            key(id) {
                val emoji = remember { listOf("🎈", "🐦", "🪁", "🦋", "🎈").random() }
                val baseY = remember { h * (0.18f + kotlin.random.Random.nextFloat() * 0.5f) }
                val ltr = remember { kotlin.random.Random.nextBoolean() }
                val p = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { p.animateTo(1f, androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing)); flight = null }
                val t = if (ltr) p.value else 1f - p.value
                val x = -80f + t * (w + 160f)
                val y = baseY + kotlin.math.sin(p.value * 12f) * 30f
                Text(emoji, fontSize = 40.sp, modifier = Modifier
                    .graphicsLayer { translationX = x; translationY = y; scaleX = if (ltr && emoji == "🐦") -1f else 1f }
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {
                        prefs.edit().putString("critter_day", today).putInt("critter_taps", tapsToday() + 1).apply()
                        coinsVm.addCoins(5)
                        Sfx.play(Sfx.Sound.POWER_UP)
                        pop = androidx.compose.ui.geometry.Offset(x, y)
                        flight = null
                    })
            }
        }
        pop?.let { o ->
            key(o) {
                val a = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { a.animateTo(1f, androidx.compose.animation.core.tween(900)); pop = null }
                Text("+5 🪙", color = Pastel.gold, fontWeight = FontWeight.Black, fontSize = 22.sp,
                    modifier = Modifier.graphicsLayer { translationX = o.x; translationY = o.y - a.value * 80f; alpha = 1f - a.value })
            }
        }
    }
}

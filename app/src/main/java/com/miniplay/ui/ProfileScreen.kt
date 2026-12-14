package com.miniplay.ui

import android.content.Intent
import com.miniplay.ui.theme.Pastel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievement
import com.miniplay.data.Achievements
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.Friend
import com.miniplay.data.GameIds
import com.miniplay.data.Profile
import com.miniplay.data.Records
import com.miniplay.data.Stats
import kotlinx.coroutines.launch

private val Gold = Color(0xFFFFD54F)
private val Card = Color.White

/** Oyuncu profili: avatar, unvan, seviye, oyun başına rekor tablosu ve arkadaşlarla karşılaştırma. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(coinsVm: CoinsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val achVersion by Achievements.version.collectAsState()

    val name = remember(refresh) { Profile.name(context) }
    val avatar = remember(refresh) { Profile.avatar(context) }
    val title = remember(refresh) { Profile.title(context) }
    val frame = remember(refresh, achVersion) { Profile.frame(context) }
    val xp = remember(refresh, achVersion) { Profile.xp(context) }
    val level = Profile.level(xp)
    val unlocked = remember(achVersion) { Achievement.entries.filter { Achievements.isUnlocked(context, it) } }
    val friends = remember(refresh) { Profile.friends(context) }
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var friendCode by remember { mutableStateOf("") }

    fun toast(msg: String) = scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(msg) }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Profil & Rekorlar", color = Pastel.ink, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Text("⬅", fontSize = 24.sp, color = Pastel.ink) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- Oyuncu kartı ---
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF3A1C71), Color(0xFFD76D77), Color(0xFFFFAF7B))))
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarFrame(avatar, frame, 80.dp, Modifier.clickable { editing = true })
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(title?.let { "🎖 $it" } ?: "Unvan seçmek için düzenle", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Seviye $level  ·  🏅 ${unlocked.size}/${Achievements.total} rozet", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                        }
                        TextButton(onClick = { editing = true }) { Text("✏️", fontSize = 20.sp) }
                    }
                    Spacer(Modifier.height(12.dp))
                    val from = Profile.xpForLevel(level); val to = Profile.xpForLevel(level + 1)
                    LinearProgressIndicator(
                        progress = { ((xp - from).toFloat() / (to - from)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = Color.White, trackColor = Color.White.copy(alpha = 0.25f), strokeCap = StrokeCap.Round
                    )
                    Text("${fmt(xp - from)} / ${fmt(to - from)} XP · Sonraki seviye ${level + 1}", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                    // En nadir rozetler vitrini
                    val showcase = unlocked.sortedByDescending { it.rarity.ordinal }.take(5)
                    if (showcase.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            showcase.forEach { BadgeMedal(it, true, 1f, 46.dp) }
                        }
                    }
                }
            }

            // --- Rekor tabloları ---
            item { Text("🏆 Rekor Tabloları", color = Pastel.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            item {
                TabRow(selectedTabIndex = tab, containerColor = Card, contentColor = Pastel.primary, modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
                    GameIds.all.forEachIndexed { i, g ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text("${GameIds.emoji(g)} ${GameIds.name(g).substringBefore(" ")}", fontSize = 12.sp, maxLines = 1) })
                    }
                }
            }
            val game = GameIds.all[tab]
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStat("En iyi", fmt(Stats.best(context, game)), Modifier.weight(1f))
                    MiniStat("Oyun", fmt(Stats.played(context, game)), Modifier.weight(1f))
                    MiniStat("Toplam puan", fmt(Stats.total(context, game)), Modifier.weight(1f))
                }
            }
            item { ProgressChart(Records.history(context, game)) }
            val top = Records.top(context, game)
            if (top.isEmpty()) item {
                // Boş durum: sevimli kutu + yönlendirme
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    com.miniplay.ui.theme.EmojiBadge(GameIds.emoji(game), com.miniplay.ui.theme.Pastel.yellow, 64.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Henüz kayıt yok", color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    Text("${GameIds.name(game)} oyna, ilk skorun burada parlasın! Oyunlar sekmesinden başlayabilirsin.", color = Pastel.inkSoft, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            itemsIndexed(top) { i, e ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (i == 0) Gold.copy(alpha = 0.15f) else Card).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(when (i) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> "${i + 1}." }, fontSize = 18.sp, color = Pastel.inkSoft, modifier = Modifier.width(36.dp))
                    Text(fmt(e.score), color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(e.date, color = Pastel.muted, fontSize = 12.sp)
                }
            }

            // --- Arkadaşlarla sıralama ---
            if (friends.isNotEmpty()) {
                item { Text("📊 ${GameIds.name(game)} sıralaması", color = Pastel.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                val frames = friends.associate { it.name to it.frame } + ("$name (sen)" to frame)
                val ranking = (friends.map { Triple(it.avatar, it.name, it.bests[game] ?: 0) } + Triple(avatar, "$name (sen)", Stats.best(context, game)))
                    .sortedByDescending { it.third }
                itemsIndexed(ranking) { i, (av, n, sc) ->
                    val me = n.endsWith("(sen)")
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (me) Color(0xFFDDE6FF) else Card).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${i + 1}.", color = if (i == 0) Gold else Pastel.inkSoft, fontWeight = FontWeight.Black, modifier = Modifier.width(30.dp))
                        AvatarFrame(av, frames[n] ?: com.miniplay.data.ProfileFrame.NONE, 36.dp); Spacer(Modifier.width(8.dp))
                        Text(n, color = Pastel.ink, fontWeight = if (me) FontWeight.Black else FontWeight.Normal, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(fmt(sc), color = if (i == 0) Gold else Pastel.ink, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // --- Arkadaşlar ---
            item { Text("🤝 Arkadaşlar", color = Pastel.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(14.dp)) {
                    Text("Oyuncu kodun", color = Pastel.muted, fontSize = 12.sp)
                    val code = remember(refresh, achVersion) { Profile.myCode(context) }
                    Text(code, color = Pastel.ink, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { clipboard.setText(AnnotatedString(code)); toast("Kod kopyalandı") }, colors = ButtonDefaults.buttonColors(containerColor = Pastel.chip)) { Text("📋 Kopyala", color = Pastel.ink) }
                        Button(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "MiniPlay'de benimle yarış! 🎮\nProfilinde 'Arkadaş ekle' kısmına bu kodu yapıştır:\n$code")
                            }
                            context.startActivity(Intent.createChooser(send, "Kodu paylaş"))
                        }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("📤 Paylaş") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Arkadaşının kodunu yapıştır", color = Pastel.muted, fontSize = 12.sp)
                    OutlinedTextField(
                        value = friendCode, onValueChange = { friendCode = it }, singleLine = true,
                        placeholder = { Text("MP-...") }, modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Pastel.ink, unfocusedTextColor = Pastel.ink, focusedBorderColor = Gold)
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = {
                        val f = Profile.addFriend(context, friendCode)
                        if (f == null) toast("Kod geçersiz. Tamamını kopyaladığından emin ol.")
                        else { toast("${f.avatar} ${f.name} eklendi!"); friendCode = ""; refresh++; Achievements.evaluate(context, coinsVm) }
                    }, enabled = friendCode.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF69F0AE), contentColor = Color.Black)) { Text("➕ Arkadaş ekle") }
                    Text("Arkadaşın rekorlarını güncellemek için yeni kodunu tekrar eklemen yeterli.", color = Pastel.muted, fontSize = 11.sp)
                }
            }
            friends.forEach { f ->
                item(key = "friend_${f.code}") { FriendCard(f, onRemove = { Profile.removeFriend(context, f); refresh++ }) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (editing) {
        EditProfileDialog(name, avatar, title, frame, unlocked, onDismiss = { editing = false }) { n, a, t, fr ->
            Profile.save(context, n, a); Profile.setTitle(context, t); Profile.setFrame(context, fr)
            editing = false; refresh++
            Sfx.play(Sfx.Sound.POWER_UP)
            Achievements.evaluate(context, coinsVm)
        }
    }
}

/** Son oyunların skor grafiği + son 5 oyun ortalamasının öncekiyle karşılaştırması. */
@Composable
private fun ProgressChart(hist: List<Int>) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card).padding(14.dp)) {
        Text("📈 Gelişimin (son ${hist.size} oyun)", color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (hist.size < 2) { Text("Grafik için en az 2 oyun bitir.", color = Pastel.muted, fontSize = 12.sp); return@Column }
        val recent = hist.takeLast(5).average(); val before = hist.dropLast(5).takeLast(5).let { if (it.isEmpty()) null else it.average() }
        Text(
            "Son 5 oyun ortalaman: ${fmt(recent.toInt())}" + (before?.let { b ->
                val diff = if (b > 0) ((recent - b) / b * 100).toInt() else 0
                if (diff >= 0) "  ▲ %$diff daha iyi" else "  ▼ %${-diff} düştü"
            } ?: ""),
            color = if (before == null || recent >= before) Color(0xFF69F0AE) else Color(0xFFFF8A80), fontSize = 12.sp
        )
        Spacer(Modifier.height(8.dp))
        val maxV = (hist.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val stepX = size.width / (hist.size - 1)
            fun pt(i: Int) = androidx.compose.ui.geometry.Offset(i * stepX, size.height - hist[i] / maxV * size.height * 0.9f - 4f)
            for (k in 1..3) { val y = size.height * k / 4f; drawLine(Pastel.ink.copy(alpha = 0.06f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y)) }
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(pt(0).x, size.height); hist.indices.forEach { lineTo(pt(it).x, pt(it).y) }; lineTo(pt(hist.lastIndex).x, size.height); close() }
            drawPath(path, Brush.verticalGradient(listOf(Gold.copy(alpha = 0.35f), Color.Transparent)))
            for (i in 1 until hist.size) drawLine(Gold, pt(i - 1), pt(i), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            val best = hist.indexOf(hist.maxOrNull())
            drawCircle(Pastel.ink, 7f, pt(best)); drawCircle(Gold, 4f, pt(best))
            drawCircle(Color(0xFF69F0AE), 6f, pt(hist.lastIndex))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Card).padding(10.dp)) {
        Text(label, color = Pastel.muted, fontSize = 11.sp)
        Text(value, color = Pastel.ink, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1)
    }
}

/** Arkadaş kartı: her oyunda sen mi önde o mu? */
@Composable
private fun FriendCard(f: Friend, onRemove: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarFrame(f.avatar, f.frame, 52.dp); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(f.name, color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Seviye ${f.level} · 🏅 ${f.badges} rozet", color = Pastel.muted, fontSize = 12.sp)
            }
            TextButton(onClick = onRemove) { Text("Sil", color = Color(0xFFE57373)) }
        }
        Spacer(Modifier.height(8.dp))
        var wins = 0
        GameIds.all.forEach { g ->
            val mine = Stats.best(context, g); val theirs = f.bests[g] ?: 0
            if (mine > theirs) wins++
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${GameIds.emoji(g)} ${GameIds.name(g)}", color = Pastel.inkSoft, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(fmt(mine), color = if (mine >= theirs) Color(0xFF69F0AE) else Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("  vs  ", color = Pastel.muted, fontSize = 12.sp)
                Text(fmt(theirs), color = if (theirs > mine) Color(0xFFFF8A80) else Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Text(
            GameIds.all.size.let { t -> when { wins * 2 > t -> "🔥 Sen öndesin ($wins/$t)"; wins > 0 -> "⚔️ Kıyasıya yarış ($wins/$t)"; else -> "💪 Rekorlarını geçme zamanı!" } },
            color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun EditProfileDialog(
    name: String, avatar: String, title: String?, frame: com.miniplay.data.ProfileFrame, unlocked: List<Achievement>,
    onDismiss: () -> Unit, onSave: (String, String, String?, com.miniplay.data.ProfileFrame) -> Unit
) {
    val context = LocalContext.current
    var fr by remember { mutableStateOf(frame) }
    var n by remember { mutableStateOf(if (name == "Oyuncu") "" else name) }
    var a by remember { mutableStateOf(avatar) }
    var t by remember { mutableStateOf(title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Profili düzenle", color = Pastel.ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScrollCompat()) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AvatarFrame(a, fr, 88.dp) }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = n, onValueChange = { n = it.take(16) }, singleLine = true, label = { Text("Adın") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Pastel.ink, unfocusedTextColor = Pastel.ink, focusedBorderColor = Gold)
                )
                Spacer(Modifier.height(12.dp))
                Text("Avatar", color = Pastel.muted, fontSize = 12.sp)
                Profile.avatars.chunked(8).forEach { row ->
                    Row {
                        row.forEach { em ->
                            Box(
                                Modifier.size(34.dp).padding(2.dp).clip(CircleShape)
                                    .background(if (em == a) Gold.copy(alpha = 0.4f) else Color.Transparent)
                                    .clickable { a = em },
                                contentAlignment = Alignment.Center
                            ) { Text(em, fontSize = 18.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Çerçeve", color = Pastel.muted, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.miniplay.data.ProfileFrame.entries.forEach { f ->
                        val open = f.unlocked(context)
                        Column(
                            Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).background(if (f == fr) Pastel.chip else Color.Transparent)
                                .clickable(enabled = open) { fr = f }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box { AvatarFrame(a, f, 48.dp); if (!open) Text("🔒", fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomEnd)) }
                            Text(f.title, color = Pastel.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            if (!open) Text(if (f.price > 0) "Mağazada" else f.desc, color = Pastel.muted, fontSize = 8.sp, maxLines = 2, lineHeight = 9.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Unvan (kazandığın rozetlerden)", color = Pastel.muted, fontSize = 12.sp)
                if (unlocked.isEmpty()) Text("Rozet kazandıkça unvan seçebilirsin.", color = Pastel.inkSoft, fontSize = 12.sp)
                Column(Modifier.heightIn(max = 160.dp).verticalScrollCompat()) {
                    unlocked.sortedByDescending { it.rarity.ordinal }.forEach { b ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(if (t == b.title) Gold.copy(alpha = 0.25f) else Color.Transparent)
                                .clickable { t = if (t == b.title) null else b.title }.padding(6.dp)
                        ) { Text("${b.emoji} ${b.title}", color = Color(b.rarity.ring), fontSize = 13.sp) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(n, a, t, fr) }) { Text("Kaydet", color = Gold, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç", color = Pastel.muted) } }
    )
}

@Composable
private fun Modifier.verticalScrollCompat(): Modifier = this.then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))

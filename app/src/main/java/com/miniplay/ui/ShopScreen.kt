package com.miniplay.ui

import androidx.compose.foundation.Canvas
import com.miniplay.ui.theme.Pastel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.audio.Sfx
import com.miniplay.data.Achievements
import com.miniplay.data.BgStyle
import com.miniplay.data.BoardStyle
import com.miniplay.data.CoinsViewModel
import com.miniplay.data.ColorTheme
import com.miniplay.data.Cosmetics
import com.miniplay.data.FxStyle
import com.miniplay.data.GameIds
import com.miniplay.data.Hangar
import com.miniplay.data.ShipModel
import com.miniplay.data.Upgrade
import com.miniplay.data.Inventory
import com.miniplay.data.ShopItem
import com.miniplay.data.Stats
import com.miniplay.data.Themes
import kotlinx.coroutines.launch

private val ShopGold = Color(0xFFFFD54F)
private val ShopCard = Color.White

private enum class ShopTab(val label: String) { POWER("⚡ Güç"), HANGAR("🚀 Hangar"), FRAME("🖼 Çerçeve"), THEME("🎨 Tema"), BOARD("🔲 Tahta"), BG("🌄 Arka Plan"), FX("✨ Efekt") }

/** Mağaza: güçlendirmeler + kişiselleştirme (renk teması, oyun tahtası, arka plan, özel efekt). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(coinsVm: CoinsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val coins by coinsVm.coins.collectAsState()
    var refresh by remember { mutableIntStateOf(0) } // satın alınca yeniden oku
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(ShopTab.POWER) }

    fun notEnough(price: Int) {
        Sfx.play(Sfx.Sound.CLICK)
        scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("Yetersiz coin. ${price - coins} coin daha lazım.") }
    }
    fun bought(msg: String) {
        Sfx.play(Sfx.Sound.POWER_UP); refresh++
        Achievements.evaluate(context, coinsVm)
        scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(msg) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Mağaza", color = Pastel.ink, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Text("⬅", fontSize = 24.sp, color = Pastel.ink) } },
                    actions = { Text("🪙 $coins", color = ShopGold, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 16.dp)) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
                ScrollableTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent, contentColor = Pastel.primary, edgePadding = 12.dp) {
                    ShopTab.entries.forEach { t -> Tab(selected = tab == t, onClick = { tab = t }, text = { Text(t.label) }) }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tab) {
                ShopTab.POWER -> {
                    ShopItem.entries.groupBy { it.game }.forEach { (game, list) ->
                        item(key = game) { Text(game, color = Pastel.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                        items(list, key = { it.name }) { shopItem ->
                            val owned = remember(refresh) { Inventory.count(context, shopItem) }
                            ShopRow(shopItem.emoji, shopItem.title, shopItem.description, "Sende: $owned", "🪙 ${shopItem.price}", coins >= shopItem.price) {
                                if (Inventory.buy(context, coinsVm, shopItem)) { Stats.setFlag(context, "bought_item"); bought("${shopItem.title} alındı!") } else notEnough(shopItem.price)
                            }
                        }
                    }
                }
                ShopTab.HANGAR -> {
                    item { InfoBox("Space Warrior için kalıcı geliştirmeler: bir kez al, her oyunda geçerli. Gemi modelleri farklı oyun tarzları sunar.") }
                    item { Text("Geliştirmeler", color = Pastel.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                    items(Upgrade.entries, key = { "up_" + it.name }) { u ->
                        val lv = remember(refresh) { Hangar.level(context, u) }
                        val maxed = lv >= u.maxLevel
                        val cost = u.cost(lv)
                        ShopRow(u.emoji, "${u.title}  ${"●".repeat(lv)}${"○".repeat(u.maxLevel - lv)}", u.desc,
                            if (maxed) "En üst seviye ✓" else "Seviye $lv / ${u.maxLevel}",
                            if (maxed) "MAKS" else "🪙 $cost", !maxed && coins >= cost) {
                            if (!maxed) { if (Hangar.buyUpgrade(context, coinsVm, u)) bought("${u.title} seviye ${lv + 1}!") else notEnough(cost) }
                        }
                    }
                    item { Text("Gemiler", color = Pastel.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                    items(ShipModel.entries, key = { "ship_" + it.name }) { sh ->
                        val owned = remember(refresh) { Hangar.ownsShip(context, sh) }
                        val selected = remember(refresh) { Hangar.ship(context) == sh }
                        CosmeticRow(sh.emoji, sh.title, owned, selected, false, sh.price, coins >= sh.price,
                            preview = {
                                Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Color(sh.tint ?: 0xFF00E5FF).copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(sh.emoji, fontSize = 24.sp)
                                        Text("❤${(sh.hpMul * 100).toInt()} 💥${(sh.dmgMul * 100).toInt()}", color = Pastel.ink, fontSize = 8.sp)
                                    }
                                }
                            },
                            onBuy = { if (Hangar.buyShip(context, coinsVm, sh)) bought("${sh.title} hangarda!") else notEnough(sh.price) },
                            onSelect = { Hangar.selectShip(context, sh); refresh++ })
                    }
                    item { Text("Gemi açıklamaları: " + ShipModel.entries.joinToString(" · ") { "${it.title}: ${it.desc}" }, color = Pastel.muted, fontSize = 12.sp) }
                }
                ShopTab.FRAME -> {
                    item { InfoBox("Profil çerçeven arkadaşlarının sıralamasında da görünür. Bazıları mağazadan alınır, bazıları başarıyla açılır.") }
                    items(com.miniplay.data.ProfileFrame.entries, key = { "frame_" + it.name }) { f ->
                        val open = remember(refresh) { f.unlocked(context) }
                        val selected = remember(refresh) { com.miniplay.data.Profile.frame(context) == f }
                        val avatar = remember { com.miniplay.data.Profile.avatar(context) }
                        FrameRow(f, avatar, open, selected, coins >= f.price,
                            onBuy = { if (f.buy(context, coinsVm)) { com.miniplay.data.Profile.setFrame(context, f); bought("${f.title} çerçeve takıldı!") } else notEnough(f.price) },
                            onSelect = { com.miniplay.data.Profile.setFrame(context, f); refresh++ })
                    }
                }
                ShopTab.THEME -> {
                    item { InfoBox("Block Blaster ve 2048'de her yeni oyunda sahip olduğun temalardan biri rastgele gelir. Bölüm hedefini geçersen o renk seninle kalır, geçemezsen değişir. Aldığın tema hemen takılır.") }
                    items(Themes.all, key = { it.id }) { t ->
                        val owned = remember(refresh) { Cosmetics.ownsTheme(context, t) }
                        val current = remember(refresh) { Cosmetics.currentTheme(context, GameIds.BLOCK).id == t.id }
                        ThemeCard(t, owned, current, coins >= t.price,
                            onBuy = { if (Cosmetics.buyTheme(context, coinsVm, t)) bought("${t.emoji} ${t.name} senin!") else notEnough(t.price) },
                            onUse = { Cosmetics.useThemeNow(context, t); bought("${t.emoji} ${t.name} takıldı") })
                    }
                }
                ShopTab.BOARD -> {
                    item { InfoBox("Oyun tahtasının malzemesi: Block Blaster ve 2048'de kullanılır.") }
                    items(BoardStyle.entries, key = { it.name }) { b ->
                        val owned = remember(refresh) { Cosmetics.ownsBoard(context, b) }
                        val selected = remember(refresh) { Cosmetics.board(context) == b }
                        val theme = remember(refresh) { Cosmetics.currentTheme(context, GameIds.BLOCK) }
                        CosmeticRow(b.emoji, b.title, owned, selected, b.exclusive, b.price, coins >= b.price,
                            preview = {
                                Box(Modifier.size(64.dp).themedBoard(theme, b, 12.dp).padding(8.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        repeat(3) { r -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { c ->
                                            Box(Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(if ((r + c) % 2 == 0) theme.blocks[(r + c) % 7] else emptyCellColor(b)))
                                        } } }
                                    }
                                }
                            },
                            onBuy = { if (Cosmetics.buyBoard(context, coinsVm, b)) bought("${b.title} takıldı!") else notEnough(b.price) },
                            onSelect = { Cosmetics.selectBoard(context, b); refresh++ })
                    }
                }
                ShopTab.BG -> {
                    item { InfoBox("Oyunların arkasında hareket eden desen. Temanın renkleriyle birlikte çalışır.") }
                    items(BgStyle.entries, key = { it.name }) { b ->
                        val owned = remember(refresh) { Cosmetics.ownsBg(context, b) }
                        val selected = remember(refresh) { Cosmetics.bg(context) == b }
                        val theme = remember(refresh) { Cosmetics.currentTheme(context, GameIds.BLOCK) }
                        CosmeticRow(b.emoji, b.title, owned, selected, false, b.price, coins >= b.price,
                            preview = { Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))) { ThemedBackground(theme, b) } },
                            onBuy = { if (Cosmetics.buyBg(context, coinsVm, b)) bought("${b.title} takıldı!") else notEnough(b.price) },
                            onSelect = { Cosmetics.selectBg(context, b); refresh++ })
                    }
                }
                ShopTab.FX -> {
                    item { InfoBox("Satır silince ve 'HARİKA!' hamlelerinde patlayan parçacıkların şekli.") }
                    items(FxStyle.entries, key = { it.name }) { f ->
                        val owned = remember(refresh) { Cosmetics.ownsFx(context, f) }
                        val selected = remember(refresh) { Cosmetics.fx(context) == f }
                        val theme = remember(refresh) { Cosmetics.currentTheme(context, GameIds.BLOCK) }
                        CosmeticRow(f.emoji, f.title, owned, selected, f.exclusive, f.price, coins >= f.price,
                            preview = {
                                Canvas(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(theme.bg[2])) {
                                    val pts = listOf(0.25f to 0.3f, 0.7f to 0.25f, 0.5f to 0.55f, 0.2f to 0.75f, 0.8f to 0.7f)
                                    pts.forEachIndexed { i, (x, y) ->
                                        drawFxParticle(f, size.width * x, size.height * y, size.width * 0.07f, theme.blocks[i % 7], 1f, i * 40f)
                                    }
                                }
                            },
                            onBuy = { if (Cosmetics.buyFx(context, coinsVm, f)) bought("${f.title} takıldı!") else notEnough(f.price) },
                            onSelect = { Cosmetics.selectFx(context, f); refresh++ })
                    }
                }
            }
            item {
                Text("Coin kazanmak için oyun oyna, günlük görevleri tamamla ve rozet topla.", color = Pastel.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun InfoBox(text: String) {
    Text(text, color = Pastel.inkSoft, fontSize = 13.sp, lineHeight = 18.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Pastel.chip).padding(12.dp))
}

@Composable
private fun ThemeCard(t: ColorTheme, owned: Boolean, current: Boolean, affordable: Boolean, onBuy: () -> Unit, onUse: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(t.bg))
            .border(2.dp, if (current) t.accent else Color.Transparent, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.emoji, fontSize = 28.sp); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(
                    when { current -> "✓ Şu an takılı"; owned -> "Sende · rastgele temalarda çıkar"; t.exclusive -> "👑 Rozet koleksiyonu ödülü"; else -> "Mağaza teması" },
                    color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
                )
            }
            when {
                owned && !current -> Button(onClick = onUse, colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.35f))) { Text("Kullan", color = Color.White) }
                owned -> {}
                t.exclusive -> Text("🔒", fontSize = 22.sp)
                else -> PriceButton(t.price, affordable, onBuy)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            t.palette.drop(1).take(7).forEach { (top, bottom) ->
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(top, bottom))))
            }
        }
    }
}

@Composable
private fun CosmeticRow(
    emoji: String, title: String, owned: Boolean, selected: Boolean, exclusive: Boolean, price: Int, affordable: Boolean,
    preview: @Composable () -> Unit, onBuy: () -> Unit, onSelect: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ShopCard)
            .border(1.5.dp, if (selected) ShopGold else Color.Transparent, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        preview()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("$emoji $title", color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(when { selected -> "✓ Seçili"; owned -> "Sende"; exclusive -> "👑 Koleksiyon ödülü"; else -> "Satın al ve hemen kullan" }, color = Pastel.muted, fontSize = 12.sp)
        }
        when {
            selected -> {}
            owned -> Button(onClick = onSelect, colors = ButtonDefaults.buttonColors(containerColor = Pastel.chip)) { Text("Seç", color = Pastel.ink) }
            exclusive -> Text("🔒", fontSize = 22.sp)
            else -> PriceButton(price, affordable, onBuy)
        }
    }
}

@Composable
private fun PriceButton(price: Int, affordable: Boolean, onBuy: () -> Unit) {
    Button(
        onClick = onBuy, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (affordable) ShopGold else Pastel.chip, contentColor = if (affordable) Color.Black else Pastel.muted)
    ) { Text("🪙 $price", fontWeight = FontWeight.Bold) }
}

@Composable
private fun ShopRow(emoji: String, title: String, description: String, sub: String, price: String, affordable: Boolean, onBuy: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ShopCard).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 30.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(description, color = Pastel.inkSoft, fontSize = 12.sp, lineHeight = 16.sp)
            Text(sub, color = Pastel.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onBuy, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (affordable) ShopGold else Pastel.chip, contentColor = if (affordable) Color.Black else Pastel.muted)
        ) { Text(price, fontWeight = FontWeight.Bold) }
    }
}


@Composable
private fun FrameRow(f: com.miniplay.data.ProfileFrame, avatar: String, open: Boolean, selected: Boolean, affordable: Boolean, onBuy: () -> Unit, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White)
            .border(1.5.dp, if (selected) Pastel.primary else Color.Transparent, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarFrame(avatar, f, 60.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${f.emoji} ${f.title}", color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(when { selected -> "✓ Takılı"; open -> "Sende"; f.price > 0 -> "Mağaza çerçevesi"; else -> "🔒 ${f.desc}" }, color = Pastel.muted, fontSize = 12.sp)
        }
        when {
            selected -> {}
            open -> Button(onClick = onSelect, colors = ButtonDefaults.buttonColors(containerColor = Pastel.chip)) { Text("Tak", color = Pastel.primary) }
            f.price > 0 -> PriceButton(f.price, affordable, onBuy)
            else -> Text("🔒", fontSize = 22.sp)
        }
    }
}

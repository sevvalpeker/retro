package com.miniplay.ui

import androidx.compose.foundation.background
import com.miniplay.ui.theme.Pastel
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniplay.ui.theme.ArcadeGames

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailsScreen(gameId: Int, onBack: () -> Unit, onPlayClick: (Int) -> Unit) {
    val game = ArcadeGames.find { it.id == gameId } ?: return

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(game.title, color = Pastel.ink, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    // HATA VEREN İKON YERİNE SEMBOL
                    IconButton(onClick = onBack) { Text("⬅", fontSize = 24.sp, color = Pastel.ink) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            GameArt(game.id, Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)))

            Spacer(modifier = Modifier.height(24.dp))
            Text(game.title, fontSize = 32.sp, fontWeight = FontWeight.Black, color = Pastel.ink)
            Text(game.category + " • " + game.tags, fontSize = 14.sp, color = Pastel.muted)

            Spacer(modifier = Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatBox("🎮 ${game.category}", "Tür", Modifier.weight(1f))
                Spacer(modifier = Modifier.width(12.dp))
                StatBox("📴 Çevrimdışı", "İnternet gerekmez", Modifier.weight(1f))
                Spacer(modifier = Modifier.width(12.dp))
                StatBox("🪙 Coin", "Ödül kazan", Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("Oyun Hakkında", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Pastel.ink)
            Spacer(modifier = Modifier.height(8.dp))
            Text(game.description, fontSize = 14.sp, color = Pastel.inkSoft, lineHeight = 20.sp)

            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = { onPlayClick(game.id) },
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Pastel.primary)
            ) {
                // HATA VEREN İKON YERİNE SEMBOL
                Text("▶", fontSize = 20.sp, color = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ŞİMDİ OYNA", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun StatBox(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Pastel.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = Pastel.muted, fontSize = 12.sp)
    }
}
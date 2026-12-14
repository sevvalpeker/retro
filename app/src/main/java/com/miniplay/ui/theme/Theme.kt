package com.miniplay.ui.theme

import androidx.compose.ui.graphics.Color


data class ArcadeGame(
    val id: Int,
    val title: String,
    val category: String,
    val tags: String,
    val colorStart: Color,
    val colorEnd: Color,
    val description: String
)

val ArcadeGames = listOf(
    ArcadeGame(
        id = 0, title = "SPACE WARRIOR", category = "Aksiyon", tags = "■ Uzay ■ Nişancı",
        colorStart = Color(0xFF00E5FF), colorEnd = Color(0xFF12005E),
        description = "Retro arcade shooter deneyimi. Düşman akınlarını yok et, lazeri kullan ve kalkanlı boss'ları mağlup et."
    ),
    ArcadeGame(
        id = 1, title = "BLOCK BLASTER", category = "Bulmaca", tags = "■ Zeka ■ Çevrimdışı",
        colorStart = Color(0xFFD500F9), colorEnd = Color(0xFF4A00E0),
        description = "Ultra 3D tok blok yerleştirme ve kombo mantığı. Dinamit ve satır silicilerle tahtayı temizle."
    ),
    ArcadeGame(
        id = 2, title = "YILAN", category = "Klasik", tags = "■ Refleks ■ Retro",
        colorStart = Color(0xFF69F0AE), colorEnd = Color(0xFF004D40),
        description = "Efsane yılan oyunu yeniden doğdu: elmaları ye, altın elmaları kaçırma, kayalara ve kendine çarpma. Uzadıkça hızlanırsın!"
    ),
    ArcadeGame(
        id = 3, title = "2048 PRO", category = "Mantık", tags = "■ Sayı ■ Klasik",
        colorStart = Color(0xFFFFAB40), colorEnd = Color(0xFF8E0E00),
        description = "Özel güçler ve C4 patlayıcılarla donatılmış efsanevi sayı birleştirme oyunu."
    )
)
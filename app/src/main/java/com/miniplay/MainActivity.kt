package com.miniplay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import com.miniplay.data.Achievements
import com.miniplay.ui.AchievementToastHost
import com.miniplay.ui.AchievementsScreen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.miniplay.audio.Music
import com.miniplay.audio.Sfx
import androidx.navigation.compose.currentBackStackEntryAsState
import com.miniplay.data.CoinsViewModel
import com.miniplay.ui.ArcadeHomeScreen
import com.miniplay.ui.GameDetailsScreen
import com.miniplay.ui.ShopScreen
import com.miniplay.ui.blockblast.BlockBlastScreen
import com.miniplay.ui.spacewarrior.SpaceWarriorScreen

class MainActivity : ComponentActivity() {
    // Uygulama görünmez olunca müzik dursun, geri gelince devam etsin
    override fun onStart() { super.onStart(); Music.onAppForeground() }
    override fun onStop() { Music.onAppBackground(); super.onStop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.miniplay.data.Inbox.init(applicationContext)
        setContent {
            MaterialTheme(colorScheme = com.miniplay.ui.theme.PastelColorScheme, shapes = androidx.compose.material3.Shapes(
                extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp), small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp))) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LaunchedEffect(Unit) { com.miniplay.ui.theme.UiPrefs.load(applicationContext) }
                    var splashDone by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    // Bildirimler: her açılışta zamanla; tanıtımdan sonra (Android 13+) bir kez izin iste
                    val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                    ) { com.miniplay.data.Reminders.schedule(applicationContext) }
                    LaunchedEffect(splashDone, com.miniplay.ui.theme.UiPrefs.onboardingDone) {
                        com.miniplay.data.Reminders.schedule(applicationContext)
                        val prefs = getSharedPreferences("MiniPlaySave", MODE_PRIVATE)
                        if (splashDone && com.miniplay.ui.theme.UiPrefs.onboardingDone && android.os.Build.VERSION.SDK_INT >= 33 &&
                            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
                            !prefs.getBoolean("notif_asked", false)) {
                            prefs.edit().putBoolean("notif_asked", true).apply()
                            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    // Tüm oyunlar arasında paylaşılan tek CoinsViewModel örneği
                    val coinsVm: CoinsViewModel = viewModel()
                    val navController = rememberNavController()

                    // Ses efektlerini ve müzikleri hazırla (ayar kapalıysa çalmazlar)
                    LaunchedEffect(Unit) {
                        Sfx.init(applicationContext, coinsVm.sfxEnabled)
                        Music.init(applicationContext)
                    }
                    val musicEnabled by coinsVm.musicEnabled.collectAsState()
                    LaunchedEffect(musicEnabled) { Music.setEnabled(musicEnabled) }

                    // Açık olan ekrana göre müzik seç
                    val backStack by navController.currentBackStackEntryAsState()
                    val route = backStack?.destination?.route
                    val playingGame = backStack?.arguments?.getInt("gameId") ?: -1
                    LaunchedEffect(route, playingGame) {
                        Music.play(
                            if (route?.startsWith("play/") == true) when (playingGame) {
                                0 -> Music.Track.SPACE
                                1, 2, 5 -> Music.Track.BLOCK
                                3 -> Music.Track.G2048
                                else -> Music.Track.MENU
                            } else Music.Track.MENU
                        )
                    }

                    // Coin bakiyesi her değiştiğinde (oyun sonu, günlük ödül, satın alma) başarımları kontrol et
                    val coins by coinsVm.coins.collectAsState()
                    LaunchedEffect(coins) { Achievements.evaluate(applicationContext, coinsVm) }

                    Box(Modifier.fillMaxSize()) {
                    com.miniplay.ui.theme.PastelBackground()
                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        // Ekran geçişleri: yeni ekran sağdan hafifçe kayarak gelir, geri dönüşte tersi
                        enterTransition = { fadeIn(tween(280)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 6 } },
                        exitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(320)) { -it / 10 } },
                        popEnterTransition = { fadeIn(tween(280)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 10 } },
                        popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(320)) { it / 6 } }
                    ) {

                        composable("home") {
                            com.miniplay.ui.MainShell(
                                coinsVm = coinsVm,
                                onGameClick = { id -> navController.navigate("details/$id") },
                                onDailyClick = { navController.navigate("play/5") }
                            )
                        }

                        composable("shop") {
                            ShopScreen(coinsVm = coinsVm, onBack = { navController.popBackStack() })
                        }

                        composable("profile") {
                            com.miniplay.ui.ProfileScreen(coinsVm = coinsVm, onBack = { navController.popBackStack() })
                        }

                        composable("achievements") {
                            AchievementsScreen(coinsVm = coinsVm, onBack = { navController.popBackStack() })
                        }

                        composable(
                            route = "details/{gameId}",
                            arguments = listOf(navArgument("gameId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val gameId = backStackEntry.arguments?.getInt("gameId") ?: -1
                            GameDetailsScreen(
                                gameId = gameId,
                                onBack = { navController.popBackStack() },
                                onPlayClick = { id -> navController.navigate("play/$id") }
                            )
                        }

                        composable(
                            route = "play/{gameId}",
                            arguments = listOf(navArgument("gameId") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val gameId = backStackEntry.arguments?.getInt("gameId") ?: -1
                            val onBack: () -> Unit = { navController.popBackStack() }

                            when (gameId) {
                                0 -> SpaceWarriorScreen(coinsVm = coinsVm, onBack = onBack)
                                1 -> BlockBlastScreen(coinsVm = coinsVm, onBack = onBack)
                                2 -> com.miniplay.ui.snake.SnakeScreen(coinsVm = coinsVm, onBack = onBack)
                                5 -> BlockBlastScreen(coinsVm = coinsVm, onBack = onBack, daily = true)
                                3 -> Game2048Screen(coinsVm = coinsVm, onBack = onBack)
                                // Bilinmeyen oyun: geri dön (çizim sırasında değil, efekt içinde)
                                else -> LaunchedEffect(Unit) { onBack() }
                            }
                        }
                    }

                    // Başarım bildirimi tüm ekranların üstünde görünür
                    AchievementToastHost(Modifier.align(Alignment.TopCenter))
                    com.miniplay.ui.BadgeCelebrationHost()
                    com.miniplay.ui.CoinFlyHost(coinsVm)
                    com.miniplay.ui.LevelUpHost(coinsVm)
                    if (!splashDone) com.miniplay.ui.SplashOverlay { splashDone = true }
                    else if (!com.miniplay.ui.theme.UiPrefs.onboardingDone) com.miniplay.ui.OnboardingOverlay { com.miniplay.ui.theme.UiPrefs.finishOnboarding(applicationContext) }
                    }
                }
            }
        }
    }
}
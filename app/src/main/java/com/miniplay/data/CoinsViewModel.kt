package com.miniplay.data

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.miniplay.audio.Sfx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

class CoinsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("MiniPlaySave", Context.MODE_PRIVATE)

    // --- COIN BAKİYESİ ---
    private val _coins = MutableStateFlow(prefs.getInt(KEY_COINS, STARTING_COINS))
    val coins: StateFlow<Int> = _coins.asStateFlow()

    fun addCoins(amount: Int) {
        if (amount <= 0) return
        Sfx.play(Sfx.Sound.COIN)
        // Altın Saat (hafta sonu 22:00-23:00): tüm kazançlar iki katı
        val gained = if (GoldenHour.active()) amount * 2 else amount
        _coins.value += gained
        prefs.edit().putInt(KEY_COINS, _coins.value).apply()
    }

    fun spendCoins(amount: Int): Boolean {
        if (amount <= 0) return true
        if (_coins.value < amount) return false
        _coins.value -= amount
        prefs.edit().putInt(KEY_COINS, _coins.value).apply()
        return true
    }

    fun hasEnough(amount: Int): Boolean = _coins.value >= amount

    // --- AYARLAR ---
    private val _sfxEnabled = MutableStateFlow(prefs.getBoolean(KEY_SFX, true))
    val sfxEnabled: StateFlow<Boolean> = _sfxEnabled.asStateFlow()

    private val _vibrationEnabled = MutableStateFlow(prefs.getBoolean(KEY_VIBRATION, true))
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled.asStateFlow()

    private val _musicEnabled = MutableStateFlow(prefs.getBoolean(KEY_MUSIC, true))
    val musicEnabled: StateFlow<Boolean> = _musicEnabled.asStateFlow()

    fun setMusicEnabled(enabled: Boolean) {
        _musicEnabled.value = enabled
        prefs.edit().putBoolean(KEY_MUSIC, enabled).apply()
    }

    fun setSfxEnabled(enabled: Boolean) {
        _sfxEnabled.value = enabled
        prefs.edit().putBoolean(KEY_SFX, enabled).apply()
    }

    fun setVibrationEnabled(enabled: Boolean) {
        _vibrationEnabled.value = enabled
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    // --- GÜNLÜK GİRİŞ ÖDÜLÜ ---
    private val _canClaimDaily = MutableStateFlow(computeCanClaim())
    val canClaimDaily: StateFlow<Boolean> = _canClaimDaily.asStateFlow()

    private val _dailyStreak = MutableStateFlow(prefs.getInt(KEY_STREAK, 0))
    val dailyStreak: StateFlow<Int> = _dailyStreak.asStateFlow()

    private fun computeCanClaim(): Boolean {
        val lastClaim = prefs.getString(KEY_LAST_CLAIM, null) ?: return true
        return lastClaim != LocalDate.now().toString()
    }

    /** Bugün alınacak ödülün ne kadar olacağını, henüz almadan gösterir (önizleme). */
    fun previewDailyReward(): Int {
        val lastClaimStr = prefs.getString(KEY_LAST_CLAIM, null)
        val yesterday = LocalDate.now().minusDays(1).toString()
        val nextStreak = if (lastClaimStr == yesterday) _dailyStreak.value + 1 else 1
        val cappedStreak = minOf(nextStreak, 7)
        return 20 + (cappedStreak - 1) * 10 // 1. gün: 20, 2. gün: 30 ... 7. gün: 80
    }

    /** Günlük ödülü alır, coin ekler ve tarihi kaydeder. Zaten alınmışsa 0 döner. */
    fun claimDailyReward(): Int {
        if (!_canClaimDaily.value) return 0
        val today = LocalDate.now()
        val lastClaimStr = prefs.getString(KEY_LAST_CLAIM, null)
        val yesterday = today.minusDays(1).toString()
        val newStreak = if (lastClaimStr == yesterday) _dailyStreak.value + 1 else 1
        val cappedStreak = minOf(newStreak, 7)
        val reward = 20 + (cappedStreak - 1) * 10

        addCoins(reward)
        _dailyStreak.value = newStreak
        _canClaimDaily.value = false
        prefs.edit().putInt(KEY_STREAK, newStreak).putString(KEY_LAST_CLAIM, today.toString()).apply()
        return reward
    }

    // --- VERİLERİ SIFIRLA ---
    fun resetAll() {
        _coins.value = STARTING_COINS
        _sfxEnabled.value = true
        _musicEnabled.value = true
        _vibrationEnabled.value = true
        _dailyStreak.value = 0
        _canClaimDaily.value = true
        // Tüm oyunların kayıtları, rozetler, görevler, temalar, hangar ve rekorlar da silinir
        SaveFiles.ALL.forEach { getApplication<Application>().getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        prefs.edit().clear().commit()
    }

    companion object {
        private const val KEY_COINS = "coins"
        private const val KEY_SFX = "sfx_enabled"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
        private const val KEY_STREAK = "daily_streak"
        private const val KEY_LAST_CLAIM = "daily_last_claim"
        const val STARTING_COINS = 100
    }
}
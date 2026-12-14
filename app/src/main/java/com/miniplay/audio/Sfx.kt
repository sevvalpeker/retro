package com.miniplay.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * Uygulamanın tüm ses efektleri: yumuşak, kulağı yormayan modern sesler
 * (marimba "tok"ları, çan "tın"ları, boğuk patlamalar, hafif "pew"ler).
 *
 * Sesler uygulama açılırken kodla üretilir, önbelleğe WAV olarak yazılır ve SoundPool ile
 * düşük gecikmeyle çalınır. Ana ekrandaki "Ses efektleri" ayarı kapalıysa hiçbir ses çalmaz.
 *
 * Kullanım: herhangi bir yerden `Sfx.play(Sfx.Sound.LASER)`.
 */
object Sfx {

    enum class Sound(val volume: Float, val minGapMs: Long) {
        LASER(0.12f, 110),      // saniyede ~6 ateş → her ikisinde bir, çok hafif
        PLASMA(0.25f, 150),
        EXPLOSION(0.45f, 80),
        BIG_EXPLOSION(0.7f, 300),
        PLAYER_HIT(0.55f, 150),
        SHIELD_BLOCK(0.3f, 120),
        POWER_UP(0.5f, 100),
        PLACE(0.55f, 40),
        CLEAR(0.6f, 120),
        MOVE(0.3f, 60),
        MERGE(0.45f, 60),
        HAMMER(0.6f, 100),
        COIN(0.5f, 150),
        GAME_OVER(0.6f, 1000),
        CLICK(0.35f, 40)
    }

    private const val VERSION = 2 // ses tasarımı değişince artır → önbellek yenilenir

    private var soundPool: SoundPool? = null
    private val soundIds = IntArray(Sound.entries.size)
    private val lastPlayed = LongArray(Sound.entries.size)
    private var enabled: StateFlow<Boolean>? = null

    /** MainActivity'de bir kez çağrılır. Ses üretimi arka planda yapılır. */
    fun init(context: Context, sfxEnabled: StateFlow<Boolean>) {
        enabled = sfxEnabled
        if (soundPool != null) return

        val pool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        soundPool = pool

        val dir = File(context.applicationContext.cacheDir, "sfx").apply { mkdirs() }
        thread(name = "sfx-gen", isDaemon = true) {
            Dsp.cleanOld(dir, "_v$VERSION.wav")
            Sound.entries.forEach { s ->
                val file = File(dir, "${s.name.lowercase()}_v$VERSION.wav")
                if (!file.exists()) Dsp.writeWav(file, synth(s))
                soundIds[s.ordinal] = pool.load(file.absolutePath, 1)
            }
        }
    }

    fun play(sound: Sound) {
        if (enabled?.value == false) return
        val pool = soundPool ?: return
        val id = soundIds[sound.ordinal]
        if (id == 0) return // henüz yüklenmedi

        // Aynı ses çok sık tetiklenirse (ör. aynı anda 10 patlama) üst üste binmesin
        val now = System.currentTimeMillis()
        if (now - lastPlayed[sound.ordinal] < sound.minGapMs) return
        lastPlayed[sound.ordinal] = now

        // Küçük ton farkı: tekrar eden sesler mekanik duyulmasın
        val pitch = when (sound) {
            Sound.EXPLOSION, Sound.LASER, Sound.PLACE, Sound.MOVE -> 0.95f + Random.nextFloat() * 0.1f
            else -> 1f
        }
        pool.play(id, sound.volume, sound.volume, 1, 0, pitch)
    }

    // ---------------------------------------------------------------------
    // SES TASARIMI
    // ---------------------------------------------------------------------

    private fun synth(s: Sound): FloatArray {
        val rnd = Random(s.ordinal * 31 + 5)
        val n = { sec: Double -> Dsp.samples(sec) }
        val f = { name: String -> Dsp.freq(Dsp.midi(name)) }

        val buf: FloatArray
        when (s) {
            Sound.LASER -> {
                buf = FloatArray(n(0.12))
                Dsp.glide(buf, 0, 0.09, 900.0, 540.0, 0.6f, decay = 0.035)
                Dsp.warm(buf, 3800.0)
            }
            Sound.PLASMA -> {
                buf = FloatArray(n(0.5))
                Dsp.glide(buf, 0, 0.2, 520.0, 260.0, 0.6f, decay = 0.09)
                Dsp.glide(buf, 0, 0.2, 1040.0, 520.0, 0.2f, decay = 0.06)
                Dsp.warm(buf, 3200.0); Dsp.reverb(buf, 0.2f)
            }
            Sound.EXPLOSION -> {
                buf = FloatArray(n(0.45))
                Dsp.softNoise(buf, 0, 0.4, 0.9f, decay = 0.09, smooth = 0.08, rnd = rnd)
                Dsp.glide(buf, 0, 0.3, 150.0, 50.0, 0.7f, decay = 0.08)
                Dsp.warm(buf, 2200.0)
            }
            Sound.BIG_EXPLOSION -> {
                buf = FloatArray(n(1.6))
                Dsp.softNoise(buf, 0, 1.1, 1.0f, decay = 0.3, smooth = 0.05, rnd = rnd)
                Dsp.glide(buf, 0, 0.9, 110.0, 34.0, 0.8f, decay = 0.28)
                Dsp.warm(buf, 1800.0); Dsp.reverb(buf, 0.3f)
            }
            Sound.PLAYER_HIT -> {
                buf = FloatArray(n(0.3))
                Dsp.glide(buf, 0, 0.24, 320.0, 140.0, 0.7f, decay = 0.07)
                Dsp.softNoise(buf, 0, 0.12, 0.3f, decay = 0.03, smooth = 0.15, rnd = rnd)
                Dsp.warm(buf, 2800.0)
            }
            Sound.SHIELD_BLOCK -> {
                buf = FloatArray(n(0.8))
                Dsp.bell(buf, 0, f("G6"), 0.5f, decay = 0.22)
                Dsp.bell(buf, 0, f("C7"), 0.22f, decay = 0.18)
                Dsp.reverb(buf, 0.25f)
            }
            Sound.POWER_UP -> {
                buf = FloatArray(n(1.2))
                listOf("C6", "E6", "G6", "C7").forEachIndexed { i, note -> Dsp.bell(buf, n(0.06 * i), f(note), 0.4f, decay = 0.35) }
                Dsp.reverb(buf, 0.3f)
            }
            Sound.PLACE -> {
                buf = FloatArray(n(0.35))
                Dsp.marimba(buf, 0, f("G3"), 0.7f, decay = 0.11)
                Dsp.marimba(buf, 0, f("D4"), 0.18f, decay = 0.07)
                Dsp.softNoise(buf, 0, 0.02, 0.15f, decay = 0.006, smooth = 0.3, rnd = rnd)
                Dsp.warm(buf, 3500.0)
            }
            Sound.CLEAR -> {
                buf = FloatArray(n(1.4))
                listOf("C6", "E6", "G6", "B6", "E7").forEachIndexed { i, note -> Dsp.bell(buf, n(0.045 * i), f(note), 0.32f, decay = 0.45) }
                Dsp.marimba(buf, 0, f("C4"), 0.4f, decay = 0.2)
                Dsp.reverb(buf, 0.35f)
            }
            Sound.MOVE -> {
                buf = FloatArray(n(0.15))
                Dsp.softNoise(buf, 0, 0.12, 0.3f, decay = 0.03, smooth = 0.06, rnd = rnd)
                Dsp.marimba(buf, 0, f("C4"), 0.12f, decay = 0.05)
                Dsp.warm(buf, 2500.0)
            }
            Sound.MERGE -> {
                buf = FloatArray(n(0.6))
                Dsp.marimba(buf, 0, f("E5"), 0.6f, decay = 0.18)
                Dsp.marimba(buf, 0, f("B5"), 0.18f, decay = 0.12)
                Dsp.reverb(buf, 0.15f)
            }
            Sound.HAMMER -> {
                buf = FloatArray(n(0.35))
                Dsp.marimba(buf, 0, f("A2"), 0.8f, decay = 0.1)
                Dsp.softNoise(buf, 0, 0.05, 0.35f, decay = 0.015, smooth = 0.2, rnd = rnd)
                Dsp.warm(buf, 2600.0)
            }
            Sound.COIN -> {
                buf = FloatArray(n(0.9))
                Dsp.bell(buf, 0, f("B5"), 0.45f, decay = 0.18)
                Dsp.bell(buf, n(0.07), f("E6"), 0.45f, decay = 0.3)
                Dsp.reverb(buf, 0.2f)
            }
            Sound.GAME_OVER -> {
                buf = FloatArray(n(2.4))
                listOf("E5", "C5", "A4", "F4").forEachIndexed { i, note -> Dsp.ePiano(buf, n(0.22 * i), f(note), 0.35f, decay = 0.9) }
                Dsp.reverb(buf, 0.4f)
            }
            Sound.CLICK -> {
                buf = FloatArray(n(0.1))
                Dsp.marimba(buf, 0, f("C6"), 0.4f, decay = 0.03)
            }
        }
        Dsp.normalize(buf, 0.85f)
        Dsp.fadeEdges(buf)
        return buf
    }
}

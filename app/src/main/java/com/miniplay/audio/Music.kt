package com.miniplay.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * Arka plan müzikleri: sakin, modern "chill / lo-fi" tarzı.
 *
 * Her parça uygulama ilk açıldığında kodla bestelenir (elektrikli piyano, pad, çan, marimba,
 * yumuşak bas ve hafif davul + oda yankısı), önbelleğe WAV olarak yazılır ve döngüde çalınır.
 * Dışarıdan dosya yok, telif sorunu yok. Ekran değiştikçe yumuşak geçişle değişir;
 * uygulama arka plana atılınca durur.
 */
object Music {

    enum class Track { MENU, SPACE, BLOCK, G2048 }

    private const val VOLUME = 0.32f
    private const val VERSION = 2 // Besteyi değiştirirsen artır ki önbellekteki eski dosyalar yenilensin

    private val main = Handler(Looper.getMainLooper())
    private val files = mutableMapOf<Track, File>()
    private var player: MediaPlayer? = null
    private var playingTrack: Track? = null
    private var wantedTrack: Track? = null
    private var enabled = true
    private var appInForeground = true
    private var started = false

    // ---------------------------------------------------------------------
    // DIŞ ARAYÜZ (hepsi ana iş parçacığından çağrılır)
    // ---------------------------------------------------------------------

    fun init(context: Context) {
        if (started) return
        started = true
        val dir = File(context.applicationContext.cacheDir, "music").apply { mkdirs() }
        thread(name = "music-gen", isDaemon = true, priority = Thread.MIN_PRIORITY) {
            Dsp.cleanOld(dir, "_v$VERSION.wav")
            // Önce menü parçası hazırlansın ki açılışta hemen çalsın
            listOf(Track.MENU, Track.SPACE, Track.BLOCK, Track.G2048).forEach { t ->
                val f = File(dir, "${t.name.lowercase()}_v$VERSION.wav")
                if (!f.exists()) Dsp.writeWav(f, compose(t))
                main.post { files[t] = f; refresh() }
            }
        }
    }

    /** Bu ekranda çalması gereken parça. */
    fun play(track: Track) { wantedTrack = track; refresh() }

    fun setEnabled(on: Boolean) { enabled = on; refresh() }
    fun onAppForeground() { appInForeground = true; refresh() }
    fun onAppBackground() { appInForeground = false; refresh() }

    private fun refresh() {
        val target = wantedTrack?.takeIf { enabled && appInForeground }
        if (target == null) { player?.pause(); return }

        if (target == playingTrack && player != null) {
            if (player?.isPlaying == false) player?.start()
            return
        }
        val file = files[target] ?: return // henüz bestelenmedi; hazır olunca refresh tekrar çağrılır
        fadeOutAndRelease(player)
        player = try {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(file.absolutePath)
                isLooping = true
                prepare()
                setVolume(0f, 0f)
                start()
            }
        } catch (e: Exception) { null }
        playingTrack = target
        fadeIn(player)
    }

    private fun fadeIn(mp: MediaPlayer?) {
        mp ?: return
        var step = 0
        main.post(object : Runnable {
            override fun run() {
                if (player !== mp) return
                step++
                val v = VOLUME * (step / 20f).coerceAtMost(1f)
                try { mp.setVolume(v, v) } catch (_: Exception) { return }
                if (step < 20) main.postDelayed(this, 50)
            }
        })
    }

    private fun fadeOutAndRelease(mp: MediaPlayer?) {
        mp ?: return
        var step = 12
        main.post(object : Runnable {
            override fun run() {
                step--
                val v = VOLUME * (step / 12f)
                try { mp.setVolume(v, v) } catch (_: Exception) {}
                if (step > 0) main.postDelayed(this, 35) else try { mp.release() } catch (_: Exception) {}
            }
        })
    }

    // ---------------------------------------------------------------------
    // BESTELER
    // ---------------------------------------------------------------------

    private class Chord(val root: Int, val intervals: IntArray) { val tones get() = intervals.map { root + it } }
    private fun maj7(r: String) = Chord(Dsp.midi(r), intArrayOf(0, 4, 7, 11))
    private fun m7(r: String) = Chord(Dsp.midi(r), intArrayOf(0, 3, 7, 10))
    private fun dom7(r: String) = Chord(Dsp.midi(r), intArrayOf(0, 4, 7, 10))
    private fun add9(r: String) = Chord(Dsp.midi(r), intArrayOf(0, 4, 7, 14))
    private fun sus2(r: String) = Chord(Dsp.midi(r), intArrayOf(0, 2, 7, 12))

    private enum class Voice { BELL, EPIANO, MARIMBA }
    private enum class Comp { PAD_STABS, EP_ARP, MARIMBA_ARP }
    private enum class BassStyle { WHOLE, ROOT_FIFTH, PULSE }

    private class Spec(
        val bpm: Int,
        val chords: List<Chord>,        // her ölçü için bir akor (8 ölçü)
        val lead: String,               // 8'lik notalar: "E5 - G5 ." ("-" uzat, "." sus)
        val leadVoice: Voice,
        val leadVol: Float,
        val comp: Comp,
        val bass: BassStyle,
        val kick: String, val rim: String, val shaker: String, // 16'lık davul kalıbı ("x" vur)
        val reverb: Float,
        val warmHz: Double
    )

    private fun spec(t: Track): Spec = when (t) {
        // Menü: sabah kahvesi havasında ambient (Do majör)
        Track.MENU -> Spec(
            bpm = 72,
            chords = listOf(maj7("C3"), m7("A2"), maj7("F2"), add9("G2"), maj7("C3"), m7("A2"), maj7("F2"), sus2("G2")),
            lead = "E5 - - - G5 - - - | C5 - - - - - E5 - | A4 - - - C5 - - - | B4 - - - D5 - - - | " +
                   "E5 - G5 - B5 - - - | A5 - - - G5 - E5 - | F5 - - - E5 - C5 - | D5 - - - - - - -",
            leadVoice = Voice.BELL, leadVol = 0.12f, comp = Comp.PAD_STABS, bass = BassStyle.WHOLE,
            kick = "x.........x.....", rim = "................", shaker = "....x.......x...",
            reverb = 0.42f, warmHz = 5200.0
        )
        // Space Warrior: sakin ama ilerleyen "chill synthwave" (La minör)
        Track.SPACE -> Spec(
            bpm = 96,
            chords = listOf(m7("A2"), maj7("F2"), maj7("C3"), add9("G2"), m7("A2"), maj7("F2"), maj7("C3"), add9("G2")),
            lead = "A4 - C5 - E5 - D5 C5 | A4 - - - - - G4 - | E5 - D5 - C5 - G4 - | B4 - - - D5 - - - | " +
                   "A5 - G5 - E5 - D5 - | C5 - - - E5 - - - | G5 - E5 - C5 - D5 - | B4 - - - - - - -",
            leadVoice = Voice.EPIANO, leadVol = 0.13f, comp = Comp.EP_ARP, bass = BassStyle.PULSE,
            kick = "x.......x.......", rim = "....x.......x...", shaker = "..x...x...x...x.",
            reverb = 0.32f, warmHz = 6000.0
        )
        // Block Blaster: rüya gibi, hafif neşeli pop (Do majör, IV-V-iii-vi)
        Track.BLOCK -> Spec(
            bpm = 90,
            chords = listOf(maj7("F2"), add9("G2"), m7("E2"), m7("A2"), maj7("F2"), add9("G2"), m7("E2"), m7("A2")),
            lead = "A4 C5 E5 - C5 - A4 - | B4 D5 G5 - D5 - B4 - | G4 B4 E5 - B4 - G4 - | A4 C5 E5 - - - - - | " +
                   "C5 - E5 - A5 - G5 - | D5 - G5 - B5 - A5 - | G5 - E5 - D5 - B4 - | C5 - - - - - - -",
            leadVoice = Voice.MARIMBA, leadVol = 0.15f, comp = Comp.MARIMBA_ARP, bass = BassStyle.ROOT_FIFTH,
            kick = "x.......x.x.....", rim = "....x.......x...", shaker = "x.x.x.x.x.x.x.x.",
            reverb = 0.30f, warmHz = 6000.0
        )
        // 2048: ders çalışma tadında lo-fi (Re dorian)
        Track.G2048 -> Spec(
            bpm = 74,
            chords = listOf(m7("D3"), dom7("G2"), maj7("C3"), m7("A2"), m7("D3"), dom7("G2"), maj7("C3"), m7("A2")),
            lead = "A4 - - - F4 - - - | B4 - - - G4 - D5 - | E5 - - - - - D5 C5 | C5 - - - A4 - - - | " +
                   "D5 - F5 - E5 - D5 - | B4 - D5 - - - G4 - | G4 - E4 - G4 - B4 - | A4 - - - - - - -",
            leadVoice = Voice.EPIANO, leadVol = 0.14f, comp = Comp.PAD_STABS, bass = BassStyle.ROOT_FIFTH,
            kick = "x......x..x.....", rim = "....x.......x...", shaker = "..x...x...x...x.",
            reverb = 0.36f, warmHz = 4200.0
        )
    }

    private fun compose(t: Track): FloatArray {
        val s = spec(t)
        val stepLen = (Dsp.RATE * 60.0 / s.bpm / 4).toInt() // 16'lık nota süresi (örnek sayısı)
        val barLen = stepLen * 16
        val loopLen = barLen * s.chords.size
        val tail = Dsp.samples(3.0)                          // döngü sonunda taşan sesler (yankı dahil) başa sarılır
        val buf = FloatArray(loopLen + tail)
        val rnd = Random(t.ordinal + 11)

        s.chords.forEachIndexed { bar, chord ->
            val barStart = bar * barLen
            val tones = chord.tones

            // --- PAD: her ölçünün altında yumuşak bir akor halısı ---
            tones.forEach { n -> Dsp.pad(buf, barStart, barLen, Dsp.freq(n + 12), 0.045f) }

            // --- EŞLİK ---
            when (s.comp) {
                Comp.PAD_STABS -> for (pos in listOf(0, 6, 10)) tones.forEach { n ->
                    Dsp.ePiano(buf, barStart + pos * stepLen, Dsp.freq(n + 12), if (pos == 0) 0.06f else 0.035f, decay = 1.4)
                }
                Comp.EP_ARP -> {
                    val pattern = tones.map { it + 12 } + tones.map { it + 24 }.take(2)
                    for (e in 0 until 8) Dsp.ePiano(buf, barStart + e * 2 * stepLen, Dsp.freq(pattern[e % pattern.size]), 0.05f, decay = 0.7)
                }
                Comp.MARIMBA_ARP -> {
                    val pattern = tones.map { it + 24 } + tones.map { it + 24 }.reversed().drop(1).dropLast(1)
                    for (e in 0 until 8) Dsp.marimba(buf, barStart + e * 2 * stepLen, Dsp.freq(pattern[e % pattern.size]), 0.05f, decay = 0.35)
                }
            }

            // --- BAS ---
            val root = chord.root - 12
            when (s.bass) {
                BassStyle.WHOLE -> Dsp.bass(buf, barStart, barLen - stepLen, Dsp.freq(root), 0.24f)
                BassStyle.ROOT_FIFTH -> {
                    Dsp.bass(buf, barStart, 7 * stepLen, Dsp.freq(root), 0.24f)
                    Dsp.bass(buf, barStart + 8 * stepLen, 7 * stepLen, Dsp.freq(root + 7), 0.20f)
                }
                BassStyle.PULSE -> for (e in 0 until 8) Dsp.bass(buf, barStart + e * 2 * stepLen, stepLen + stepLen / 2, Dsp.freq(root), if (e % 2 == 0) 0.22f else 0.15f)
            }

            // --- DAVUL (hafif) ---
            for (step in 0 until 16) {
                val pos = barStart + step * stepLen
                if (s.kick[step] == 'x') Dsp.kick(buf, pos, 0.42f)
                if (s.rim[step] == 'x') Dsp.rim(buf, pos, 0.07f, rnd)
                if (s.shaker[step] == 'x') Dsp.shaker(buf, pos + rnd.nextInt(0, stepLen / 10 + 1), if (step % 4 == 0) 0.06f else 0.04f, rnd)
            }
        }

        // --- MELODİ ---
        parseLead(s.lead).forEach { (startEighth, lengthEighths, note) ->
            val pos = startEighth * 2 * stepLen
            val hz = Dsp.freq(note)
            when (s.leadVoice) {
                Voice.BELL -> Dsp.bell(buf, pos, hz, s.leadVol, decay = 0.5 + lengthEighths * 0.25)
                Voice.EPIANO -> Dsp.ePiano(buf, pos, hz, s.leadVol, decay = 0.6 + lengthEighths * 0.3)
                Voice.MARIMBA -> Dsp.marimba(buf, pos, hz, s.leadVol, decay = 0.35 + lengthEighths * 0.05)
            }
        }

        // Sıcaklık + oda yankısı, sonra taşan kuyruğu başa ekleyerek kesintisiz döngü
        Dsp.warm(buf, s.warmHz)
        Dsp.reverb(buf, s.reverb)
        for (i in 0 until tail) buf[i] += buf[loopLen + i]
        val out = buf.copyOf(loopLen)
        Dsp.normalize(out, 0.8f)
        return out
    }

    /** "E5 - G5 ." → (başlangıç 8'liği, uzunluk 8'lik, midi nota) listesi. */
    private fun parseLead(text: String): List<Triple<Int, Int, Int>> {
        val tokens = text.replace("|", " ").split(" ").filter { it.isNotBlank() }
        val notes = mutableListOf<Triple<Int, Int, Int>>()
        tokens.forEachIndexed { i, tok ->
            when (tok) {
                "-" -> if (notes.isNotEmpty() && notes.last().first + notes.last().second == i) {
                    val l = notes.removeAt(notes.lastIndex); notes.add(Triple(l.first, l.second + 1, l.third))
                }
                "." -> {}
                else -> notes.add(Triple(i, 1, Dsp.midi(tok)))
            }
        }
        return notes
    }
}

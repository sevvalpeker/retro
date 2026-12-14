package com.miniplay.audio

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Yumuşak, "relax" tınılar için küçük ses sentezi araç kutusu (müzik ve efektler ortak kullanır).
 * Sert kare dalgalar yerine: sinüs, FM elektrikli piyano, çan/marimba, pad, yumuşak bas, hafif davul,
 * sıcaklık veren alçak geçiren filtre ve oda yankısı (reverb).
 */
internal object Dsp {
    const val RATE = 32000
    private const val TWO_PI = 2 * PI

    fun freq(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun midi(name: String): Int {
        val m = Regex("([A-G])(#|b)?(-?\\d)").matchEntire(name) ?: error("Nota okunamadı: $name")
        val base = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)[m.groupValues[1][0]]!!
        val acc = when (m.groupValues[2]) { "#" -> 1; "b" -> -1; else -> 0 }
        return (m.groupValues[3].toInt() + 1) * 12 + base + acc
    }

    fun samples(seconds: Double) = (seconds * RATE).toInt()

    private inline fun render(buf: FloatArray, start: Int, length: Int, sample: (i: Int, t: Double) -> Double) {
        for (i in 0 until length) {
            val idx = start + i
            if (idx < 0) continue
            if (idx >= buf.size) break
            buf[idx] += sample(i, i.toDouble() / RATE).toFloat()
        }
    }

    /** Kısa yumuşak başlangıç (tık sesini önler). */
    private fun attack(t: Double, a: Double) = if (t < a) t / a else 1.0

    // ------------------------------------------------------------------ ENSTRÜMANLAR

    /** Elektrikli piyano (Rhodes benzeri, FM). Sıcak ve yumuşak. */
    fun ePiano(buf: FloatArray, start: Int, hz: Double, vol: Float, decay: Double = 1.6) {
        val len = samples(decay * 2.2)
        render(buf, start, len) { _, t ->
            val index = 1.3 * exp(-t * 5.0) + 0.15                 // vuruşta parlak, sonra yumuşar
            val mod = sin(TWO_PI * hz * t) * index
            val tine = sin(TWO_PI * hz * 7.0 * t) * 0.04 * exp(-t * 30) // hafif "tın" vuruşu
            (sin(TWO_PI * hz * t + mod) * 0.8 + sin(TWO_PI * hz * 2 * t) * 0.12 + tine) *
                vol * attack(t, 0.004) * exp(-t / decay)
        }
    }

    /** Çan / müzik kutusu: berrak ve tatlı. */
    fun bell(buf: FloatArray, start: Int, hz: Double, vol: Float, decay: Double = 1.1) {
        render(buf, start, samples(decay * 3)) { _, t ->
            (sin(TWO_PI * hz * t) + 0.35 * sin(TWO_PI * hz * 2.0 * t) * exp(-t * 3) + 0.12 * sin(TWO_PI * hz * 3.01 * t) * exp(-t * 6)) *
                vol * attack(t, 0.003) * exp(-t / decay)
        }
    }

    /** Marimba: tahta, yuvarlak tını. */
    fun marimba(buf: FloatArray, start: Int, hz: Double, vol: Float, decay: Double = 0.45) {
        render(buf, start, samples(decay * 4)) { _, t ->
            (sin(TWO_PI * hz * t) + 0.25 * sin(TWO_PI * hz * 3.93 * t) * exp(-t * 18)) *
                vol * attack(t, 0.002) * exp(-t / decay)
        }
    }

    /** Pad: hafif detune edilmiş yumuşak katmanlar, yavaş açılır-kapanır. */
    fun pad(buf: FloatArray, start: Int, length: Int, hz: Double, vol: Float) {
        val att = 0.5; val rel = 0.8
        val total = length + samples(rel)
        val lenSec = length.toDouble() / RATE
        render(buf, start, total) { _, t ->
            val env = when { t < att -> t / att; t < lenSec -> 1.0; else -> 1.0 - (t - lenSec) / rel }.coerceIn(0.0, 1.0)
            val s = sin(TWO_PI * hz * 0.997 * t) + sin(TWO_PI * hz * 1.003 * t) + 0.3 * sin(TWO_PI * hz * 2.0 * t + 0.5 * sin(TWO_PI * 0.3 * t))
            s * 0.4 * vol * env
        }
    }

    /** Yumuşak bas (sinüs + biraz ikinci harmonik). */
    fun bass(buf: FloatArray, start: Int, length: Int, hz: Double, vol: Float) {
        val rel = 0.12
        val lenSec = length.toDouble() / RATE
        render(buf, start, length + samples(rel)) { _, t ->
            val env = (if (t < lenSec) 1.0 else 1.0 - (t - lenSec) / rel).coerceIn(0.0, 1.0) * attack(t, 0.01) * (0.75 + 0.25 * exp(-t * 4))
            (sin(TWO_PI * hz * t) + 0.18 * sin(TWO_PI * hz * 2 * t)) * vol * env
        }
    }

    /** Yumuşak tok kick. */
    fun kick(buf: FloatArray, start: Int, vol: Float) {
        var phase = 0.0
        render(buf, start, samples(0.3)) { _, t ->
            phase += (48 + 70 * exp(-t * 35)) / RATE
            sin(TWO_PI * phase) * exp(-t * 11) * vol
        }
    }

    /** Hafif "rim" vuruşu (sert snare yerine). */
    fun rim(buf: FloatArray, start: Int, vol: Float, rnd: Random) {
        var lp = 0.0
        render(buf, start, samples(0.09)) { _, t ->
            lp += 0.35 * ((rnd.nextDouble() * 2 - 1) - lp)
            (lp * 0.6 + sin(TWO_PI * 820 * t) * 0.5) * exp(-t * 45) * vol
        }
    }

    /** Çok hafif shaker (tiz ama yumuşak; cızırtı yapmaz). */
    fun shaker(buf: FloatArray, start: Int, vol: Float, rnd: Random) {
        var lp = 0.0; var prev = 0.0
        render(buf, start, samples(0.06)) { _, t ->
            val n = rnd.nextDouble() * 2 - 1
            lp += 0.5 * (n - lp)                // önce yumuşat
            val bp = lp - prev; prev = lp        // sonra en alt frekansları at
            val env = (t / 0.01).coerceAtMost(1.0) * exp(-t * 55)
            bp * env * vol
        }
    }

    /** Frekansı kayan sinüs (yumuşak "pew", "vuuh" efektleri için). */
    fun glide(buf: FloatArray, start: Int, seconds: Double, fromHz: Double, toHz: Double, vol: Float, decay: Double) {
        var phase = 0.0
        val n = samples(seconds)
        render(buf, start, n) { i, t ->
            val f = fromHz + (toHz - fromHz) * (i.toDouble() / n)
            phase += f / RATE
            val release = ((n - i).toDouble() / samples(0.01)).coerceAtMost(1.0)
            sin(TWO_PI * phase) * vol * attack(t, 0.004) * exp(-t / decay) * release
        }
    }

    /** Boğuk, yumuşak gürültü (patlama gövdesi, hışırtı). */
    fun softNoise(buf: FloatArray, start: Int, seconds: Double, vol: Float, decay: Double, smooth: Double, rnd: Random) {
        var lp1 = 0.0; var lp2 = 0.0
        render(buf, start, samples(seconds)) { _, t ->
            lp1 += smooth * ((rnd.nextDouble() * 2 - 1) - lp1)
            lp2 += smooth * (lp1 - lp2)                       // iki kat yumuşatma → cızırtısız
            lp2 * 3.0 * vol * attack(t, 0.005) * exp(-t / decay)
        }
    }

    // ------------------------------------------------------------------ İŞLEME

    /** Alçak geçiren filtre: sesi ısıtır, tiz sertliği alır. */
    fun warm(buf: FloatArray, cutoffHz: Double) {
        val a = (TWO_PI * cutoffHz / RATE).let { it / (it + 1) }.toFloat()
        var y = 0f
        for (i in buf.indices) { y += a * (buf[i] - y); buf[i] = y }
    }

    /** Oda yankısı (Freeverb benzeri: 4 tarak + 2 tüm-geçiren filtre). [wet] 0..1 */
    fun reverb(buf: FloatArray, wet: Float, room: Float = 0.84f, damp: Float = 0.35f) {
        val scale = RATE / 44100.0
        val combLens = intArrayOf(1116, 1188, 1277, 1356).map { (it * scale).toInt() }
        val apLens = intArrayOf(556, 441).map { (it * scale).toInt() }
        val combs = combLens.map { FloatArray(it) }; val combIdx = IntArray(4); val store = FloatArray(4)
        val aps = apLens.map { FloatArray(it) }; val apIdx = IntArray(2)
        for (i in buf.indices) {
            val input = buf[i] * 0.2f
            var out = 0f
            for (c in 0 until 4) {
                val cb = combs[c]; val y = cb[combIdx[c]]
                store[c] = y * (1 - damp) + store[c] * damp
                cb[combIdx[c]] = input + store[c] * room
                combIdx[c] = (combIdx[c] + 1) % cb.size
                out += y
            }
            for (a in 0 until 2) {
                val ab = aps[a]; val bo = ab[apIdx[a]]
                val o = -out + bo
                ab[apIdx[a]] = out + bo * 0.5f
                apIdx[a] = (apIdx[a] + 1) % ab.size
                out = o
            }
            buf[i] = buf[i] * (1 - wet * 0.4f) + out * wet
        }
    }

    /** Tepe seviyesini [peak]'e getirir (bozulmasız, yumuşak ses). */
    fun normalize(buf: FloatArray, peak: Float) {
        val max = buf.maxOf { abs(it) }.coerceAtLeast(0.0001f)
        val g = peak / max
        for (i in buf.indices) buf[i] *= g
    }

    /** Başında/sonunda tık olmasın diye kısa açılış-kapanış. */
    fun fadeEdges(buf: FloatArray, seconds: Double = 0.004) {
        val n = samples(seconds).coerceAtMost(buf.size / 2)
        for (i in 0 until n) { val g = i.toFloat() / n; buf[i] *= g; buf[buf.size - 1 - i] *= g }
    }

    fun writeWav(file: File, samples: FloatArray) {
        val dataSize = samples.size * 2
        val bb = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + dataSize); bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()); bb.putInt(16); bb.putShort(1); bb.putShort(1)
        bb.putInt(RATE); bb.putInt(RATE * 2); bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(dataSize)
        samples.forEach { bb.putShort((it.coerceIn(-1f, 1f) * 32000).toInt().toShort()) }
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { it.write(bb.array()) }
        tmp.renameTo(file) // yarım yazılmış dosya önbellekte kalmasın
    }

    /** Eski sürüm önbellek dosyalarını sil (yer kaplamasın). */
    fun cleanOld(dir: File, keepSuffix: String) {
        dir.listFiles()?.forEach { if (!it.name.endsWith(keepSuffix)) it.delete() }
    }
}

package com.fitcrat.app.video

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Estilos das trilhas do vídeo. */
enum class MusicStyle(private val labelPt: String, val emoji: String) {
    Energetic(trKey("Energético"), "⚡"),
    Upbeat(trKey("Animado"), "😄"),
    Chill(trKey("Relaxante"), "🌿"),
    Epic(trKey("Épico"), "🏔️");

    val label get() = tr(labelPt)
}

/**
 * Trilha composta pelo próprio app (sintetizada no aparelho): não usa gravação de ninguém,
 * então pode ser usada e postada à vontade, sem direitos autorais.
 */
data class MusicTrack(
    val id: String,
    val name: String,
    val style: MusicStyle,
    val bpm: Int,
    /** Nota MIDI da tônica (ex.: 57 = Lá). */
    val root: Int,
    val minor: Boolean,
    /** Graus da escala (0 = tônica), um acorde por compasso. */
    val progression: List<Int>,
    val seed: Int,
    val color1: Long,
    val color2: Long,
)

object MusicLibrary {
    val tracks get() = listOf(
        MusicTrack("arrancada", tr("Arrancada"), MusicStyle.Energetic, 128, 57, true, listOf(0, 5, 2, 6), 11, 0xFFFF6B00, 0xFFE11D48),
        MusicTrack("sprint", tr("Sprint Final"), MusicStyle.Energetic, 136, 53, true, listOf(0, 3, 5, 4), 23, 0xFFDC2626, 0xFF7C3AED),
        MusicTrack("domingo", tr("Domingo de Sol"), MusicStyle.Upbeat, 112, 60, false, listOf(0, 4, 5, 3), 31, 0xFFF59E0B, 0xFFF97316),
        MusicTrack("rua_livre", tr("Rua Livre"), MusicStyle.Upbeat, 118, 55, false, listOf(0, 5, 3, 4), 47, 0xFF06B6D4, 0xFF22C55E),
        MusicTrack("brisa", tr("Brisa"), MusicStyle.Chill, 78, 53, false, listOf(0, 5, 3, 4), 53, 0xFF34D399, 0xFF0EA5E9),
        MusicTrack("amanhecer", tr("Amanhecer"), MusicStyle.Chill, 70, 52, true, listOf(0, 5, 3, 6), 67, 0xFFA78BFA, 0xFFF472B6),
        MusicTrack("cume", tr("Cume"), MusicStyle.Epic, 92, 50, true, listOf(0, 5, 2, 6), 71, 0xFF1E3A8A, 0xFF0F766E),
        MusicTrack("conquista", tr("Conquista"), MusicStyle.Epic, 100, 48, true, listOf(0, 5, 6, 4), 89, 0xFF92400E, 0xFF1F2937),
    )

    fun byId(id: String?) = tracks.firstOrNull { it.id == id }
}

/** Sintetizador simples (bateria, baixo, acordes, arpejo e melodia) que gera PCM 16 bits mono. */
object MusicSynth {
    const val SR = 44100

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)

    fun render(track: MusicTrack, seconds: Double): ShortArray {
        val n = (seconds * SR).toInt().coerceAtLeast(SR)
        val dry = FloatArray(n)
        val wet = FloatArray(n) // vai para o eco
        val g = Gen(dry, wet, Random(track.seed))
        val step = 60.0 / track.bpm / 4 // semicolcheia
        val bar = step * 16
        val bars = (seconds / bar).toInt() + 1
        val scale = if (track.minor) MINOR else MAJOR

        fun note(deg: Int, octave: Int = 0): Int {
            val o = Math.floorDiv(deg, 7); val d = Math.floorMod(deg, 7)
            return track.root + scale[d] + 12 * (o + octave)
        }
        fun chord(deg: Int, seventh: Boolean = false) =
            listOf(note(deg), note(deg + 2), note(deg + 4)) + if (seventh) listOf(note(deg + 6)) else emptyList()

        for (b in 0 until bars) {
            val t0 = b * bar
            val deg = track.progression[b % track.progression.size]
            val intro = b < 2
            val motif = Random(track.seed * 31 + (b % 4))
            when (track.style) {
                MusicStyle.Energetic -> {
                    for (s in 0 until 16) {
                        val t = t0 + s * step
                        if (!intro && s % 4 == 0) g.kick(t, 1.0f)
                        if (!intro && (s == 4 || s == 12)) g.clap(t, 0.55f)
                        if (s % 4 == 2) g.hat(t, 0.28f, open = true)
                        g.hat(t, if (s % 2 == 0) 0.12f else 0.08f, open = false)
                        // baixo nos contratempos, oitava alternando
                        if (s % 4 != 0) g.tone(t, step * 0.9, freq(note(deg, -2) + if (s % 4 == 2) 12 else 0), 0.30f, Wave.Saw, 0.003, 0.05, 700.0, pluck = true)
                        // arpejo em semicolcheias
                        val c = chord(deg)
                        val arpNote = c[(s + b) % c.size] + 12
                        g.tone(t, step * 0.8, freq(arpNote), if (intro) 0.07f else 0.10f, Wave.Square, 0.002, 0.04, if (intro) 1200.0 else 2600.0, pluck = true, send = 0.5f)
                    }
                    chord(deg).forEach { m -> g.pad(t0, bar, freq(m), 0.05f) }
                }
                MusicStyle.Upbeat -> {
                    val kick = "x.....x...x....."
                    for (s in 0 until 16) {
                        val t = t0 + s * step
                        if (!intro && kick[s] == 'x') g.kick(t, 0.9f)
                        if (!intro && (s == 4 || s == 12)) g.snare(t, 0.5f)
                        if (s % 2 == 0) g.hat(t, 0.10f, open = false)
                        if (s % 2 == 0) g.tone(t, step * 1.7, freq(note(deg, -2) + if (s % 8 == 6) 7 else 0), 0.28f, Wave.Triangle, 0.004, 0.08, 900.0, pluck = true)
                        // acordes curtos nos contratempos
                        if (s % 4 == 2) chord(deg).forEach { m -> g.tone(t, step * 1.2, freq(m + 12), 0.06f, Wave.Saw, 0.003, 0.06, 2400.0, pluck = true, send = 0.3f) }
                    }
                    // melodia de sino (pentatônica sobre o acorde), repete a cada 4 compassos
                    if (!intro) for (e in 0 until 8) {
                        if (motif.nextFloat() < 0.3f) continue
                        val m = chord(deg)[motif.nextInt(3)] + 24
                        g.bell(t0 + e * step * 2, step * 3, freq(m), 0.09f)
                    }
                }
                MusicStyle.Chill -> {
                    val swing = step * 0.18
                    for (s in 0 until 16) {
                        val t = t0 + s * step + if (s % 2 == 1) swing else 0.0
                        if (!intro && (s == 0 || s == 7 || s == 10)) g.kick(t, 0.6f, soft = true)
                        if (!intro && (s == 4 || s == 12)) g.snare(t, 0.22f, soft = true)
                        if (s % 2 == 0) g.hat(t, 0.05f, open = false)
                    }
                    // piano elétrico com sétima, segurado o compasso todo
                    chord(deg, seventh = true).forEach { m -> g.keys(t0, bar * 0.95, freq(m), 0.07f) }
                    g.tone(t0, bar * 0.45, freq(note(deg, -2)), 0.25f, Wave.Sine, 0.01, 0.2, 400.0)
                    g.tone(t0 + bar * 0.5, bar * 0.45, freq(note(deg + 4, -2)), 0.20f, Wave.Sine, 0.01, 0.2, 400.0)
                    if (!intro) for (e in 0 until 4) {
                        if (motif.nextFloat() < 0.45f) continue
                        val m = chord(deg)[motif.nextInt(3)] + 12
                        g.bell(t0 + e * step * 4 + step, step * 5, freq(m), 0.05f)
                    }
                }
                MusicStyle.Epic -> {
                    for (s in 0 until 16) {
                        val t = t0 + s * step
                        if (!intro && (s == 0 || s == 10)) g.kick(t, 1.0f)
                        if (!intro && s == 8) g.snare(t, 0.6f)
                        if (!intro && (s == 6 || s == 7 || s == 14)) g.tom(t, if (s == 14) 90.0 else 120.0, 0.45f)
                        // ostinato em colcheias
                        if (s % 2 == 0) {
                            val c = chord(deg)
                            g.tone(t, step * 1.6, freq(c[(s / 2) % 3] + 12), 0.08f, Wave.Triangle, 0.004, 0.1, 1800.0, pluck = true, send = 0.6f)
                        }
                    }
                    chord(deg).forEach { m -> g.pad(t0, bar, freq(m), 0.07f, attack = 0.35) }
                    g.tone(t0, bar, freq(note(deg, -2)), 0.22f, Wave.Saw, 0.08, 0.3, 300.0)
                    if (b % 4 == 2) g.crash(t0, 0.25f)
                }
            }
        }
        return master(dry, wet, step * 3)
    }

    private fun freq(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    /** Eco no envio, compressão suave, normalização e fades. */
    private fun master(dry: FloatArray, wet: FloatArray, echoSec: Double): ShortArray {
        val d = (echoSec * SR).toInt()
        for (i in d until wet.size) wet[i] += wet[i - d] * 0.38f
        val n = dry.size
        val mix = FloatArray(n) { dry[it] + wet[it] * 0.55f }
        var peak = 1e-6f
        for (i in 0 until n) { val v = tanh(mix[i] * 1.4f); mix[i] = v; peak = max(peak, abs(v)) }
        val fadeIn = (0.15 * SR).toInt(); val fadeOut = (2.0 * SR).toInt()
        val gain = 0.89f / peak
        return ShortArray(n) { i ->
            var v = mix[i] * gain
            if (i < fadeIn) v *= i.toFloat() / fadeIn
            if (i > n - fadeOut) v *= (n - i).toFloat() / fadeOut
            (v * 32767).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    enum class Wave { Sine, Triangle, Saw, Square }

    private class Gen(val dry: FloatArray, val wet: FloatArray, val rnd: Random) {
        private fun idx(t: Double) = (t * SR).toInt()

        private fun put(i: Int, v: Float, send: Float) {
            if (i < 0 || i >= dry.size) return
            dry[i] += v
            if (send > 0f) wet[i] += v * send
        }

        fun kick(t: Double, amp: Float, soft: Boolean = false) {
            val s = idx(t); val len = (0.38 * SR).toInt()
            var ph = 0.0
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                val f = 46 + (if (soft) 70 else 115) * exp(-x * 32)
                ph += 2 * PI * f / SR
                val env = exp(-x * (if (soft) 11 else 8))
                put(s + k, (sin(ph) * env * amp).toFloat(), 0f)
            }
        }

        fun snare(t: Double, amp: Float, soft: Boolean = false) {
            val s = idx(t); val len = (0.25 * SR).toInt()
            var prev = 0f
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                val nz = rnd.nextFloat() * 2 - 1; val hp = nz - prev; prev = nz
                val body = sin(2 * PI * 185 * x) * exp(-x * 28)
                val v = (hp * 0.5 * exp(-x * (if (soft) 26 else 16)) + body * 0.45) * amp
                put(s + k, v.toFloat(), 0.25f)
            }
        }

        fun clap(t: Double, amp: Float) {
            for (r in 0 until 3) {
                val s = idx(t + r * 0.011); val len = (if (r == 2) 0.18 else 0.02) * SR
                var prev = 0f
                for (k in 0 until len.toInt()) {
                    val x = k.toDouble() / SR
                    val nz = rnd.nextFloat() * 2 - 1; val hp = nz - prev; prev = nz
                    put(s + k, (hp * exp(-x * 30) * amp * 0.6).toFloat(), 0.3f)
                }
            }
        }

        fun hat(t: Double, amp: Float, open: Boolean) {
            val s = idx(t); val len = ((if (open) 0.22 else 0.05) * SR).toInt()
            var p1 = 0f; var p2 = 0f
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                val nz = rnd.nextFloat() * 2 - 1
                val hp = nz - 2 * p1 + p2; p2 = p1; p1 = nz
                put(s + k, (hp * 0.35 * exp(-x * (if (open) 14 else 70)) * amp).toFloat(), 0f)
            }
        }

        fun tom(t: Double, f0: Double, amp: Float) {
            val s = idx(t); val len = (0.45 * SR).toInt()
            var ph = 0.0
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                ph += 2 * PI * (f0 * (1 + 0.6 * exp(-x * 20))) / SR
                put(s + k, (sin(ph) * exp(-x * 7) * amp).toFloat(), 0.4f)
            }
        }

        fun crash(t: Double, amp: Float) {
            val s = idx(t); val len = (2.2 * SR).toInt()
            var p1 = 0f
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                val nz = rnd.nextFloat() * 2 - 1; val hp = nz - p1; p1 = nz
                put(s + k, (hp * 0.3 * exp(-x * 2.2) * amp).toFloat(), 0.5f)
            }
        }

        /** Nota com oscilador, filtro passa-baixa e envelope (pluck = decai sozinho). */
        fun tone(
            t: Double, dur: Double, f: Double, amp: Float, wave: Wave, attack: Double, release: Double,
            cutoff: Double, pluck: Boolean = false, send: Float = 0.15f, detune: Double = 0.0,
        ) {
            val s = idx(t); val len = ((dur + release) * SR).toInt()
            val a = (1 - exp(-2 * PI * cutoff / SR)).toFloat()
            var y = 0f; var ph = rnd.nextDouble()
            val fr = f * (1 + detune)
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                ph += fr / SR; ph -= ph.toInt()
                val osc = when (wave) {
                    Wave.Sine -> sin(2 * PI * ph)
                    Wave.Triangle -> 4 * abs(ph - 0.5) - 1
                    Wave.Saw -> 2 * ph - 1
                    Wave.Square -> if (ph < 0.5) 1.0 else -1.0
                }
                var env = if (x < attack) x / attack else if (pluck) exp(-(x - attack) / (dur * 0.5 + 0.02)) else 1.0
                if (x > dur) env *= max(0.0, 1 - (x - dur) / release)
                y += a * (osc.toFloat() - y)
                put(s + k, (y * env * amp).toFloat(), send)
            }
        }

        fun pad(t: Double, dur: Double, f: Double, amp: Float, attack: Double = 0.25) {
            for (d in listOf(-0.006, 0.0, 0.007)) tone(t, dur, f, amp / 2, Wave.Saw, attack, 0.35, 1100.0, send = 0.5f, detune = d)
        }

        /** Piano elétrico: seno + harmônico, com tremolo leve. */
        fun keys(t: Double, dur: Double, f: Double, amp: Float) {
            val s = idx(t); val len = ((dur + 0.4) * SR).toInt()
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                val env = exp(-x * 1.1) * (if (x > dur) max(0.0, 1 - (x - dur) / 0.4) else 1.0) * min(1.0, x / 0.005)
                val trem = 1 + 0.18 * sin(2 * PI * 4.5 * x)
                val v = (sin(2 * PI * f * x) + 0.35 * sin(4 * PI * f * x) * exp(-x * 6)) * env * trem * amp
                put(s + k, v.toFloat(), 0.4f)
            }
        }

        /** Sino/glockenspiel: parciais inarmônicas que somem rápido. */
        fun bell(t: Double, dur: Double, f: Double, amp: Float) {
            val s = idx(t); val len = ((dur + 0.3) * SR).toInt()
            for (k in 0 until len) {
                val x = k.toDouble() / SR
                val env = exp(-x * 4.5) * min(1.0, x / 0.002)
                val v = (sin(2 * PI * f * x) + 0.4 * sin(2 * PI * f * 2.76 * x) * exp(-x * 8)) * env * amp
                put(s + k, v.toFloat(), 0.6f)
            }
        }
    }
}

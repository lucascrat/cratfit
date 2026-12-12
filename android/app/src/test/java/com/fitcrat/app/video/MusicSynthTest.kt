package com.fitcrat.app.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MusicSynthTest {

    @Test
    fun everyTrackRendersAudibleClippingFreeAudio() {
        for (t in MusicLibrary.tracks) {
            val start = System.nanoTime()
            val pcm = MusicSynth.render(t, 20.0)
            val ms = (System.nanoTime() - start) / 1_000_000
            assertEquals(t.id, 20 * MusicSynth.SR, pcm.size)
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("${t.id} muito baixa: $peak", peak > 20000)
            assertTrue("${t.id} estourou", peak <= 32767)
            // o meio da música tem som (não só silêncio)
            val mid = pcm.copyOfRange(8 * MusicSynth.SR, 12 * MusicSynth.SR)
            val rms = Math.sqrt(mid.sumOf { it.toDouble() * it } / mid.size)
            assertTrue("${t.id} rms baixo: $rms", rms > 1500)
            // termina em silêncio (fade-out)
            assertTrue("${t.id} sem fade", abs(pcm.last().toInt()) < 200)
            assertTrue("${t.id} lenta: $ms ms", ms < 8000)
        }
    }

    @Test
    fun sameTrackIsDeterministic() {
        val t = MusicLibrary.tracks[0]
        assertTrue(MusicSynth.render(t, 5.0).contentEquals(MusicSynth.render(t, 5.0)))
    }
}

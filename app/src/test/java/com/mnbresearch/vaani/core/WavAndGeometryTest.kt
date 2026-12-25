package com.mnbresearch.vaani.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavTest {
    @Test fun silenceIsNotSentButSpeechIs() {
        val rate = 16_000
        val quiet = ShortArray(rate) { if (it % 2 == 0) 20 else -20 } // about -64 dBFS of hiss
        assertFalse(Level.heardSomething(quiet, quiet.size, rate))
        assertFalse(Level.heardSomething(ShortArray(rate), rate, rate))
        val voiced = quiet.copyOf()
        for (i in 8000 until 9600) voiced[i] = (3000 * kotlin.math.sin(i / 8.0)).toInt().toShort() // 100 ms tone
        assertTrue(Level.heardSomething(voiced, voiced.size, rate))
        assertFalse(Level.heardSomething(voiced, 8000, rate)) // only the quiet part counted
    }

    @Test fun headerIsValidPcm16Mono() {
        val wav = Wav.encode(shortArrayOf(0, 1000, -1000, 32767), 16000, count = 3)
        assertEquals(44 + 6, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("data", String(wav, 36, 4))
        val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + 6, b.getInt(4))
        assertEquals(1, b.getShort(20).toInt())      // PCM
        assertEquals(1, b.getShort(22).toInt())      // mono
        assertEquals(16000, b.getInt(24))
        assertEquals(32000, b.getInt(28))
        assertEquals(16, b.getShort(34).toInt())
        assertEquals(6, b.getInt(40))
        assertEquals(-1000, b.getShort(48).toInt())
    }

    @Test fun levelIsClamped() {
        assertEquals(0f, Level.fromPcm(ShortArray(100), 100), 0f)
        assertEquals(1f, Level.fromPcm(ShortArray(100) { 32000 }, 100), 0f)
        assertEquals(0f, Level.fromRecognizerDb(-10f), 0f)
        assertEquals(1f, Level.fromRecognizerDb(20f), 0f)
    }
}

class CutoutGeometryTest {
    private val density = 3f
    private val width = 1080

    @Test fun hugsACentredHolePunchCamera() {
        val camera = Box(500, 30, 580, 110)
        val p = CutoutGeometry.place(width, listOf(camera), density, 120)
        assertTrue(p.hugsCutout)
        assertEquals(camera.centerX, p.x + p.width / 2)
        assertTrue(p.width >= minOf(camera.width + 280 * density.toInt(), width - 16 * density.toInt()) - 1)
        assertTrue(p.height >= camera.bottom)
        assertEquals(0, p.y)
        assertEquals(camera.width + 8 * density.toInt(), p.gap)
    }

    @Test fun cornerCameraStaysOnScreen() {
        val p = CutoutGeometry.place(width, listOf(Box(60, 30, 140, 110)), density, 120)
        assertTrue(p.hugsCutout)
        assertTrue(p.x >= 8 * density.toInt())
        assertTrue(p.x + p.width <= width)
    }

    @Test fun noCutoutHangsFromTopCentre() {
        val p = CutoutGeometry.place(width, emptyList(), density, 72)
        assertFalse(p.hugsCutout)
        assertEquals((width - p.width) / 2, p.x)
    }

    @Test fun ignoresSideAndWideCutouts() {
        // A landscape camera on the side, and a full-width bar, are not hugged.
        assertFalse(CutoutGeometry.place(width, listOf(Box(0, 400, 90, 480)), density, 72).hugsCutout)
        assertFalse(CutoutGeometry.place(width, listOf(Box(0, 0, 1000, 90)), density, 72).hugsCutout)
    }
}

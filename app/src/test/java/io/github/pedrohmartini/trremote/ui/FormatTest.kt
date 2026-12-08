package io.github.pedrohmartini.trremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun tamanhos() {
        assertEquals("0 B", formatSize(0))
        assertEquals("999 B", formatSize(999))
        assertEquals("1,5 kB", formatSize(1500))
        assertEquals("1,0 MB", formatSize(999_999))
        assertEquals("1,4 GB", formatSize(1_400_000_000))
        assertEquals("2,0 kB/s", formatSpeed(2000))
    }

    @Test
    fun `tempo restante`() {
        assertEquals("", formatEta(-1))
        assertEquals("5s", formatEta(5))
        assertEquals("2m 3s", formatEta(123))
        assertEquals("1h 1m", formatEta(3660))
        assertEquals("2d 3h", formatEta(2 * 86_400 + 3 * 3600))
    }

    @Test
    fun porcentagem() {
        assertEquals("0,0%", formatPercent(0.0))
        assertEquals("99,9%", formatPercent(0.9996))
        assertEquals("100%", formatPercent(1.0))
    }
}

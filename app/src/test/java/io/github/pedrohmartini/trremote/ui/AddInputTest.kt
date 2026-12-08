package io.github.pedrohmartini.trremote.ui

import io.github.pedrohmartini.trremote.ui.add.extractLink
import io.github.pedrohmartini.trremote.ui.add.looksLikeTorrent
import io.github.pedrohmartini.trremote.ui.add.magnetName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddInputTest {
    @Test
    fun `acha o link no meio do texto, preferindo o magnet`() {
        assertEquals("magnet:?xt=urn:btih:abc", extractLink("  magnet:?xt=urn:btih:abc \n"))
        assertEquals(
            "magnet:?xt=urn:btih:abc",
            extractLink("Veja https://example.org/pagina e magnet:?xt=urn:btih:abc"),
        )
        assertEquals("https://example.org/a.torrent", extractLink("https://example.org/a.torrent"))
        assertNull(extractLink("só um texto"))
        assertNull(extractLink("file:///etc/passwd"))
    }

    @Test
    fun `nome do magnet`() {
        assertEquals("Um Nome ç", magnetName("magnet:?xt=urn:btih:abc&dn=Um+Nome%20%C3%A7&tr=x"))
        assertEquals("100%", magnetName("magnet:?dn=100%"))
        assertNull(magnetName("magnet:?xt=urn:btih:abc"))
        assertNull(magnetName("https://example.org/?dn=x"))
    }

    @Test
    fun `reconhece um torrent`() {
        assertTrue(looksLikeTorrent("d4:infode".toByteArray()))
        assertFalse(looksLikeTorrent("{\"a\":1}".toByteArray()))
        assertFalse(looksLikeTorrent(ByteArray(0)))
    }
}

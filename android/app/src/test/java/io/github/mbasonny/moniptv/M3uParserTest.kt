package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.data.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
    @Test fun parses_attributes() {
        val c = M3uParser.parse(
            "#EXTM3U\n#EXTINF:-1 tvg-id=\"CRTVNews.cm\" tvg-logo=\"https://l/x.png\" tvg-country=\"CM\" group-title=\"Info\",CRTV News (1080p)\nhttps://s/crtv.m3u8\n"
        ).single()
        assertEquals("CRTV News (1080p)", c.name)
        assertEquals("https://s/crtv.m3u8", c.url)
        assertEquals("https://l/x.png", c.logo)
        assertEquals("CM", c.country)
        assertEquals("Info", c.group)
        assertEquals("CRTVNews.cm", c.tvgId)
        assertNull(c.userAgent)
    }

    @Test fun reads_headers_from_attrs_and_extvlcopt() {
        val c = M3uParser.parse(
            "#EXTINF:-1 http-referrer=\"https://crtv.cm/\",CRTV\n#EXTVLCOPT:http-user-agent=UA/1\nhttps://s/a.m3u8\n"
        ).single()
        assertEquals("https://crtv.cm/", c.referrer)
        assertEquals("UA/1", c.userAgent)
    }

    @Test fun commas_in_quoted_attrs() {
        val c = M3uParser.parse("#EXTINF:-1 group-title=\"Films, séries\",Ciné, Club\nhttps://s/b\n").single()
        assertEquals("Films, séries", c.group)
        assertEquals("Ciné, Club", c.name)
    }

    @Test fun skips_extinf_without_url() {
        val list = M3uParser.parse("#EXTINF:-1,Orpheline\n#EXTINF:-1,Bonne\nhttps://s/ok\n")
        assertEquals(listOf("Bonne"), list.map { it.name })
    }

    @Test fun handles_crlf() {
        val c = M3uParser.parse("#EXTM3U\r\n#EXTINF:-1 group-title=\"Info\",A\r\nhttps://s/a\r\n").single()
        assertEquals("https://s/a", c.url)
        assertEquals("A", c.name)
    }

    @Test fun missing_group_is_autres() {
        assertEquals("Autres", M3uParser.parse("#EXTINF:-1,A\nhttps://s/a\n").single().group)
    }

    @Test fun parses_10k_entries_fast() {
        val sb = StringBuilder("#EXTM3U\n")
        repeat(10_000) { sb.append("#EXTINF:-1 tvg-id=\"C$it.fr\" tvg-logo=\"https://l/$it.png\" group-title=\"G${it % 30}\",Chaîne $it (720p)\nhttps://s/$it.m3u8\n") }
        val text = sb.toString()
        M3uParser.parse(text) // échauffement JIT
        val t0 = System.nanoTime()
        val list = M3uParser.parse(text)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(10_000, list.size)
        assertTrue("trop lent : $ms ms", ms < 1000)
    }
}

package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.domain.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceTest {
    @Test fun default_is_all_channels() = assertEquals(Source.Playlist("tout.m3u"), Source.DEFAULT)

    @Test fun round_trip() {
        for (s in listOf(Source.Playlist("afrique.m3u"), Source.CustomUrl("http://ex.com/list.m3u?u=a&p=b"))) {
            assertEquals(s, Source.decode(Source.encode(s)))
        }
    }

    @Test fun unknown_or_missing_value_falls_back_to_default() {
        assertEquals(Source.DEFAULT, Source.decode(null))
        assertEquals(Source.DEFAULT, Source.decode("n'importe quoi"))
        assertEquals(Source.DEFAULT, Source.decode("playlist:"))
    }

    @Test fun user_url_is_trimmed_and_must_be_http() {
        assertEquals(Source.CustomUrl("https://ex.com/a.m3u"), Source.parseUserUrl("  https://ex.com/a.m3u \n"))
        assertNull(Source.parseUserUrl("ftp://ex.com/a.m3u"))
        assertNull(Source.parseUserUrl("pas une adresse"))
        assertNull(Source.parseUserUrl(""))
    }
}

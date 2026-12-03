package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.domain.ChannelResolver
import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelResolverTest {
    @Test fun saved_channels_get_todays_url() {
        val saved = listOf(Channel("CRTV", "https://old/crtv", tvgId = "CRTV.cm"), Channel("Sans id", "https://keep/x"))
        val today = listOf(Channel("CRTV", "https://new/crtv", tvgId = "CRTV.cm", logo = "l.png"))
        val r = ChannelResolver.refresh(saved, today)
        assertEquals(listOf("https://new/crtv", "https://keep/x"), r.map { it.url })
    }

    @Test fun matches_by_name_when_no_tvg_id() {
        val r = ChannelResolver.refresh(listOf(Channel("Télé Sud", "https://old")), listOf(Channel("Télé Sud", "https://new")))
        assertEquals("https://new", r.single().url)
    }
}

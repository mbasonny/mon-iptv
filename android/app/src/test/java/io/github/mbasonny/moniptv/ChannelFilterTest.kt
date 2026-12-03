package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.domain.ChannelFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelFilterTest {
    private val list = listOf(
        Channel("Télé Sud", "u1", group = "Info"),
        Channel("CRTV News", "u2", group = "Info"),
        Channel("Allo Cine", "u3", group = "Films et séries"),
        Channel("Information Plus", "u4", group = "Infos"),
    )

    @Test fun search_ignores_accents_and_case() {
        assertEquals(listOf("Télé Sud"), ChannelFilter.apply(list, "TELE", null).map { it.name })
    }

    @Test fun group_filter_exact() {
        assertEquals(listOf("Télé Sud", "CRTV News"), ChannelFilter.apply(list, "", "Info").map { it.name })
    }

    @Test fun query_and_group_combine() {
        assertEquals(listOf("CRTV News"), ChannelFilter.apply(list, " crtv ", "Info").map { it.name })
    }

    @Test fun groups_sorted_unique() {
        assertEquals(listOf("Films et séries", "Info", "Infos"), ChannelFilter.groups(list))
    }
}

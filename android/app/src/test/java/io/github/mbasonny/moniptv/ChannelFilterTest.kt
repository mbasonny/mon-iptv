package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.domain.ChannelFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test fun index_search_matches_apply() {
        val idx = ChannelFilter.Index(list)
        assertEquals(listOf("Télé Sud"), idx.search("TELE", null).map { it.name })
        assertEquals(listOf("CRTV News"), idx.search(" crtv ", "Info").map { it.name })
        assertEquals(list, idx.search("", null))
    }

    @Test fun index_search_10k_fast() {
        val big = (0 until 10_000).map { Channel("Chaîne Télé $it", "u$it", group = "G${it % 20}") }
        val idx = ChannelFilter.Index(big)
        idx.search("x", null)
        val t0 = System.nanoTime()
        repeat(20) { idx.search("tele 99", null) }
        val perSearchMs = (System.nanoTime() - t0) / 20 / 1_000_000
        assertTrue("trop lent : $perSearchMs ms", perSearchMs < 15)
    }

    @Test fun grouped_by_category_in_order() {
        val g = ChannelFilter.grouped(list)
        assertEquals(listOf("Films et séries", "Info", "Infos"), g.map { it.first })
        assertEquals(listOf("Télé Sud", "CRTV News"), g[1].second.map { it.name })
    }
}

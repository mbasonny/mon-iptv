package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.domain.Zapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZapperTest {
    @Test fun next_wraps_around() {
        val z = Zapper(3, 1)
        assertEquals(2, z.next())
        assertEquals(0, z.next())
        assertEquals(0, z.index)
    }

    @Test fun previous_wraps_around() {
        val z = Zapper(3, 0)
        assertEquals(2, z.previous())
        assertEquals(1, z.previous())
    }

    @Test fun retry_budget_is_two() {
        val z = Zapper(5, 0)
        assertTrue(z.onError())
        assertTrue(z.onError())
        assertFalse(z.onError())
        assertFalse(z.onError())
    }

    @Test fun budget_resets_on_zap() {
        val z = Zapper(5, 0)
        repeat(3) { z.onError() }
        z.next()
        assertTrue(z.onError())
    }

    @Test fun budget_resets_when_playing() {
        val z = Zapper(5, 0)
        repeat(3) { z.onError() }
        z.onPlaying()
        assertTrue(z.onError())
    }

    @Test fun start_index_is_clamped() {
        assertEquals(0, Zapper(3, 7).index)
    }
}

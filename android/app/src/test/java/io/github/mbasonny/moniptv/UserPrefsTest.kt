package io.github.mbasonny.moniptv

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.data.UserPrefs
import io.github.mbasonny.moniptv.domain.Source
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UserPrefsTest {
    private fun prefs(scope: TestScope): UserPrefs {
        val dir: File = Files.createTempDirectory("prefs").toFile()
        return UserPrefs(PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { File(dir, "p.preferences_pb") })
    }

    @Test fun recents_capped_at_20_no_duplicates() = runTest(UnconfinedTestDispatcher()) {
        val p = prefs(this)
        repeat(25) { p.addRecent(Channel("C$it", "u$it")) }
        p.addRecent(Channel("C10", "u10"))
        val r = p.recents.first()
        assertEquals(20, r.size)
        assertEquals("u10", r.first().url)
        assertEquals(1, r.count { it.url == "u10" })
        assertEquals("u24", r[1].url)
    }

    @Test fun toggle_favorite_twice_removes() = runTest(UnconfinedTestDispatcher()) {
        val p = prefs(this)
        val c = Channel("CRTV", "u1", group = "Info")
        p.toggleFavorite(c)
        assertEquals(listOf(c), p.favorites.first())
        p.toggleFavorite(c)
        assertEquals(emptyList<Channel>(), p.favorites.first())
    }

    @Test fun favorite_identity_survives_url_change() = runTest(UnconfinedTestDispatcher()) {
        val p = prefs(this)
        p.toggleFavorite(Channel("CRTV", "https://old/crtv.m3u8", tvgId = "CRTV.cm"))
        p.toggleFavorite(Channel("CRTV", "https://new/crtv.m3u8", tvgId = "CRTV.cm"))
        assertEquals(emptyList<Channel>(), p.favorites.first())
    }

    @Test fun source_saved_until_reset() = runTest(UnconfinedTestDispatcher()) {
        val p = prefs(this)
        assertEquals(Source.DEFAULT, p.source.first())
        p.setSource(Source.CustomUrl("http://ex.com/l.m3u"))
        assertEquals(Source.CustomUrl("http://ex.com/l.m3u"), p.source.first())
        p.toggleFavorite(Channel("A", "u1"))
        p.resetSettings()
        assertEquals(Source.DEFAULT, p.source.first())
        assertEquals(1, p.favorites.first().size) // la réinitialisation ne touche pas aux favoris
    }
}

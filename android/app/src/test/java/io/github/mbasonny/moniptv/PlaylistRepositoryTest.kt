package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.data.PlaylistRepository
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlaylistRepositoryTest {
    private val server = MockWebServer()
    private lateinit var dir: File
    private val index = """{"updated":"2026-12-03","playlists":[{"file":"cameroun.m3u","title":"Cameroun","description":"CM","count":2,"url":"https://x/cameroun.m3u"}]}"""

    @Before fun setUp() { server.start(); dir = Files.createTempDirectory("cache").toFile() }
    @After fun tearDown() { runCatching { server.shutdown() }; dir.deleteRecursively() }

    private fun repo() = PlaylistRepository(OkHttpClient(), dir, server.url("/").toString())

    @Test fun downloads_and_caches_index() = runTest {
        server.enqueue(MockResponse().setBody(index))
        val r = repo()
        assertNull(r.cachedIndex())
        assertEquals("Cameroun", r.refreshIndex().getOrThrow().single().title)
        assertEquals("/app/index.json", server.takeRequest().path)
        assertEquals("cameroun.m3u", repo().cachedIndex()!!.single().file)
    }

    @Test fun serves_cache_when_offline() = runTest {
        server.enqueue(MockResponse().setBody(index))
        repo().refreshIndex().getOrThrow()
        server.shutdown()
        val r = repo()
        assertTrue(r.refreshIndex().isFailure)
        assertEquals(1, r.cachedIndex()!!.size)
    }

    @Test fun failed_refresh_keeps_old_cache() = runTest {
        server.enqueue(MockResponse().setBody(index))
        server.enqueue(MockResponse().setResponseCode(500).setBody("oops"))
        val r = repo()
        r.refreshIndex().getOrThrow()
        assertTrue(r.refreshIndex().isFailure)
        assertEquals("Cameroun", r.cachedIndex()!!.single().title)
    }

    @Test fun channels_parsed_from_m3u() = runTest {
        server.enqueue(MockResponse().setBody("#EXTM3U\n#EXTINF:-1 group-title=\"Info\",CRTV News\nhttps://s/a.m3u8\n"))
        val r = repo()
        assertEquals("CRTV News", r.refreshChannels("cameroun.m3u").getOrThrow().single().name)
        assertEquals("/cameroun.m3u", server.takeRequest().path)
        assertEquals("Info", r.cachedChannels("cameroun.m3u")!!.single().group)
    }

    @Test fun subscriptions_read_with_null_package() = runTest {
        server.enqueue(MockResponse().setBody("""[{"name":"X","includes":"","where":"","how":"","url":"https://x","app_name":"X TV","app_package":null}]"""))
        val s = repo().refreshSubscriptions().getOrThrow().single()
        assertEquals("X TV", s.appName); assertNull(s.appPackage)
        assertEquals("/app/abonnements.json", server.takeRequest().path)
    }

    @Test fun corrupt_cache_returns_null_instead_of_crashing() {
        File(dir, "app_index.json").writeText("{\"updated\":\"x\",\"playl")
        File(dir, "app_abonnements.json").writeText("")
        val r = repo()
        assertNull(r.cachedIndex())
        assertNull(r.cachedSubscriptions())
        assertTrue(!File(dir, "app_index.json").exists())
    }

    @Test fun custom_url_downloaded_and_cached_separately() = runTest {
        server.enqueue(MockResponse().setBody("#EXTM3U\n#EXTINF:-1 group-title=\"Perso\",Ma chaîne\nhttps://s/perso.m3u8\n"))
        val url = server.url("/ma/liste.m3u?user=x").toString()
        val r = repo()
        assertNull(r.cachedUrl(url))
        assertEquals("Ma chaîne", r.refreshUrl(url).getOrThrow().single().name)
        assertEquals("/ma/liste.m3u?user=x", server.takeRequest().path)
        assertEquals("Perso", repo().cachedUrl(url)!!.single().group)
    }
}

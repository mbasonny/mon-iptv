package io.github.mbasonny.moniptv.data

import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Données de l'appli : téléchargées depuis GitHub Pages et gardées sur disque.
 * Les écrans affichent d'abord la copie locale (instantané, marche hors ligne), puis la version à jour.
 */
class PlaylistRepository(private val client: OkHttpClient, private val cacheDir: File, baseUrl: String) {
    private val base = baseUrl.trimEnd('/') + "/"
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun cachedIndex(): List<PlaylistInfo>? = read("app/index.json")?.let(::decodeIndex)
    suspend fun refreshIndex(): Result<List<PlaylistInfo>> = refresh("app/index.json", ::decodeIndex)

    fun cachedChannels(file: String): List<Channel>? = read(file)?.let(M3uParser::parse)
    suspend fun refreshChannels(file: String): Result<List<Channel>> = refresh(file, M3uParser::parse)

    fun cachedSubscriptions(): List<Subscription>? = read("app/abonnements.json")?.let(::decodeSubs)
    suspend fun refreshSubscriptions(): Result<List<Subscription>> = refresh("app/abonnements.json", ::decodeSubs)

    private fun decodeIndex(text: String) = json.decodeFromString<PlaylistIndex>(text).playlists
    private fun decodeSubs(text: String) = json.decodeFromString<List<Subscription>>(text)

    private fun cacheFile(path: String) = File(cacheDir, path.replace('/', '_'))

    private fun read(path: String): String? =
        runCatching { cacheFile(path).takeIf { it.exists() }?.readText() }.getOrNull()

    /** Télécharge, vérifie que le contenu se lit, puis remplace la copie locale (écriture atomique). */
    private suspend fun <T> refresh(path: String, decode: (String) -> T): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val text = client.newCall(Request.Builder().url(base + path).build()).execute().use { r ->
                if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                r.body?.string() ?: throw IOException("réponse vide")
            }
            val value = decode(text)
            cacheDir.mkdirs()
            val tmp = File(cacheDir, cacheFile(path).name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(cacheFile(path))) { cacheFile(path).delete(); tmp.renameTo(cacheFile(path)) }
            value
        }
    }
}

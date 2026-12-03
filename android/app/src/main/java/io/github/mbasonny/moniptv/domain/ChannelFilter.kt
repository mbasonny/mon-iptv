package io.github.mbasonny.moniptv.domain

import io.github.mbasonny.moniptv.data.Channel
import java.text.Normalizer

/** Recherche (sans accents ni majuscules) et filtre par groupe. */
object ChannelFilter {
    private val MARKS = Regex("\\p{Mn}+")

    fun normalize(s: String): String =
        MARKS.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase().trim()

    fun apply(list: List<Channel>, query: String, group: String?): List<Channel> {
        val q = normalize(query)
        return list.filter { (group == null || it.group == group) && (q.isEmpty() || normalize(it.name).contains(q)) }
    }

    fun groups(list: List<Channel>): List<String> =
        list.map { it.group }.distinct().sortedBy { normalize(it) }
}

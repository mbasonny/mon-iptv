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

    /** Chaînes rangées par catégorie (ordre alphabétique des catégories, ordre d'origine des chaînes). */
    fun grouped(list: List<Channel>): List<Pair<String, List<Channel>>> =
        list.groupBy { it.group }.toList().sortedBy { normalize(it.first) }

    fun groups(list: List<Channel>): List<String> =
        list.map { it.group }.distinct().sortedBy { normalize(it) }

    /** Noms normalisés calculés une seule fois : la recherche reste fluide sur 10 000 chaînes. */
    class Index(private val list: List<Channel>) {
        private val names = Array(list.size) { normalize(list[it].name) }

        fun search(query: String, group: String?): List<Channel> {
            val q = normalize(query)
            if (q.isEmpty() && group == null) return list
            return list.indices.filter { i -> (group == null || list[i].group == group) && (q.isEmpty() || names[i].contains(q)) }
                .map { list[it] }
        }
    }
}

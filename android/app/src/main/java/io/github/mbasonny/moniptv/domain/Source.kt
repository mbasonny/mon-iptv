package io.github.mbasonny.moniptv.domain

/** Ce que l'onglet TV affiche : une catégorie AutereTv, ou la liste IPTV personnelle de l'utilisateur. */
sealed interface Source {
    data class Playlist(val file: String) : Source
    data class CustomUrl(val url: String) : Source

    companion object {
        val DEFAULT: Source = Playlist("tout.m3u")
        private const val P = "playlist:"
        private const val U = "url:"

        fun encode(s: Source): String = when (s) {
            is Playlist -> P + s.file
            is CustomUrl -> U + s.url
        }

        fun decode(raw: String?): Source = when {
            raw == null -> DEFAULT
            raw.startsWith(P) && raw.length > P.length -> Playlist(raw.removePrefix(P))
            raw.startsWith(U) -> parseUserUrl(raw.removePrefix(U)) ?: DEFAULT
            else -> DEFAULT
        }

        /** Adresse saisie par l'utilisateur : http(s) uniquement, espaces retirés. */
        fun parseUserUrl(input: String): CustomUrl? {
            val url = input.trim()
            val ok = Regex("^https?://[^\\s/]+\\S*$", RegexOption.IGNORE_CASE).matches(url)
            return if (ok) CustomUrl(url) else null
        }
    }
}

package io.github.mbasonny.moniptv.data

/** Lit une playlist M3U (format IPTV : #EXTINF avec attributs tvg-*, group-title, en-têtes HTTP). */
object M3uParser {
    private val ATTR = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var attrs: Map<String, String>? = null
        var name = ""
        var ua: String? = null
        var ref: String? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF") -> {
                    val comma = commaOutsideQuotes(line)
                    attrs = ATTR.findAll(if (comma >= 0) line.substring(0, comma) else line)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    name = if (comma >= 0) line.substring(comma + 1).trim() else ""
                    ua = attrs["http-user-agent"]?.ifBlank { null }
                    ref = attrs["http-referrer"]?.ifBlank { null }
                }
                line.startsWith("#EXTVLCOPT:") -> {
                    val opt = line.removePrefix("#EXTVLCOPT:")
                    when {
                        opt.startsWith("http-user-agent=") -> ua = opt.substringAfter('=')
                        opt.startsWith("http-referrer=") -> ref = opt.substringAfter('=')
                    }
                }
                line.startsWith("#") -> Unit
                attrs != null -> {
                    val a = attrs
                    out += Channel(
                        name = name.ifBlank { a["tvg-name"] ?: line },
                        url = line,
                        logo = a["tvg-logo"]?.ifBlank { null },
                        group = a["group-title"]?.ifBlank { null } ?: "Autres",
                        tvgId = a["tvg-id"]?.ifBlank { null },
                        country = a["tvg-country"]?.ifBlank { null },
                        userAgent = ua,
                        referrer = ref,
                    )
                    attrs = null; ua = null; ref = null
                }
            }
        }
        return out
    }

    private fun commaOutsideQuotes(line: String): Int {
        var quoted = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> quoted = !quoted
                ',' -> if (!quoted) return i
            }
        }
        return -1
    }
}

package com.ryuzaofficialscriptml

import java.text.Normalizer
import java.util.Locale

/** Match only a unique catalogue title, or a unique hero reference; never pick a random skin. */
internal object SkinNameMatcher {
    data class Entry(val id: String, val title: String)
    data class Match(val id: String, val exactSkin: Boolean)
    private fun normalized(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
        .replace(Regex("\\bspesial\\b"), "special").replace(Regex("\\byi sun shin\\b"), "yss")
        .replace(Regex("\\s+"), " ")
    fun match(filename: String, entries: List<Entry>): Match? {
        val base = filename.substringAfterLast('/').substringBeforeLast('.').replace(Regex("^Backup[_ -]+", RegexOption.IGNORE_CASE), "")
        val name = normalized(base).substringBefore(" replace ").substringBefore(" repl ").trim()
        if (name.isBlank()) return null
        val tokens = name.split(' ')
        val titles = entries.map { it to normalized(it.title) }.filter { it.second.isNotBlank() }
        val exact = titles.filter { (_, t) -> name == t || name.startsWith("$t ") }
        val longest = exact.maxOfOrNull { it.second.length }
        if (longest != null) {
            val best = exact.filter { it.second.length == longest }.distinctBy { it.first.id }
            if (best.size == 1) return Match(best.first().first.id, true)
            return null
        }
        if (tokens.size < 2 || tokens.first().length < 3) return null
        val heroMatches = titles.filter { it.second.substringBefore(' ') == tokens.first() }.distinctBy { it.first.id }
        return heroMatches.singleOrNull()?.let { Match(it.first.id, false) }
    }
}

package com.nightguard.detox.domain.engine

import java.util.Locale

/**
 * Normalizes custom word/phrase rules:
 * - Multi-word inputs are treated as phrases: lowercased with all whitespace removed.
 * - Single-word inputs are lowercased and matched only on strict word boundaries so
 *   substrings inside/starting/ending larger words do not false-positive.
 */
object KeywordRuleNormalizer {

    data class NormalizedKeywordEntry(
        val value: String,
        val isPhrase: Boolean
    )

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val PHRASE_STRIP_REGEX = Regex("[\\s+]+")

    fun normalizeInput(raw: String): NormalizedKeywordEntry? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lowered = trimmed.lowercase(Locale.ROOT)
        return if (trimmed.any { it.isWhitespace() }) {
            val noSpaces = lowered.replace(WHITESPACE_REGEX, "")
            if (noSpaces.isEmpty()) null else NormalizedKeywordEntry(noSpaces, isPhrase = true)
        } else {
            NormalizedKeywordEntry(lowered, isPhrase = false)
        }
    }

    fun stripWhitespaceForPhraseMatch(text: String): String =
        text.lowercase(Locale.ROOT).replace(PHRASE_STRIP_REGEX, "")

    fun buildExactWordRegex(words: Collection<String>): List<Regex> {
        val cleanWords = words
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
        if (cleanWords.isEmpty()) return emptyList()

        val regexes = ArrayList<Regex>()
        cleanWords.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            regexes.add(
                Regex("(?<![\\p{L}\\p{N}\\p{M}_])($alternation)(?![\\p{L}\\p{N}\\p{M}_])", RegexOption.IGNORE_CASE)
            )
        }
        return regexes
    }

    fun buildPhraseRegex(normalizedPhrases: Collection<String>): List<Regex> {
        val cleanPhrases = normalizedPhrases
            .map { stripWhitespaceForPhraseMatch(it) }
            .filter { it.isNotEmpty() }
            .distinct()
        if (cleanPhrases.isEmpty()) return emptyList()

        val regexes = ArrayList<Regex>()
        cleanPhrases.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            regexes.add(Regex("($alternation)", RegexOption.IGNORE_CASE))
        }
        return regexes
    }
}

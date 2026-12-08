package com.camilo.wallet.core.text

import java.text.Normalizer

object TextNormalizer {

    private val suspiciousUrlRegex = Regex(
        pattern = """(?i)(https?://\S+|www\.\S+|\b(?:bit\.ly|tinyurl\.com|cutt\.ly|t\.co|is\.gd|rb\.gy|shorturl\.at)/\S+|\b[a-z0-9-]+\.(?:xyz|top|click|online|site|info|link|icu)(?:/\S*)?)"""
    )

    private val smishingBaitKeywords = listOf(
        "ingresa aqui",
        "ingrese aqui",
        "haz clic",
        "haga clic",
        "cancela aqui",
        "evita el bloqueo",
        "actualiza tus datos",
        "verifica tu identidad",
        "desbloquea tu cuenta"
    )

    private val posTrailNoiseRegex = Regex(
        pattern = """(?i)\s+(?:el\s+\d{1,2}[/-]\d{1,2}(?:[/-]\d{2,4})?.*|a\s+las\s+\d{1,2}:\d{2}.*|hora\s+\d{1,2}:\d{2}.*|nit\s*[:.]?\s*[\d-]+.*|ref\.?\s*[:#]?\s*\w+.*|cod\.?\s*\w+.*|aut\.?\s*\w+.*)$"""
    )

    private val nonAlphaNumSpaceRegex = Regex("""[^A-Z0-9\s]""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun stripDiacritics(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    }

    fun normalizeForMatching(input: String): String {
        return stripDiacritics(input)
            .lowercase()
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun cleanMerchantName(rawMerchant: String): String {
        var cleaned = stripDiacritics(rawMerchant)
            .replace(posTrailNoiseRegex, "")
            .trim()
            .trimEnd('.', ',', ';', ':', '-', '*')

        // Remove common POS prefixes such as "BOLD*", "PAYU*", "WOMPI *", "DLO*"
        cleaned = cleaned.replace(
            Regex("""(?i)^(?:BOLD|PAYU|WOMPI|MERCADOPAGO|MP|DLO|STRIPE|SQ)\s*\*\s*"""),
            ""
        )

        cleaned = cleaned.uppercase()
            .replace('*', ' ')
            .replace(nonAlphaNumSpaceRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()

        // Strip trailing country/city boilerplate tokens when merchant has enough words
        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        val filteredTokens = if (tokens.size >= 3 && tokens.last() in setOf("CO", "COL", "BOG", "MED")) {
            tokens.dropLast(1)
        } else {
            tokens
        }
        return filteredTokens.joinToString(" ").take(60).trim()
    }

    fun tokenize(text: String): List<String> {
        val normalized = stripDiacritics(text)
            .lowercase()
            .replace(Regex("""[^a-z0-9\s]"""), " ")
        return normalized.split(multiSpaceRegex)
            .map { it.trim() }
            .filter { it.length >= 2 && it !in SPANISH_STOPWORDS }
    }

    /**
     * Dice-Sørensen trigram similarity in [0.0, 1.0] for fuzzy merchant matching and deduplication.
     */
    fun similarity(a: String, b: String): Double {
        val normA = cleanMerchantName(a)
        val normB = cleanMerchantName(b)
        if (normA.isEmpty() || normB.isEmpty()) return 0.0
        if (normA == normB) return 1.0
        if (normA.contains(normB) || normB.contains(normA)) {
            val minLen = minOf(normA.length, normB.length)
            if (minLen >= 4) return 0.88
        }
        val trigramsA = trigrams(normA)
        val trigramsB = trigrams(normB)
        if (trigramsA.isEmpty() || trigramsB.isEmpty()) return 0.0
        val intersection = trigramsA.intersect(trigramsB).size
        return (2.0 * intersection) / (trigramsA.size + trigramsB.size)
    }

    /**
     * Detects potential smishing / phishing SMS traps containing external links.
     */
    fun isLikelySmishing(text: String, isSmsChannel: Boolean): Boolean {
        val hasLink = suspiciousUrlRegex.containsMatchIn(text)
        if (!hasLink) return false
        if (isSmsChannel) return true
        val norm = normalizeForMatching(text)
        return smishingBaitKeywords.any { norm.contains(it) }
    }

    private fun trigrams(s: String): Set<String> {
        val padded = "  $s "
        if (padded.length < 3) return setOf(padded)
        val set = HashSet<String>(padded.length)
        for (i in 0..padded.length - 3) {
            set.add(padded.substring(i, i + 3))
        }
        return set
    }

    private val SPANISH_STOPWORDS = setOf(
        "el", "la", "los", "las", "un", "una", "de", "del", "en", "por", "para",
        "con", "sin", "tu", "su", "al", "se", "ha", "le", "te", "es", "fue", "las"
    )
}

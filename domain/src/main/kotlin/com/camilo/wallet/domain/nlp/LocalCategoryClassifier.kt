package com.camilo.wallet.domain.nlp

import com.camilo.wallet.core.text.TextNormalizer
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.MerchantMemoryRule
import kotlin.math.exp
import kotlin.math.ln

data class CategoryPrediction(
    val categoryId: String,
    val confidence: Double,
    val reason: String
)

/**
 * 100% On-device category classifier combining:
 * 1) Exact & fuzzy MerchantMemoryRule learned from user confirmations
 * 2) Incremental Multinomial Naive Bayes over merchant & message tokens
 * 3) Built-in Spanish/Colombian & International seed keyword lexicon
 */
class LocalCategoryClassifier {

    fun predictCategory(
        merchant: String,
        fullText: String,
        targetType: CategoryType,
        categories: List<Category>,
        merchantRules: List<MerchantMemoryRule>,
        tokenCountsByCategory: Map<String, Map<String, Int>>
    ): CategoryPrediction {
        val eligibleCategories = categories.filter { it.type == targetType }
        val fallbackId = if (targetType == CategoryType.EXPENSE) {
            DefaultCatalog.CAT_OTHER_EXPENSE
        } else {
            DefaultCatalog.CAT_OTHER_INCOME
        }
        if (eligibleCategories.isEmpty()) {
            return CategoryPrediction(fallbackId, 0.30, "fallback")
        }
        val eligibleIds = eligibleCategories.map { it.id }.toSet()

        val cleanedMerchant = TextNormalizer.cleanMerchantName(merchant)

        // 1. Exact or fuzzy match in user-trained MerchantMemoryRules
        if (cleanedMerchant.isNotBlank()) {
            var bestRule: MerchantMemoryRule? = null
            var bestSim = 0.0
            for (rule in merchantRules) {
                if (rule.categoryId !in eligibleIds) continue
                val sim = TextNormalizer.similarity(cleanedMerchant, rule.normalizedMerchant)
                if (sim > bestSim) {
                    bestSim = sim
                    bestRule = rule
                }
            }
            if (bestRule != null && bestSim >= 0.80) {
                val boost = minOf(0.98, 0.86 + (bestSim - 0.80) * 0.5 + minOf(0.05, bestRule.confirmationsCount * 0.01))
                return CategoryPrediction(
                    categoryId = bestRule.categoryId,
                    confidence = boost,
                    reason = "merchant_memory(${bestRule.normalizedMerchant})"
                )
            }
        }

        // 2. Seed keyword matching on merchant first, then full text
        val normMerchant = TextNormalizer.normalizeForMatching(cleanedMerchant)
        val normFull = TextNormalizer.normalizeForMatching(fullText)

        for (cat in eligibleCategories) {
            for (kw in cat.seedKeywords) {
                val normKw = TextNormalizer.normalizeForMatching(kw)
                if (normKw.isBlank()) continue
                val wordBoundaryRegex = Regex("""\b${Regex.escape(normKw)}\b""")
                if (normMerchant.isNotBlank() && wordBoundaryRegex.containsMatchIn(normMerchant)) {
                    return CategoryPrediction(
                        categoryId = cat.id,
                        confidence = 0.90,
                        reason = "seed_merchant($normKw)"
                    )
                }
            }
        }

        // 3. Multinomial Naive Bayes over trained token counts
        val tokens = (TextNormalizer.tokenize(cleanedMerchant) + TextNormalizer.tokenize(fullText)).distinct()
        val trainedEligibleCounts = tokenCountsByCategory.filterKeys { it in eligibleIds }
        val totalObservations = trainedEligibleCounts.values.sumOf { map -> map.values.sum() }

        if (tokens.isNotEmpty() && totalObservations >= 3) {
            val vocab = trainedEligibleCounts.values.flatMap { it.keys }.toSet()
            val vocabSize = maxOf(vocab.size, 10)
            val logScores = mutableMapOf<String, Double>()

            for (cat in eligibleCategories) {
                val catMap = trainedEligibleCounts[cat.id].orEmpty()
                val catTotalTokens = catMap.values.sum()
                if (catTotalTokens == 0) continue

                var logProb = ln((catTotalTokens + 1.0) / (totalObservations + eligibleCategories.size))
                var matchedTrainedToken = false
                for (token in tokens) {
                    val count = catMap[token] ?: 0
                    if (count > 0) matchedTrainedToken = true
                    // Laplace smoothing
                    logProb += ln((count + 0.5) / (catTotalTokens + 0.5 * vocabSize))
                }
                if (matchedTrainedToken) {
                    logScores[cat.id] = logProb
                }
            }

            if (logScores.isNotEmpty()) {
                val maxLog = logScores.values.max()
                val expScores = logScores.mapValues { (_, v) -> exp(v - maxLog) }
                val sumExp = expScores.values.sum()
                val bestEntry = expScores.maxBy { it.value }
                val posterior = if (sumExp > 0) bestEntry.value / sumExp else 0.0
                if (posterior >= 0.55) {
                    return CategoryPrediction(
                        categoryId = bestEntry.key,
                        confidence = minOf(0.92, 0.72 + posterior * 0.20),
                        reason = "naive_bayes"
                    )
                }
            }
        }

        // 4. Seed keyword matching in full notification body
        for (cat in eligibleCategories) {
            for (kw in cat.seedKeywords) {
                val normKw = TextNormalizer.normalizeForMatching(kw)
                if (normKw.isBlank()) continue
                val wordBoundaryRegex = Regex("""\b${Regex.escape(normKw)}\b""")
                if (wordBoundaryRegex.containsMatchIn(normFull)) {
                    return CategoryPrediction(
                        categoryId = cat.id,
                        confidence = 0.82,
                        reason = "seed_text($normKw)"
                    )
                }
            }
        }

        return CategoryPrediction(
            categoryId = eligibleCategories.firstOrNull { it.id == fallbackId }?.id ?: eligibleCategories.first().id,
            confidence = 0.45,
            reason = "default_unclassified"
        )
    }
}

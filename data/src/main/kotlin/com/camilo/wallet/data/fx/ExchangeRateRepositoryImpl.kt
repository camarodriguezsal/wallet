package com.camilo.wallet.data.fx

import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.data.local.WalletDao
import com.camilo.wallet.data.local.toDomain
import com.camilo.wallet.data.local.toEntity
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.repository.ExchangeRateRepository
import com.camilo.wallet.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Anonymous multi-source Exchange Rate provider:
 * 1. jsDelivr CDN (@fawazahmed0/currency-api) — supports both @latest and historical @YYYY-MM-DD, 200+ currencies incl. COP
 * 2. Cloudflare Pages mirror ({date}.currency-api.pages.dev)
 * 3. Open ExchangeRate-API (open.er-api.com) for latest daily rates
 * 4. Official Colombian Superfinanciera TRM (datos.gov.co) fallback for USD <-> COP
 *
 * Strictly zero personal or transactional data is ever transmitted.
 */
class ExchangeRateRepositoryImpl(
    private val dao: WalletDao,
    private val settingsRepository: SettingsRepository,
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ExchangeRateRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeCachedRates(): Flow<List<ExchangeRateQuote>> {
        return dao.observeExchangeRates().map { entities ->
            entities.mapNotNull { it.toDomain() }
        }
    }

    override suspend fun getRate(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String
    ): Double = withContext(ioDispatcher) {
        if (from == to) return@withContext 1.0

        val normalizedDate = normalizeDateOrLatest(dateIso)
        val cached = dao.getExchangeRates().mapNotNull { it.toDomain() }

        // 1. Check exact date direct or USD-triangulated cache first
        findExactDateRate(from, to, normalizedDate, cached)?.let { return@withContext it }

        // 2. If online FX is allowed, fetch anonymous daily/historical table for USD (universal pivot)
        if (!settingsRepository.isOfflineFxOnly()) {
            val fetchResult = refreshRatesForCurrency(CurrencyCode.USD, normalizedDate)
            if (fetchResult.isSuccess) {
                val updatedCache = dao.getExchangeRates().mapNotNull { it.toDomain() }
                findExactDateRate(from, to, normalizedDate, updatedCache)?.let { return@withContext it }
                return@withContext getCachedOrFallbackRateSync(from, to, normalizedDate, updatedCache)
            }
        }

        // 3. Offline / fallback to nearest cached date or built-in reference rate
        getCachedOrFallbackRateSync(from, to, normalizedDate, cached)
    }

    override fun getCachedOrFallbackRateSync(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String,
        cachedQuotes: List<ExchangeRateQuote>
    ): Double {
        if (from == to) return 1.0
        val normalizedDate = normalizeDateOrLatest(dateIso)

        // Exact date match
        findExactDateRate(from, to, normalizedDate, cachedQuotes)?.let { return it }

        // Latest / most recent cached date match
        val sortedByRecent = cachedQuotes.sortedByDescending { it.fetchedAtEpochMillis }
        findDirectOrTriangulated(from, to, sortedByRecent)?.let { return it }

        // Built-in offline reference table (1 USD = X currency) so airplane-mode first run never fails
        val usdToFrom = OFFLINE_USD_REFERENCE_RATES[from] ?: 1.0
        val usdToTo = OFFLINE_USD_REFERENCE_RATES[to] ?: 1.0
        return usdToTo / usdToFrom
    }

    override suspend fun refreshRatesForCurrency(
        base: CurrencyCode,
        dateIso: String
    ): Result<Int> = withContext(ioDispatcher) {
        if (settingsRepository.isOfflineFxOnly()) {
            return@withContext Result.failure(IllegalStateException("Modo sin conexión de tasas activo"))
        }

        val dateTag = normalizeDateOrLatest(dateIso)
        val baseLower = base.name.lowercase()
        val nowMs = System.currentTimeMillis()
        val effectiveDateKey = if (dateTag == "latest") LocalDate.now().toString() else dateTag

        // Provider 1 & 2: fawazahmed0/currency-api (jsDelivr + Cloudflare Pages fallback)
        val cdnUrls = listOf(
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@$dateTag/v1/currencies/$baseLower.min.json" to "fawazahmed0 (jsDelivr)",
            "https://$dateTag.currency-api.pages.dev/v1/currencies/$baseLower.min.json" to "fawazahmed0 (Cloudflare)"
        )

        for ((url, providerLabel) in cdnUrls) {
            val quotes = runCatching { fetchFawazCurrencyTable(url, base, effectiveDateKey, providerLabel, nowMs) }
                .getOrNull()
            if (!quotes.isNullOrEmpty()) {
                persistQuotesWithLatestAlias(quotes, dateTag)
                return@withContext Result.success(quotes.size)
            }
        }

        // Provider 3: Open ExchangeRate-API (latest daily rates)
        val erQuotes = runCatching {
            fetchOpenErApiTable("https://open.er-api.com/v6/latest/${base.name}", base, effectiveDateKey, nowMs)
        }.getOrNull()
        if (!erQuotes.isNullOrEmpty()) {
            persistQuotesWithLatestAlias(erQuotes, dateTag)
            return@withContext Result.success(erQuotes.size)
        }

        // Provider 4: Official Colombian TRM (datos.gov.co) for USD <-> COP fallback
        if (base == CurrencyCode.USD || base == CurrencyCode.COP) {
            val trmQuotes = runCatching { fetchDatosGovCoTrm(effectiveDateKey, nowMs) }.getOrNull()
            if (!trmQuotes.isNullOrEmpty()) {
                persistQuotesWithLatestAlias(trmQuotes, dateTag)
                return@withContext Result.success(trmQuotes.size)
            }
        }

        Result.failure( IllegalStateException("No fue posible consultar las APIs de tasas de cambio") )
    }

    override suspend fun saveManualRate(
        base: CurrencyCode,
        target: CurrencyCode,
        dateIso: String,
        rate: Double
    ) = withContext(ioDispatcher) {
        if (base == target || rate <= 0.0) return@withContext
        val now = System.currentTimeMillis()
        val effectiveDate = if (dateIso == "latest") LocalDate.now().toString() else dateIso
        val entries = listOf(
            ExchangeRateQuote(effectiveDate, base, target, rate, "Manual", now).toEntity(),
            ExchangeRateQuote(effectiveDate, target, base, 1.0 / rate, "Manual", now).toEntity(),
            ExchangeRateQuote("latest", base, target, rate, "Manual", now).toEntity(),
            ExchangeRateQuote("latest", target, base, 1.0 / rate, "Manual", now).toEntity()
        )
        dao.upsertExchangeRates(entries)
    }

    private suspend fun persistQuotesWithLatestAlias(
        quotes: List<ExchangeRateQuote>,
        requestedDateTag: String
    ) {
        val entities = quotes.map { it.toEntity() }.toMutableList()
        if (requestedDateTag == "latest") {
            entities += quotes.map { it.copy(dateIso = "latest").toEntity() }
        }
        dao.upsertExchangeRates(entities)
    }

    private fun fetchFawazCurrencyTable(
        url: String,
        base: CurrencyCode,
        effectiveDateIso: String,
        providerName: String,
        nowMs: Long
    ): List<ExchangeRateQuote> {
        val body = executeGet(url) ?: return emptyList()
        val root = json.parseToJsonElement(body).jsonObject
        val ratesObj: JsonObject = root[base.name.lowercase()]?.jsonObject ?: return emptyList()

        return CurrencyCode.entries.mapNotNull { target ->
            if (target == base) return@mapNotNull null
            val rate = ratesObj[target.name.lowercase()]?.jsonPrimitive?.doubleOrNull
            if (rate != null && rate > 0.0) {
                ExchangeRateQuote(
                    dateIso = effectiveDateIso,
                    baseCurrency = base,
                    targetCurrency = target,
                    rate = rate,
                    provider = providerName,
                    fetchedAtEpochMillis = nowMs
                )
            } else {
                null
            }
        }
    }

    private fun fetchOpenErApiTable(
        url: String,
        base: CurrencyCode,
        effectiveDateIso: String,
        nowMs: Long
    ): List<ExchangeRateQuote> {
        val body = executeGet(url) ?: return emptyList()
        val root = json.parseToJsonElement(body).jsonObject
        val ratesObj = root["rates"]?.jsonObject ?: return emptyList()

        return CurrencyCode.entries.mapNotNull { target ->
            if (target == base) return@mapNotNull null
            val rate = ratesObj[target.name]?.jsonPrimitive?.doubleOrNull
            if (rate != null && rate > 0.0) {
                ExchangeRateQuote(
                    dateIso = effectiveDateIso,
                    baseCurrency = base,
                    targetCurrency = target,
                    rate = rate,
                    provider = "Open ExchangeRate-API",
                    fetchedAtEpochMillis = nowMs
                )
            } else {
                null
            }
        }
    }

    private fun fetchDatosGovCoTrm(
        effectiveDateIso: String,
        nowMs: Long
    ): List<ExchangeRateQuote> {
        val body = executeGet("https://www.datos.gov.co/resource/32sa-8pi3.json?\$limit=1&\$order=vigenciadesde%20DESC")
            ?: return emptyList()
        val arr = json.parseToJsonElement(body).jsonArray
        val firstObj = arr.firstOrNull()?.jsonObject ?: return emptyList()
        val trmValue = firstObj["valor"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return emptyList()
        if (trmValue <= 0.0) return emptyList()

        return listOf(
            ExchangeRateQuote(effectiveDateIso, CurrencyCode.USD, CurrencyCode.COP, trmValue, "TRM Superfinanciera (datos.gov.co)", nowMs),
            ExchangeRateQuote(effectiveDateIso, CurrencyCode.COP, CurrencyCode.USD, 1.0 / trmValue, "TRM Superfinanciera (datos.gov.co)", nowMs)
        )
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }

    private fun findExactDateRate(
        from: CurrencyCode,
        to: CurrencyCode,
        dateIso: String,
        quotes: List<ExchangeRateQuote>
    ): Double? {
        val matchingDate = quotes.filter { it.dateIso == dateIso }
        if (matchingDate.isEmpty()) return null
        return findDirectOrTriangulated(from, to, matchingDate)
    }

    private fun findDirectOrTriangulated(
        from: CurrencyCode,
        to: CurrencyCode,
        quotes: List<ExchangeRateQuote>
    ): Double? {
        quotes.firstOrNull { it.baseCurrency == from && it.targetCurrency == to }?.let { return it.rate }
        quotes.firstOrNull { it.baseCurrency == to && it.targetCurrency == from && it.rate > 0.0 }
            ?.let { return 1.0 / it.rate }

        // Triangulate through USD
        val usdToFrom = if (from == CurrencyCode.USD) 1.0 else {
            quotes.firstOrNull { it.baseCurrency == CurrencyCode.USD && it.targetCurrency == from }?.rate
                ?: quotes.firstOrNull { it.baseCurrency == from && it.targetCurrency == CurrencyCode.USD && it.rate > 0.0 }
                    ?.let { 1.0 / it.rate }
        }
        val usdToTo = if (to == CurrencyCode.USD) 1.0 else {
            quotes.firstOrNull { it.baseCurrency == CurrencyCode.USD && it.targetCurrency == to }?.rate
                ?: quotes.firstOrNull { it.baseCurrency == to && it.targetCurrency == CurrencyCode.USD && it.rate > 0.0 }
                    ?.let { 1.0 / it.rate }
        }
        if (usdToFrom != null && usdToTo != null && usdToFrom > 0.0) {
            return usdToTo / usdToFrom
        }
        return null
    }

    private fun normalizeDateOrLatest(dateIso: String): String {
        val clean = dateIso.trim()
        if (clean.isBlank() || clean.equals("latest", ignoreCase = true)) return "latest"
        val parsed = runCatching { LocalDate.parse(clean) }.getOrNull() ?: return "latest"
        // Historical FX APIs do not publish future dates beyond today
        return if (parsed.isAfter(LocalDate.now())) "latest" else parsed.toString()
    }

    companion object {
        private fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
        }

        val OFFLINE_USD_REFERENCE_RATES: Map<CurrencyCode, Double> = mapOf(
            CurrencyCode.USD to 1.0,
            CurrencyCode.COP to 4200.0,
            CurrencyCode.EUR to 0.92,
            CurrencyCode.MXN to 20.10,
            CurrencyCode.GBP to 0.79,
            CurrencyCode.BRL to 5.80,
            CurrencyCode.CLP to 970.0,
            CurrencyCode.PEN to 3.75,
            CurrencyCode.ARS to 1050.0,
            CurrencyCode.CAD to 1.40
        )
    }
}

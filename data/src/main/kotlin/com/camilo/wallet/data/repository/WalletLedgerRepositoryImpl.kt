package com.camilo.wallet.data.repository

import android.content.Context
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.data.local.NaiveBayesTokenEntity
import com.camilo.wallet.data.local.WalletDao
import com.camilo.wallet.data.local.toDomain
import com.camilo.wallet.data.local.toEntity
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.ExchangeRateQuote
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.MerchantMemoryRule
import com.camilo.wallet.domain.model.MonitoredAppConfig
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.nlp.BuiltInRulePacks
import com.camilo.wallet.domain.nlp.CountryRulePack
import com.camilo.wallet.domain.repository.LedgerBackupService
import com.camilo.wallet.domain.repository.SettingsRepository
import com.camilo.wallet.domain.repository.WalletLedgerRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class WalletLedgerRepositoryImpl(
    private val context: Context,
    private val dao: WalletDao,
    private val settingsRepository: SettingsRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : WalletLedgerRepository {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val seedMutex = Mutex()
    @Volatile
    private var cachedPacks: List<CountryRulePack>? = null

    override fun observeInstitutions(): Flow<List<FinancialInstitution>> =
        dao.observeInstitutions().map { list -> list.map { it.toDomain() } }

    override fun observeAccounts(): Flow<List<Account>> =
        dao.observeAccounts().map { list -> list.map { it.toDomain() } }

    override fun observeSubAccountSuggestions(): Flow<List<DiscoveredSubAccountSuggestion>> =
        dao.observeSubAccountSuggestions().map { list -> list.map { it.toDomain() } }

    override fun observeCategories(): Flow<List<Category>> =
        dao.observeCategories().map { list -> list.map { it.toDomain() } }

    override fun observeTransactions(): Flow<List<LedgerTransaction>> =
        dao.observeTransactions().map { list -> list.map { it.toDomain() } }

    override fun observeNotifications(): Flow<List<NotificationRecord>> =
        dao.observeNotifications().map { list -> list.map { it.toDomain() } }

    override fun observePendingReviewNotifications(): Flow<List<NotificationRecord>> =
        dao.observePendingNotifications().map { list -> list.map { it.toDomain() } }

    override fun observeMonitoredApps(): Flow<List<MonitoredAppConfig>> =
        dao.observeMonitoredApps().map { list -> list.map { it.toDomain() } }

    override fun observeAutoContributionRules(): Flow<List<AutoContributionRule>> =
        dao.observeAutoContributionRules().map { list -> list.map { it.toDomain() } }

    override suspend fun getInstitutionsSnapshot(): List<FinancialInstitution> =
        withContext(ioDispatcher) { dao.getInstitutions().map { it.toDomain() } }

    override suspend fun getAccountsSnapshot(): List<Account> =
        withContext(ioDispatcher) { dao.getAccounts().map { it.toDomain() } }

    override suspend fun getSubAccountSuggestionsSnapshot(): List<DiscoveredSubAccountSuggestion> =
        withContext(ioDispatcher) { dao.getSubAccountSuggestions().map { it.toDomain() } }

    override suspend fun getCategoriesSnapshot(): List<Category> =
        withContext(ioDispatcher) { dao.getCategories().map { it.toDomain() } }

    override suspend fun getTransactionsSnapshot(): List<LedgerTransaction> =
        withContext(ioDispatcher) { dao.getTransactions().map { it.toDomain() } }

    override suspend fun getNotificationsSnapshot(): List<NotificationRecord> =
        withContext(ioDispatcher) { dao.getNotifications().map { it.toDomain() } }

    override suspend fun getMonitoredAppsSnapshot(): List<MonitoredAppConfig> =
        withContext(ioDispatcher) { dao.getMonitoredApps().map { it.toDomain() } }

    override suspend fun getAutoContributionRulesSnapshot(): List<AutoContributionRule> =
        withContext(ioDispatcher) { dao.getAutoContributionRules().map { it.toDomain() } }

    override suspend fun getMerchantRulesSnapshot(): List<MerchantMemoryRule> =
        withContext(ioDispatcher) { dao.getMerchantRules().map { it.toDomain() } }

    override suspend fun getNaiveBayesTokenCountsSnapshot(): Map<String, Map<String, Int>> =
        withContext(ioDispatcher) {
            val rows = dao.getNaiveBayesTokens()
            rows.groupBy { it.categoryId }
                .mapValues { (_, items) -> items.associate { it.token to it.count } }
        }

    override suspend fun getActiveRulePacks(): List<CountryRulePack> = withContext(ioDispatcher) {
        cachedPacks?.let { return@withContext it }
        val loaded = runCatching {
            val files = context.assets.list("nlp_packs").orEmpty().filter { it.endsWith(".json") }
            files.mapNotNull { filename ->
                runCatching {
                    val content = context.assets.open("nlp_packs/$filename").bufferedReader().use { it.readText() }
                    json.decodeFromString<CountryRulePack>(content)
                }.getOrNull()
            }
        }.getOrNull().orEmpty()

        val packs = loaded.ifEmpty { BuiltInRulePacks.ALL_DEFAULT }
        cachedPacks = packs
        packs
    }

    override suspend fun upsertInstitution(institution: FinancialInstitution) =
        withContext(ioDispatcher) { dao.upsertInstitution(institution.toEntity()) }

    override suspend fun deleteInstitution(institutionId: String, moveTransactionsToOtros: Boolean) =
        withContext(ioDispatcher) {
            ensureOtrosAccountExists()
            val acctIds = dao.getAccounts().filter { it.institutionId == institutionId }.map { it.id }.toSet()
            handleTransactionsForDeletedAccounts(acctIds, moveTransactionsToOtros)
            dao.deleteSuggestionsByInstitution(institutionId)
            dao.deleteAccountsByInstitution(institutionId)
            dao.deleteInstitution(institutionId)
        }

    override suspend fun updateInstitutionsOrder(orderedInstitutionIds: List<String>) =
        withContext(ioDispatcher) {
            orderedInstitutionIds.forEachIndexed { index, id ->
                dao.updateInstitutionSortOrder(id, index)
            }
        }

    override suspend fun upsertAccount(account: Account) =
        withContext(ioDispatcher) { dao.upsertAccount(account.toEntity()) }

    override suspend fun deleteAccount(accountId: String, moveTransactionsToOtros: Boolean) =
        withContext(ioDispatcher) {
            if (accountId == DefaultCatalog.ACCT_OTROS_ID) return@withContext
            ensureOtrosAccountExists()
            val allAccounts = dao.getAccounts()
            val targetIds = (setOf(accountId) + allAccounts.filter { it.parentAccountId == accountId }.map { it.id })
            handleTransactionsForDeletedAccounts(targetIds, moveTransactionsToOtros)
            targetIds.forEach { dao.deleteAccount(it) }
        }

    override suspend fun updateAccountsOrder(orderedAccountIds: List<String>) =
        withContext(ioDispatcher) {
            orderedAccountIds.forEachIndexed { index, id ->
                dao.updateAccountSortOrder(id, index)
            }
        }

    private suspend fun handleTransactionsForDeletedAccounts(
        deletedAccountIds: Set<String>,
        moveTransactionsToOtros: Boolean
    ) {
        if (deletedAccountIds.isEmpty()) return
        val affectedTxs = dao.getTransactions().filter {
            it.accountId in deletedAccountIds || it.destinationAccountId in deletedAccountIds
        }
        if (moveTransactionsToOtros) {
            val updated = affectedTxs.map { tx ->
                tx.copy(
                    accountId = if (tx.accountId in deletedAccountIds) DefaultCatalog.ACCT_OTROS_ID else tx.accountId,
                    institutionId = if (tx.accountId in deletedAccountIds) null else tx.institutionId,
                    destinationAccountId = if (tx.destinationAccountId in deletedAccountIds) DefaultCatalog.ACCT_OTROS_ID else tx.destinationAccountId
                )
            }
            if (updated.isNotEmpty()) dao.upsertTransactions(updated)
        } else {
            affectedTxs.forEach { dao.deleteTransaction(it.id) }
        }
        // Remove any auto-contribution rules pointing to deleted accounts
        dao.getAutoContributionRules()
            .filter { it.targetAccountId in deletedAccountIds || it.sourceAccountId in deletedAccountIds }
            .forEach { dao.deleteAutoContributionRule(it.id) }
        // Clear Google Wallet link if the linked account was deleted so it safely falls back to "Otros"
        val currentGwLinked = settingsRepository.getGoogleWalletLinkedAccountId()
        if (currentGwLinked != null && currentGwLinked in deletedAccountIds) {
            settingsRepository.setGoogleWalletLinkedAccountId(null)
        }
    }

    private suspend fun ensureOtrosAccountExists() {
        val existing = dao.getAccounts().any { it.id == DefaultCatalog.ACCT_OTROS_ID }
        if (!existing) {
            dao.upsertAccount(
                Account(
                    id = DefaultCatalog.ACCT_OTROS_ID,
                    institutionId = null,
                    parentAccountId = null,
                    name = "Otros",
                    type = AccountType.GLOBAL_INSTITUTION,
                    currency = CurrencyCode.COP,
                    colorHex = DefaultCatalog.OTROS_COLOR_HEX
                ).toEntity()
            )
        }
    }

    override suspend fun upsertSubAccountSuggestion(suggestion: DiscoveredSubAccountSuggestion) =
        withContext(ioDispatcher) { dao.upsertSubAccountSuggestion(suggestion.toEntity()) }

    override suspend fun upsertCategory(category: Category) =
        withContext(ioDispatcher) { dao.upsertCategory(category.toEntity()) }

    override suspend fun deleteCategory(categoryId: String) =
        withContext(ioDispatcher) {
            if (categoryId == DefaultCatalog.CAT_OTHER_EXPENSE || categoryId == DefaultCatalog.CAT_OTHER_INCOME) {
                return@withContext
            }
            val affectedTxs = dao.getTransactions().filter { it.categoryId == categoryId }
            if (affectedTxs.isNotEmpty()) {
                val updated = affectedTxs.map { tx ->
                    val fallbackCat = if (tx.type == TransactionType.INCOME.name) {
                        DefaultCatalog.CAT_OTHER_INCOME
                    } else {
                        DefaultCatalog.CAT_OTHER_EXPENSE
                    }
                    tx.copy(categoryId = fallbackCat)
                }
                dao.upsertTransactions(updated)
            }
            dao.deleteCategory(categoryId)
        }

    override suspend fun upsertTransaction(transaction: LedgerTransaction) =
        withContext(ioDispatcher) { dao.upsertTransaction(transaction.toEntity()) }

    override suspend fun deleteTransaction(transactionId: String) =
        withContext(ioDispatcher) { dao.deleteTransaction(transactionId) }

    override suspend fun deleteTransactions(transactionIds: List<String>) =
        withContext(ioDispatcher) {
            if (transactionIds.isNotEmpty()) {
                dao.deleteTransactions(transactionIds)
            }
        }

    override suspend fun upsertNotification(record: NotificationRecord) =
        withContext(ioDispatcher) { dao.upsertNotification(record.toEntity()) }

    override suspend fun deleteNotifications(notificationIds: List<String>) =
        withContext(ioDispatcher) {
            if (notificationIds.isNotEmpty()) {
                dao.deleteNotifications(notificationIds)
            }
        }

    override suspend fun upsertMonitoredApp(config: MonitoredAppConfig) =
        withContext(ioDispatcher) { dao.upsertMonitoredApp(config.toEntity()) }

    override suspend fun upsertAutoContributionRule(rule: AutoContributionRule) =
        withContext(ioDispatcher) { dao.upsertAutoContributionRule(rule.toEntity()) }

    override suspend fun deleteAutoContributionRule(ruleId: String) =
        withContext(ioDispatcher) { dao.deleteAutoContributionRule(ruleId) }

    override suspend fun trainMerchantAndTokens(
        normalizedMerchant: String,
        categoryId: String,
        preferredAccountId: String?,
        tokens: List<String>
    ) = withContext(ioDispatcher) {
        val existingRules = dao.getMerchantRules()
        val prev = existingRules.firstOrNull { it.normalizedMerchant == normalizedMerchant }
        val updatedRule = MerchantMemoryRule(
            normalizedMerchant = normalizedMerchant,
            categoryId = categoryId,
            preferredAccountId = preferredAccountId ?: prev?.preferredAccountId,
            confirmationsCount = (prev?.confirmationsCount ?: 0) + 1
        )
        dao.upsertMerchantRule(updatedRule.toEntity())

        if (tokens.isNotEmpty()) {
            val existingTokens = dao.getNaiveBayesTokens()
                .filter { it.categoryId == categoryId }
                .associateBy { it.token }
            val updatedEntities = tokens.map { token ->
                val oldCount = existingTokens[token]?.count ?: 0
                NaiveBayesTokenEntity(categoryId = categoryId, token = token, count = oldCount + 1)
            }
            dao.upsertNaiveBayesTokens(updatedEntities)
        }
    }

    override suspend fun reassignTransactionsByDigits(
        institutionId: String,
        globalAccountId: String,
        extractedDigits: String,
        newSubAccountId: String
    ) = withContext(ioDispatcher) {
        val notifsById = dao.getNotifications().associateBy { it.id }
        val updated = dao.getTransactions().mapNotNull { txEntity ->
            val domainTx = txEntity.toDomain()
            val matchesGlobal = domainTx.accountId == globalAccountId
            val matchesDigits = domainTx.note.contains("*$extractedDigits") ||
                domainTx.linkedNotificationIds.any { notifsById[it]?.extractedDigits == extractedDigits }
            if (matchesGlobal && matchesDigits) {
                domainTx.copy(accountId = newSubAccountId).toEntity()
            } else {
                null
            }
        }
        if (updated.isNotEmpty()) {
            dao.upsertTransactions(updated)
        }
    }

    override suspend fun ensureSeeded() = withContext(ioDispatcher) {
        seedMutex.withLock {
            if (dao.getCategories().isEmpty()) {
                dao.upsertCategories(DefaultCatalog.categories.map { it.toEntity() })
            }
            ensureOtrosAccountExists()

            val alreadySeeded = settingsRepository.hasCompletedInitialSeed()
            if (!alreadySeeded && dao.getInstitutions().isEmpty()) {
                val instEntities = DefaultCatalog.defaultColombianInstitutions.map { it.toEntity() }
                dao.upsertInstitutions(instEntities)

                val defaultAccounts = DefaultCatalog.defaultColombianInstitutions.mapIndexed { idx, inst ->
                    val isWallet = inst.institutionKey in setOf("nequi", "daviplata")
                    Account(
                        id = "acct_global_${inst.institutionKey}",
                        institutionId = inst.id,
                        parentAccountId = null,
                        name = if (isWallet) inst.name else "${inst.name} (Global)",
                        type = if (isWallet) AccountType.DIGITAL_WALLET else AccountType.GLOBAL_INSTITUTION,
                        currency = CurrencyCode.COP,
                        colorHex = inst.colorHex,
                        sortOrder = idx
                    ).toEntity()
                } + Account(
                    id = DefaultCatalog.ACCT_CASH_COP_ID,
                    institutionId = null,
                    parentAccountId = null,
                    name = "Efectivo COP",
                    type = AccountType.CASH,
                    currency = CurrencyCode.COP,
                    colorHex = DefaultCatalog.CASH_COLOR_HEX
                ).toEntity()

                dao.upsertAccounts(defaultAccounts)

                val defaultApps = buildList {
                    DefaultCatalog.defaultColombianInstitutions.forEach { inst ->
                        inst.linkedPackageNames.forEach { pkg ->
                            add(
                                MonitoredAppConfig(
                                    packageName = pkg,
                                    displayName = inst.name,
                                    isEnabled = true,
                                    isLikelyFinancialOrSms = true,
                                    linkedInstitutionId = inst.id
                                ).toEntity()
                            )
                        }
                    }
                    add(
                        MonitoredAppConfig(
                            packageName = "com.google.android.apps.messaging",
                            displayName = "Mensajes SMS (Google)",
                            isEnabled = true,
                            isLikelyFinancialOrSms = true
                        ).toEntity()
                    )
                    add(
                        MonitoredAppConfig(
                            packageName = "com.samsung.android.messaging",
                            displayName = "Mensajes SMS (Samsung)",
                            isEnabled = true,
                            isLikelyFinancialOrSms = true
                        ).toEntity()
                    )
                    add(
                        MonitoredAppConfig(
                            packageName = "com.google.android.apps.walletnfcrel",
                            displayName = "Google Wallet",
                            isEnabled = true,
                            isLikelyFinancialOrSms = true
                        ).toEntity()
                    )
                }
                dao.upsertMonitoredApps(defaultApps)
                settingsRepository.markInitialSeedCompleted()
            } else if (!alreadySeeded) {
                // Existing install upgraded -> mark seeded so deleted default banks never re-appear!
                settingsRepository.markInitialSeedCompleted()
            }
        }
    }
}

@Serializable
data class FullWalletBackupPayload(
    val version: Int = 2,
    val exportedAtEpochMillis: Long,
    val institutions: List<FinancialInstitution>,
    val accounts: List<Account>,
    val categories: List<Category>,
    val transactions: List<LedgerTransaction>,
    val notifications: List<NotificationRecord>,
    val merchantRules: List<MerchantMemoryRule>,
    val exchangeRates: List<ExchangeRateQuote>,
    val autoContributionRules: List<AutoContributionRule> = emptyList()
)

class LedgerBackupServiceImpl(
    private val dao: WalletDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : LedgerBackupService {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    override suspend fun exportFullBackupJson(): String = withContext(ioDispatcher) {
        val payload = FullWalletBackupPayload(
            exportedAtEpochMillis = System.currentTimeMillis(),
            institutions = dao.getInstitutions().map { it.toDomain() },
            accounts = dao.getAccounts().map { it.toDomain() },
            categories = dao.getCategories().map { it.toDomain() },
            transactions = dao.getTransactions().map { it.toDomain() },
            notifications = dao.getNotifications().map { it.toDomain() },
            merchantRules = dao.getMerchantRules().map { it.toDomain() },
            exchangeRates = dao.getExchangeRates().mapNotNull { it.toDomain() },
            autoContributionRules = dao.getAutoContributionRules().map { it.toDomain() }
        )
        json.encodeToString(payload)
    }

    override suspend fun importFullBackupJson(jsonPayload: String): Result<Int> = withContext(ioDispatcher) {
        runCatching {
            val payload = json.decodeFromString<FullWalletBackupPayload>(jsonPayload)
            dao.upsertInstitutions(payload.institutions.map { it.toEntity() })
            dao.upsertAccounts(payload.accounts.map { it.toEntity() })
            dao.upsertCategories(payload.categories.map { it.toEntity() })
            dao.upsertTransactions(payload.transactions.map { it.toEntity() })
            dao.upsertNotifications(payload.notifications.map { it.toEntity() })
            dao.upsertMerchantRules(payload.merchantRules.map { it.toEntity() })
            dao.upsertExchangeRates(payload.exchangeRates.map { it.toEntity() })
            if (payload.autoContributionRules.isNotEmpty()) {
                dao.upsertAutoContributionRules(payload.autoContributionRules.map { it.toEntity() })
            }
            payload.transactions.size
        }
    }

    override suspend fun exportTransactionsCsv(): String = withContext(ioDispatcher) {
        val accountsById = dao.getAccounts().associate { it.id to it.name }
        val categoriesById = dao.getCategories().associate { it.id to it.name }
        val sb = StringBuilder()
        sb.appendLine("Fecha,Estado,Tipo,Comercio,MontoOriginal,MonedaOriginal,MontoCuenta,MonedaCuenta,TasaAplicada,Cuenta,CuentaDestino,Categoria,Fuente,Nota")
        for (entity in dao.getTransactions()) {
            val tx = entity.toDomain()
            val row = listOf(
                tx.dateIso,
                tx.lifecycleStatus.name,
                tx.type.name,
                escapeCsv(tx.merchantName),
                "%.2f".format(tx.originalMoney.toMajorDouble()),
                tx.originalMoney.currency.name,
                "%.2f".format(tx.accountMoney.toMajorDouble()),
                tx.accountMoney.currency.name,
                "%.6f".format(tx.txToAccountRate),
                escapeCsv(accountsById[tx.accountId] ?: tx.accountId),
                escapeCsv(tx.destinationAccountId?.let { accountsById[it] }.orEmpty()),
                escapeCsv(tx.categoryId?.let { categoriesById[it] }.orEmpty()),
                tx.source.name,
                escapeCsv(tx.note)
            )
            sb.appendLine(row.joinToString(","))
        }
        sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains("\n")) {
            "\"$clean\""
        } else {
            clean
        }
    }
}

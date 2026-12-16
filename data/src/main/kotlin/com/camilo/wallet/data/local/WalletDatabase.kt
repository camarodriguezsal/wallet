package com.camilo.wallet.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "institutions")
data class InstitutionEntity(
    @PrimaryKey val id: String,
    val institutionKey: String,
    val name: String,
    val countryCode: String,
    val linkedPackagesPipe: String,
    val smsSendersPipe: String,
    val routingMode: String,
    val colorHex: Long,
    val iconKey: String,
    val sortOrder: Int = 0
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val institutionId: String?,
    val parentAccountId: String?,
    val name: String,
    val type: String,
    val currency: String,
    val accountNumberHint: String?,
    val initialBalanceMinor: Long,
    val creditLimitMinor: Long?,
    val colorHex: Long,
    val isArchived: Boolean,
    val sortOrder: Int = 0
)

@Entity(tableName = "sub_account_suggestions")
data class SubAccountSuggestionEntity(
    @PrimaryKey val id: String,
    val institutionId: String,
    val institutionName: String,
    val extractedDigits: String,
    val inferredType: String,
    val inferredCurrency: String,
    val sampleNotificationText: String,
    val occurrenceCount: Int,
    val status: String,
    val createdAccountId: String?,
    val firstSeenEpochMillis: Long
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val iconKey: String,
    val colorHex: Long,
    val seedKeywordsPipe: String
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val originalAmountMinor: Long,
    val originalCurrency: String,
    val accountAmountMinor: Long,
    val accountCurrency: String,
    val txToAccountRate: Double,
    val accountId: String,
    val institutionId: String?,
    val destinationAccountId: String?,
    val destinationAmountMinor: Long?,
    val destinationCurrency: String?,
    val categoryId: String?,
    val merchantName: String,
    val note: String,
    val timestampEpochMillis: Long,
    val dateIso: String,
    val lifecycleStatus: String,
    val pairedReversalNotificationId: String?,
    val source: String,
    val linkedNotificationIdsPipe: String,
    val autoContributionRuleId: String? = null
)

@Entity(tableName = "auto_contribution_rules")
data class AutoContributionRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isEnabled: Boolean,
    val targetAccountId: String,
    val fundingMode: String,
    val sourceAccountId: String?,
    val incomeCategoryId: String?,
    val triggerType: String,
    val frequency: String,
    val dayOfMonth: Int,
    val dayOfWeek: Int,
    val customIntervalDays: Int,
    val fixedAmountMinor: Long,
    val fixedCurrency: String,
    val nextExecutionDateIso: String,
    val lastExecutedDateIso: String?,
    val incomeTriggerAccountId: String?,
    val incomeTriggerCategoryId: String?,
    val minIncomeAmountMinor: Long,
    val calculationMode: String,
    val percentageValue: Double,
    val targetGoalAmountMinor: Long?,
    val targetGoalCurrency: String?,
    val totalContributedInTargetMinor: Long
)

@Entity(tableName = "notifications")
data class NotificationRecordEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val appDisplayName: String,
    val title: String,
    val body: String,
    val postedAtEpochMillis: Long,
    val processingStatus: String,
    val extractedAmountMinor: Long?,
    val extractedCurrency: String?,
    val extractedMerchant: String?,
    val extractedDigits: String?,
    val inferredAccountType: String?,
    val suggestedIntent: String?,
    val suggestedInstitutionId: String?,
    val suggestedAccountId: String?,
    val suggestedDestinationAccountId: String?,
    val suggestedCategoryId: String?,
    val candidateReversalTxIdsPipe: String,
    val confidence: Double,
    val matchedRuleId: String?,
    val linkedTransactionId: String?
)

@Entity(tableName = "monitored_apps")
data class MonitoredAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val isEnabled: Boolean,
    val isLikelyFinancialOrSms: Boolean,
    val linkedInstitutionId: String?
)

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val normalizedMerchant: String,
    val categoryId: String,
    val preferredAccountId: String?,
    val confirmationsCount: Int
)

@Entity(tableName = "naive_bayes_tokens", primaryKeys = ["categoryId", "token"])
data class NaiveBayesTokenEntity(
    val categoryId: String,
    val token: String,
    val count: Int
)

@Entity(tableName = "exchange_rates", primaryKeys = ["dateIso", "baseCurrency", "targetCurrency"])
data class ExchangeRateEntity(
    val dateIso: String,
    val baseCurrency: String,
    val targetCurrency: String,
    val rate: Double,
    val provider: String,
    val fetchedAtEpochMillis: Long
)

@Dao
interface WalletDao {
    @Query("SELECT * FROM institutions ORDER BY sortOrder ASC, name ASC")
    fun observeInstitutions(): Flow<List<InstitutionEntity>>

    @Query("SELECT * FROM institutions ORDER BY sortOrder ASC, name ASC")
    suspend fun getInstitutions(): List<InstitutionEntity>

    @Upsert
    suspend fun upsertInstitution(entity: InstitutionEntity)

    @Upsert
    suspend fun upsertInstitutions(entities: List<InstitutionEntity>)

    @Query("DELETE FROM institutions WHERE id = :institutionId")
    suspend fun deleteInstitution(institutionId: String)

    @Query("UPDATE institutions SET sortOrder = :sortOrder WHERE id = :institutionId")
    suspend fun updateInstitutionSortOrder(institutionId: String, sortOrder: Int)

    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, sortOrder ASC, name ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, name ASC")
    suspend fun getAccounts(): List<AccountEntity>

    @Upsert
    suspend fun upsertAccount(entity: AccountEntity)

    @Upsert
    suspend fun upsertAccounts(entities: List<AccountEntity>)

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccount(accountId: String)

    @Query("DELETE FROM accounts WHERE institutionId = :institutionId")
    suspend fun deleteAccountsByInstitution(institutionId: String)

    @Query("UPDATE accounts SET sortOrder = :sortOrder WHERE id = :accountId")
    suspend fun updateAccountSortOrder(accountId: String, sortOrder: Int)

    @Query("SELECT * FROM sub_account_suggestions ORDER BY firstSeenEpochMillis DESC")
    fun observeSubAccountSuggestions(): Flow<List<SubAccountSuggestionEntity>>

    @Query("SELECT * FROM sub_account_suggestions")
    suspend fun getSubAccountSuggestions(): List<SubAccountSuggestionEntity>

    @Upsert
    suspend fun upsertSubAccountSuggestion(entity: SubAccountSuggestionEntity)

    @Query("DELETE FROM sub_account_suggestions WHERE institutionId = :institutionId")
    suspend fun deleteSuggestionsByInstitution(institutionId: String)

    @Query("SELECT * FROM categories")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getCategories(): List<CategoryEntity>

    @Upsert
    suspend fun upsertCategory(entity: CategoryEntity)

    @Upsert
    suspend fun upsertCategories(entities: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT * FROM transactions ORDER BY timestampEpochMillis DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampEpochMillis DESC")
    suspend fun getTransactions(): List<TransactionEntity>

    @Upsert
    suspend fun upsertTransaction(entity: TransactionEntity)

    @Upsert
    suspend fun upsertTransactions(entities: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteTransactions(ids: List<String>)

    @Query("SELECT * FROM notifications ORDER BY postedAtEpochMillis DESC")
    fun observeNotifications(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT * FROM notifications WHERE processingStatus = 'PENDING_REVIEW' ORDER BY postedAtEpochMillis DESC")
    fun observePendingNotifications(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT * FROM notifications ORDER BY postedAtEpochMillis DESC")
    suspend fun getNotifications(): List<NotificationRecordEntity>

    @Upsert
    suspend fun upsertNotification(entity: NotificationRecordEntity)

    @Upsert
    suspend fun upsertNotifications(entities: List<NotificationRecordEntity>)

    @Query("DELETE FROM notifications WHERE id IN (:ids)")
    suspend fun deleteNotifications(ids: List<String>)

    @Query("SELECT * FROM monitored_apps ORDER BY displayName COLLATE NOCASE ASC")
    fun observeMonitoredApps(): Flow<List<MonitoredAppEntity>>

    @Query("SELECT * FROM monitored_apps")
    suspend fun getMonitoredApps(): List<MonitoredAppEntity>

    @Upsert
    suspend fun upsertMonitoredApp(entity: MonitoredAppEntity)

    @Upsert
    suspend fun upsertMonitoredApps(entities: List<MonitoredAppEntity>)

    @Query("SELECT * FROM merchant_rules")
    suspend fun getMerchantRules(): List<MerchantRuleEntity>

    @Upsert
    suspend fun upsertMerchantRule(entity: MerchantRuleEntity)

    @Upsert
    suspend fun upsertMerchantRules(entities: List<MerchantRuleEntity>)

    @Query("SELECT * FROM naive_bayes_tokens")
    suspend fun getNaiveBayesTokens(): List<NaiveBayesTokenEntity>

    @Upsert
    suspend fun upsertNaiveBayesTokens(entities: List<NaiveBayesTokenEntity>)

    @Query("SELECT * FROM exchange_rates")
    fun observeExchangeRates(): Flow<List<ExchangeRateEntity>>

    @Query("SELECT * FROM exchange_rates")
    suspend fun getExchangeRates(): List<ExchangeRateEntity>

    @Upsert
    suspend fun upsertExchangeRates(entities: List<ExchangeRateEntity>)

    @Query("SELECT * FROM auto_contribution_rules ORDER BY isEnabled DESC, name ASC")
    fun observeAutoContributionRules(): Flow<List<AutoContributionRuleEntity>>

    @Query("SELECT * FROM auto_contribution_rules ORDER BY isEnabled DESC, name ASC")
    suspend fun getAutoContributionRules(): List<AutoContributionRuleEntity>

    @Upsert
    suspend fun upsertAutoContributionRule(entity: AutoContributionRuleEntity)

    @Upsert
    suspend fun upsertAutoContributionRules(entities: List<AutoContributionRuleEntity>)

    @Query("DELETE FROM auto_contribution_rules WHERE id = :ruleId")
    suspend fun deleteAutoContributionRule(ruleId: String)
}

@Database(
    entities = [
        InstitutionEntity::class,
        AccountEntity::class,
        SubAccountSuggestionEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        NotificationRecordEntity::class,
        MonitoredAppEntity::class,
        MerchantRuleEntity::class,
        NaiveBayesTokenEntity::class,
        ExchangeRateEntity::class,
        AutoContributionRuleEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class WalletDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao

    companion object {
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN autoContributionRuleId TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auto_contribution_rules` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `targetAccountId` TEXT NOT NULL,
                        `fundingMode` TEXT NOT NULL,
                        `sourceAccountId` TEXT,
                        `incomeCategoryId` TEXT,
                        `triggerType` TEXT NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `dayOfMonth` INTEGER NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `customIntervalDays` INTEGER NOT NULL,
                        `fixedAmountMinor` INTEGER NOT NULL,
                        `fixedCurrency` TEXT NOT NULL,
                        `nextExecutionDateIso` TEXT NOT NULL,
                        `lastExecutedDateIso` TEXT,
                        `incomeTriggerAccountId` TEXT,
                        `incomeTriggerCategoryId` TEXT,
                        `minIncomeAmountMinor` INTEGER NOT NULL,
                        `calculationMode` TEXT NOT NULL,
                        `percentageValue` REAL NOT NULL,
                        `targetGoalAmountMinor` INTEGER,
                        `targetGoalCurrency` TEXT,
                        `totalContributedInTargetMinor` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE institutions ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE accounts ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                // Give Bancolombia top default priority if present
                db.execSQL("UPDATE institutions SET sortOrder = 0 WHERE institutionKey = 'bancolombia'")
                db.execSQL("UPDATE institutions SET sortOrder = 1 WHERE institutionKey = 'davivienda'")
                db.execSQL("UPDATE institutions SET sortOrder = 2 WHERE institutionKey = 'nu_co'")
                db.execSQL("UPDATE institutions SET sortOrder = 3 WHERE institutionKey = 'lulo'")
                db.execSQL("UPDATE institutions SET sortOrder = 4 WHERE institutionKey = 'daviplata'")
                db.execSQL("UPDATE institutions SET sortOrder = 5 WHERE institutionKey = 'nequi'")
                // Split existing "Davivienda / DaviPlata" cleanly into "Davivienda" and update monitored app labels
                db.execSQL(
                    """
                    UPDATE institutions
                    SET name = 'Davivienda',
                        linkedPackagesPipe = 'com.davivienda.daviviendaapp',
                        smsSendersPipe = '85888|898999|davivienda'
                    WHERE id = 'inst_davivienda' AND name LIKE '%DaviPlata%'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE accounts
                    SET name = 'Davivienda (Global)'
                    WHERE institutionId = 'inst_davivienda' AND name LIKE '%DaviPlata%'
                    """.trimIndent()
                )
                db.execSQL(
                    "UPDATE monitored_apps SET displayName = 'Davivienda' WHERE packageName = 'com.davivienda.daviviendaapp'"
                )
                db.execSQL(
                    "UPDATE monitored_apps SET displayName = 'DaviPlata', linkedInstitutionId = 'inst_daviplata' WHERE packageName = 'com.davivienda.daviplataapp'"
                )
            }
        }

        fun create(context: android.content.Context): WalletDatabase {
            return androidx.room.Room.databaseBuilder(
                context,
                WalletDatabase::class.java,
                "custom_wallet_ledger.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }

        fun createDao(context: android.content.Context): WalletDao = create(context).walletDao()
    }
}

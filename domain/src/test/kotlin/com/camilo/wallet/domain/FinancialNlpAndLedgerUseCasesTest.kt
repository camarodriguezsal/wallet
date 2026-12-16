package com.camilo.wallet.domain

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.EvolutionGroupingMode
import com.camilo.wallet.domain.model.EvolutionRangePreset
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.RawNotificationInput
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.usecase.ApproveNotificationDraftUseCase
import com.camilo.wallet.domain.usecase.NotificationProcessResult
import com.camilo.wallet.domain.usecase.ObserveDashboardSummaryUseCase
import com.camilo.wallet.domain.usecase.ProcessIncomingNotificationUseCase
import com.camilo.wallet.domain.usecase.RecordManualTransactionUseCase
import com.camilo.wallet.domain.usecase.ResolveSubAccountSuggestionUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class FinancialNlpAndLedgerUseCasesTest {

    private lateinit var ledgerRepo: FakeWalletLedgerRepository
    private lateinit var fxRepo: FakeExchangeRateRepository
    private lateinit var settingsRepo: FakeSettingsRepository
    private lateinit var processNotification: ProcessIncomingNotificationUseCase
    private lateinit var approveDraft: ApproveNotificationDraftUseCase
    private lateinit var resolveSubAccount: ResolveSubAccountSuggestionUseCase
    private lateinit var recordManual: RecordManualTransactionUseCase
    private lateinit var observeDashboard: ObserveDashboardSummaryUseCase

    private val dec8NoonMs = LocalDate.of(2026, 12, 8)
        .atTime(12, 0)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    @BeforeEach
    fun setUp() {
        ledgerRepo = FakeWalletLedgerRepository()
        fxRepo = FakeExchangeRateRepository()
        settingsRepo = FakeSettingsRepository(CurrencyCode.COP)
        processNotification = ProcessIncomingNotificationUseCase(ledgerRepo, fxRepo, settingsRepo)
        approveDraft = ApproveNotificationDraftUseCase(ledgerRepo, fxRepo)
        resolveSubAccount = ResolveSubAccountSuggestionUseCase(ledgerRepo)
        recordManual = RecordManualTransactionUseCase(ledgerRepo, fxRepo)
        observeDashboard = ObserveDashboardSummaryUseCase(ledgerRepo, fxRepo, settingsRepo)
    }

    @Test
    fun `filters unmonitored apps, OTP noise, smishing links, and logs declined cards safely`() = runTest {
        // 1. Unmonitored app (Instagram) -> ignored completely
        val unmonitored = processNotification(
            RawNotificationInput(
                packageName = "com.instagram.android",
                title = "Instagram",
                body = "Pagaste $50.000 por anuncio",
                postedAtEpochMillis = dec8NoonMs
            )
        )
        assertThat(unmonitored).isEqualTo(NotificationProcessResult.IgnoredUnmonitoredApp)

        // 2. OTP / Clave dinámica -> IGNORED_NOISE
        val otp = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Tu clave dinamica para realizar la transaccion por $100.000 es 482910.",
                postedAtEpochMillis = dec8NoonMs + 1000
            )
        ) as NotificationProcessResult.Recorded
        assertThat(otp.notification.processingStatus).isEqualTo(NotificationProcessingStatus.IGNORED_NOISE)

        // 3. Smishing SMS with phishing link -> BLOCKED_SMISHING
        val smishing = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "899123",
                body = "Bancolombia: Compra por $950.000 en proceso. Cancela aqui https://bit.ly/bcol-alerta",
                postedAtEpochMillis = dec8NoonMs + 2000
            )
        ) as NotificationProcessResult.Recorded
        assertThat(smishing.notification.processingStatus).isEqualTo(NotificationProcessingStatus.BLOCKED_SMISHING)

        // 4. Declined purchase -> DECLINED_INFO, zero approved spend
        val declined = processNotification(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Nu",
                body = "Compra rechazada por $180.000,00 en FALABELLA por cupo insuficiente en tu tarjeta *4321",
                postedAtEpochMillis = dec8NoonMs + 3000
            )
        ) as NotificationProcessResult.Recorded
        assertThat(declined.notification.processingStatus).isEqualTo(NotificationProcessingStatus.DECLINED_INFO)

        val approvedTxs = ledgerRepo.getTransactionsSnapshot()
            .filter { it.lifecycleStatus == TransactionLifecycleStatus.APPROVED }
        assertThat(approvedTxs).hasSize(0)
    }

    @Test
    fun `deduplicates double notifications across Google Wallet + Bank and Push + SMS`() = runTest {
        // First create sub-account Visa *1234 under Bancolombia so both apps resolve *1234
        ledgerRepo.ensureSeeded()
        ledgerRepo.upsertAccount(
            Account(
                id = "acct_bcol_visa_1234",
                institutionId = "inst_bancolombia",
                parentAccountId = "acct_global_bancolombia",
                name = "Visa Bancolombia",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.COP,
                accountNumberHint = "1234"
            )
        )

        // Notification 1: Google Wallet NFC Tap
        val gwallet = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.walletnfcrel",
                title = "CREPES Y WAFFLES",
                body = "Pagaste $ 38.500 con Visa •••• 1234",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(gwallet.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)

        // Notification 2 (7 seconds later): Bancolombia Push for exact same purchase
        val bankPush = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia le informa Compra por $38.500,00 en CREPES Y WAFFLES POBLADO T.Cred *1234",
                postedAtEpochMillis = dec8NoonMs + 7_000
            )
        ) as NotificationProcessResult.Recorded
        assertThat(bankPush.notification.processingStatus).isEqualTo(NotificationProcessingStatus.MERGED_DUPLICATE)

        // Notification 3 (25 seconds later): SMS from Bancolombia for exact same purchase
        val bankSms = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "85594",
                body = "Bancolombia: Compra por $38,500.00 en CREPES Y WAFFLES con T.Cred *1234. Saldo: $2,000,000",
                postedAtEpochMillis = dec8NoonMs + 25_000
            )
        ) as NotificationProcessResult.Recorded
        assertThat(bankSms.notification.processingStatus).isEqualTo(NotificationProcessingStatus.MERGED_DUPLICATE)

        val allTxs = ledgerRepo.getTransactionsSnapshot()
        assertThat(allTxs).hasSize(1)
        assertThat(allTxs.first().linkedNotificationIds).hasSize(3)
        assertThat(allTxs.first().categoryId).isEqualTo(DefaultCatalog.CAT_DINING)
    }

    @Test
    fun `pairs approved purchase with reversal notification restoring net spend to zero`() = runTest {
        // 1. Approved purchase in Rappi for $48.900
        val purchase = processNotification(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprobada",
                body = "Compra aprobada por $48.900,00 en RAPPI COLOMBIA con tu tarjeta *7744",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(purchase.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(purchase.affectedTransaction?.lifecycleStatus).isEqualTo(TransactionLifecycleStatus.APPROVED)

        // 2. Order cancelled 20 minutes later -> Reversal notification arrives
        val reversal = processNotification(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra reversada",
                body = "Se reverso tu compra por $48.900,00 en RAPPI COLOMBIA en tu tarjeta *7744",
                postedAtEpochMillis = dec8NoonMs + 20 * 60_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(reversal.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_REVERSED)

        val txs = ledgerRepo.getTransactionsSnapshot()
        assertThat(txs).hasSize(1)
        assertThat(txs.first().lifecycleStatus).isEqualTo(TransactionLifecycleStatus.REVERSED)
        assertThat(txs.first().pairedReversalNotificationId).isEqualTo(reversal.notification.id)

        // Verify dashboard monthly expense is 0!
        observeDashboard(YearMonth.of(2026, 12)).test {
            val summary = awaitItem()
            assertThat(summary.currentMonthExpenseInBase.amountMinor).isEqualTo(0L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `discovers sub-accounts from bank messages, names them, and retroactively migrates transactions`() = runTest {
        // Bancolombia initially only has its Global Account. A message arrives with T.Cred *9988!
        val firstRes = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia le informa Compra por $120.000,00 en EXITO POBLADO T.Cred *9988",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded

        // Initially posted to Bancolombia Global + creates a DiscoveredSubAccountSuggestion for *9988
        assertThat(firstRes.affectedTransaction?.accountId).isEqualTo("acct_global_bancolombia")
        assertThat(firstRes.discoveredSubAccount).isNotNull()
        val suggestion = firstRes.discoveredSubAccount!!
        assertThat(suggestion.extractedDigits).isEqualTo("9988")
        assertThat(suggestion.inferredType).isEqualTo(AccountType.CREDIT_CARD)

        // User accepts the suggestion and names it "Mastercard Viajes"
        val createdSub = resolveSubAccount.acceptAndCreateSubAccount(
            suggestionId = suggestion.id,
            customName = "Mastercard Viajes",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.COP,
            retroactivelyMoveMatchingTransactions = true
        )
        assertThat(createdSub).isNotNull()
        assertThat(createdSub!!.name).isEqualTo("Mastercard Viajes")

        // Past *9988 transaction was retroactively moved to "Mastercard Viajes"!
        val movedTx = ledgerRepo.getTransactionsSnapshot().first()
        assertThat(movedTx.accountId).isEqualTo(createdSub.id)

        // Next *9988 notification routes directly to "Mastercard Viajes" with no new suggestion prompt!
        val secondRes = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia le informa Compra por $65.000,00 en TERPEL LAS PALMAS T.Cred *9988",
                postedAtEpochMillis = dec8NoonMs + 3_600_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(secondRes.affectedTransaction?.accountId).isEqualTo(createdSub.id)
        assertThat(secondRes.discoveredSubAccount).isNull()
    }

    @Test
    fun `handles multi-currency payments and dynamically recalculates dashboard when Base Currency changes`() = runTest {
        ledgerRepo.ensureSeeded()
        // Add a USD savings account with initial USD 100.00
        ledgerRepo.upsertAccount(
            Account(
                id = "acct_usd_wise",
                institutionId = null,
                name = "Cuenta Dólares",
                type = AccountType.SAVINGS,
                currency = CurrencyCode.USD,
                initialBalanceMinor = 10_000L // USD 100.00
            )
        )
        // Historical FX rate on 2026-12-08: 1 USD = 4,000 COP; Latest FX rate: 1 USD = 4,200 COP
        fxRepo.setHistoricalUsdRates(
            "2026-12-08",
            mapOf(CurrencyCode.COP to 4000.0, CurrencyCode.EUR to 0.90)
        )

        // Pay USD 25.00 on Amazon using Nu Colombia (which is a COP account!) on 2026-12-08
        val usdOnCopCard = processNotification(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprobada",
                body = "Compra aprobada por USD 25.00 en AMAZON.COM con tu tarjeta *4321",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded

        val tx = usdOnCopCard.affectedTransaction!!
        // Preserves original immutable USD 25.00 AND converts to COP 100.000 (at 4,000 historical rate of Dec 8)
        assertThat(tx.originalMoney).isEqualTo(Money(2_500L, CurrencyCode.USD))
        assertThat(tx.accountMoney).isEqualTo(Money(10_000_000L, CurrencyCode.COP))

        observeDashboard(YearMonth.of(2026, 12)).test {
            // 1. Default Base Currency = COP
            val copSummary = awaitItem()
            assertThat(copSummary.baseCurrency).isEqualTo(CurrencyCode.COP)
            // Month expense in COP = USD 25.00 * 4,000 (Dec 8 rate) = COP 100.000
            assertThat(copSummary.currentMonthExpenseInBase).isEqualTo(Money(10_000_000L, CurrencyCode.COP))
            // Net worth in COP = USD 100.00 * 4,200 (latest rate = 420.000) - COP 100.000 = COP 320.000
            assertThat(copSummary.totalNetWorthInBase).isEqualTo(Money(32_000_000L, CurrencyCode.COP))

            // 2. User changes Base Currency dynamically to USD!
            settingsRepo.setBaseCurrency(CurrencyCode.USD)
            val usdSummary = awaitItem()
            assertThat(usdSummary.baseCurrency).isEqualTo(CurrencyCode.USD)
            // Month expense in USD = exact original USD 25.00!
            assertThat(usdSummary.currentMonthExpenseInBase).isEqualTo(Money(2_500L, CurrencyCode.USD))

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `reconciles transfers between own accounts and trains local NLP from Review Inbox`() = runTest {
        // 1. Outgoing debit from Bancolombia -> Nequi ($200.000)
        val outTransfer = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia: Transferencia exitosa por $200.000,00 a NEQUI desde cta *5511",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(outTransfer.affectedTransaction?.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(outTransfer.affectedTransaction?.destinationAccountId).isEqualTo("acct_global_nequi")

        // 2. Unfamiliar merchant sent from generic SMS -> goes to Review Inbox, user confirms & trains NLP!
        val unknownSms = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "890111",
                body = "Compra exitosa por $75.000 en VETERINARIA PELUDITOS",
                postedAtEpochMillis = dec8NoonMs + 10_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(unknownSms.notification.processingStatus).isEqualTo(NotificationProcessingStatus.PENDING_REVIEW)

        // User approves and classifies "VETERINARIA PELUDITOS" as Salud y Farmacia on Bancolombia
        approveDraft.approveAsTransaction(
            notificationId = unknownSms.notification.id,
            type = TransactionType.EXPENSE,
            originalMoney = Money(7_500_000L, CurrencyCode.COP),
            accountId = "acct_global_bancolombia",
            categoryId = DefaultCatalog.CAT_HEALTH,
            merchantName = "VETERINARIA PELUDITOS"
        )

        // Next time a similar purchase arrives on Bancolombia, NLP remembers "VETERINARIA PELUDITOS" -> CAT_HEALTH!
        val nextVisit = processNotification(
            RawNotificationInput(
                packageName = "com.todo1.mobile",
                title = "Bancolombia",
                body = "Bancolombia le informa Compra por $92.000,00 en VETERINARIA PELUDITOS NORTE cta *5511",
                postedAtEpochMillis = dec8NoonMs + 86_400_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(nextVisit.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(nextVisit.affectedTransaction?.categoryId).isEqualTo(DefaultCatalog.CAT_HEALTH)
        assertThat(true).isTrue()
    }

    @Test
    fun `parses real Davivienda SMS format and deduplicates Google Wallet + Davivienda by price and time upgrading from Otros`() = runTest {
        ledgerRepo.ensureSeeded()

        // 1. Google Wallet NFC tap arrives first with virtual token *8812 (not matching physical *0469) -> lands in Otros
        val gwalletTap = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.walletnfcrel",
                title = "INVERSIONES RR",
                body = "$ 52.000 •••• 8812",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(gwalletTap.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(gwalletTap.affectedTransaction?.accountId).isEqualTo(DefaultCatalog.ACCT_OTROS_ID)

        // 2. Real Davivienda SMS arrives 12 seconds later with physical card *0469 & Lugar RICO RAPIDO
        val daviviendaSms = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "Davivienda",
                body = "DAVIVIENDA: Compra . Aprobado(a), $52,000, Tarjeta *0469, Hora 19:23,Lugar RICO RAPIDO .",
                postedAtEpochMillis = dec8NoonMs + 12_000L
            )
        ) as NotificationProcessResult.Recorded

        // Deduplicated by Price + Time AND upgraded automatically from "Otros" -> "Davivienda"!
        assertThat(daviviendaSms.notification.processingStatus).isEqualTo(NotificationProcessingStatus.MERGED_DUPLICATE)
        assertThat(daviviendaSms.notification.extractedMerchant).isEqualTo("RICO RAPIDO")
        assertThat(daviviendaSms.notification.extractedDigits).isEqualTo("0469")

        val txs = ledgerRepo.getTransactionsSnapshot()
        assertThat(txs).hasSize(1)
        assertThat(txs.first().accountId).isEqualTo("acct_global_davivienda")
        assertThat(txs.first().originalMoney).isEqualTo(Money(5_200_000L, CurrencyCode.COP))
        assertThat(txs.first().linkedNotificationIds).hasSize(2)
    }

    @Test
    fun `separates positive Liquidity from negative Debt and routes deleted bank charges to Otros`() = runTest {
        ledgerRepo.ensureSeeded()

        // Delete Nequi completely
        ledgerRepo.deleteInstitution("inst_nequi", moveTransactionsToOtros = true)

        // Set Bancolombia real available balance to $2.000.000
        val bcol = ledgerRepo.getAccountsSnapshot().first { it.id == "acct_global_bancolombia" }
        ledgerRepo.upsertAccount(bcol.copy(initialBalanceMinor = 200_000_000L))

        // Standalone Davivienda SMS (no Google Wallet) for $52.000 -> negative balance on Davivienda goes to Debt!
        val davAlone = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "Davivienda",
                body = "DAVIVIENDA: Compra . Aprobado(a), $52,000, Tarjeta *0469, Hora 19:23,Lugar RICO RAPIDO .",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(davAlone.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(davAlone.affectedTransaction?.accountId).isEqualTo("acct_global_davivienda")

        // Charge from deleted bank (Nequi) -> cleanly routes to "Otros"!
        val nequiAfterDelete = processNotification(
            RawNotificationInput(
                packageName = "com.nequi.MobileApp",
                title = "Nequi",
                body = "Pagaste $25,000 en RAPPI. Tu saldo ahora es $100,000.",
                postedAtEpochMillis = dec8NoonMs + 600_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(nequiAfterDelete.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(nequiAfterDelete.affectedTransaction?.accountId).isEqualTo(DefaultCatalog.ACCT_OTROS_ID)

        // Verify Liquidez ($2.000.000), Deuda ($52.000 + $25.000 = $77.000), Patrimonio Neto ($1.923.000)!
        observeDashboard(YearMonth.of(2026, 12)).test {
            val summary = awaitItem()
            assertThat(summary.availableLiquidInBase).isEqualTo(Money(200_000_000L, CurrencyCode.COP))
            assertThat(summary.creditCardDebtInBase).isEqualTo(Money(7_700_000L, CurrencyCode.COP))
            assertThat(summary.totalNetWorthInBase).isEqualTo(Money(192_300_000L, CurrencyCode.COP))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `reorders banks, separates Davivienda from DaviPlata, and computes custom N-day evolution buckets`() = runTest {
        ledgerRepo.ensureSeeded()

        // 1. Verify Davivienda and DaviPlata are separate institutions and route independently
        val daviplataMsg = processNotification(
            RawNotificationInput(
                packageName = "com.davivienda.daviplataapp",
                title = "DaviPlata",
                body = "Pagaste $18.000 en JUAN VALDEZ desde tu DaviPlata",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(daviplataMsg.affectedTransaction?.accountId).isEqualTo("acct_global_daviplata")

        // 2. Reorder institutions: put Nu Colombia first, then Bancolombia, then Davivienda
        ledgerRepo.updateInstitutionsOrder(listOf("inst_nu_co", "inst_bancolombia", "inst_davivienda"))

        // 3. Configure custom evolution range: 2026-11-01 to 2026-11-20 every 5 days (exact 4 buckets!)
        settingsRepo.setEvolutionChartConfig(
            EvolutionChartConfig(
                preset = EvolutionRangePreset.CUSTOM_DATES,
                customStartDateIso = "2026-11-01",
                customEndDateIso = "2026-11-20",
                groupingMode = EvolutionGroupingMode.EVERY_N_DAYS,
                intervalDays = 5
            )
        )

        observeDashboard(YearMonth.of(2026, 12)).test {
            val summary = awaitItem()
            val bankTitles = summary.institutionGroups.mapNotNull { it.institution?.name }
            assertThat(bankTitles.take(3)).isEqualTo(listOf("Nu Colombia", "Bancolombia", "Davivienda"))
            assertThat(summary.sixMonthTrend).hasSize(4)
            assertThat(summary.evolutionSubtitleEs).isEqualTo("2026-11-01 a 2026-11-20 • Cada 5 días")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `reorders Efectivo and Otros alongside banks, links custom bank to app package, and handles Google Wallet link with bank override`() = runTest {
        ledgerRepo.ensureSeeded()
        ledgerRepo.upsertAccount(
            Account(
                id = DefaultCatalog.ACCT_CASH_COP_ID,
                institutionId = null,
                parentAccountId = null,
                name = "Efectivo COP",
                type = AccountType.CASH,
                currency = CurrencyCode.COP,
                colorHex = DefaultCatalog.CASH_COLOR_HEX
            )
        )

        // 1. Reorder standalone "Efectivo" and "Otros" to the top ahead of banks!
        settingsRepo.setAccountGroupOrder(
            listOf(
                DefaultCatalog.GROUP_KEY_EFECTIVO,
                "inst_lulo",
                DefaultCatalog.GROUP_KEY_OTROS,
                "inst_bancolombia"
            )
        )
        observeDashboard(YearMonth.of(2026, 12)).test {
            val summary = awaitItem()
            val firstFourKeys = summary.institutionGroups.take(4).map { it.groupKey }
            assertThat(firstFourKeys).isEqualTo(
                listOf(
                    DefaultCatalog.GROUP_KEY_EFECTIVO,
                    "inst_lulo",
                    DefaultCatalog.GROUP_KEY_OTROS,
                    "inst_bancolombia"
                )
            )
            cancelAndIgnoreRemainingEvents()
        }

        // 2. Custom-named bank explicitly linked to an installed Android app package routes notifications from that app!
        val customInst = FinancialInstitution(
            id = "inst_mi_occidente",
            institutionKey = "mi_occidente",
            name = "Mi Cuenta Occidente",
            countryCode = "CO",
            linkedPackageNames = listOf("com.grupoaval.log.bancamovil"),
            smsSenders = listOf("occidente")
        )
        ledgerRepo.upsertInstitution(customInst)
        ledgerRepo.upsertAccount(
            Account(
                id = "acct_global_mi_occidente",
                institutionId = customInst.id,
                parentAccountId = null,
                name = "Mi Cuenta Occidente (Global)",
                type = AccountType.GLOBAL_INSTITUTION,
                currency = CurrencyCode.COP
            )
        )
        ledgerRepo.upsertMonitoredApp(
            com.camilo.wallet.domain.model.MonitoredAppConfig(
                packageName = "com.grupoaval.log.bancamovil",
                displayName = "Banco de Occidente",
                isEnabled = true,
                isLikelyFinancialOrSms = true,
                linkedInstitutionId = customInst.id
            )
        )
        val customAppNotif = processNotification(
            RawNotificationInput(
                packageName = "com.grupoaval.log.bancamovil",
                title = "Notificación",
                body = "Compra aprobada por $35.000 en TIENDAS D1",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        assertThat(customAppNotif.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(customAppNotif.affectedTransaction?.accountId).isEqualTo("acct_global_mi_occidente")

        // 3. Link Google Wallet by default to Bancolombia -> standalone GW payment lands in Bancolombia!
        settingsRepo.setGoogleWalletLinkedAccountId("acct_global_bancolombia")
        val gwStandalone = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.walletnfcrel",
                title = "CAFE QUINDIO",
                body = "$ 14.500 •••• 7711",
                postedAtEpochMillis = dec8NoonMs + 600_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(gwStandalone.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(gwStandalone.affectedTransaction?.accountId).isEqualTo("acct_global_bancolombia")

        // 4. Google Wallet (default linked to Bancolombia) followed 10s later by Davivienda SMS for $52.000 ->
        // merges into 1 transaction and upgrades to Davivienda (real bank wins over default GW link)!
        val gwBeforeDav = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.walletnfcrel",
                title = "RICO RAPIDO",
                body = "$ 52.000 •••• 9911",
                postedAtEpochMillis = dec8NoonMs + 1_200_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(gwBeforeDav.affectedTransaction?.accountId).isEqualTo("acct_global_bancolombia")

        val davSmsAfterGw = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "Davivienda",
                body = "DAVIVIENDA: Compra . Aprobado(a), $52,000, Tarjeta *0469, Hora 19:23,Lugar RICO RAPIDO .",
                postedAtEpochMillis = dec8NoonMs + 1_210_000L
            )
        ) as NotificationProcessResult.Recorded
        assertThat(davSmsAfterGw.notification.processingStatus).isEqualTo(NotificationProcessingStatus.MERGED_DUPLICATE)
        assertThat(davSmsAfterGw.affectedTransaction?.accountId).isEqualTo("acct_global_davivienda")
        assertThat(ledgerRepo.getTransactionsSnapshot().count { it.originalMoney == Money(5_200_000L, CurrencyCode.COP) })
            .isEqualTo(1)
    }

    @Test
    fun `all default banks start in SUBACCOUNTS mode and switching a bank to GLOBAL_ONLY routes all charges straight to Global`() = runTest {
        ledgerRepo.ensureSeeded()

        val allInsts = ledgerRepo.getInstitutionsSnapshot()
        assertThat(allInsts.all { it.routingMode == com.camilo.wallet.domain.model.InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS })
            .isTrue()

        // Create a sub-account *0469 under Davivienda, then switch Davivienda to GLOBAL_ONLY
        val dav = allInsts.first { it.id == "inst_davivienda" }
        ledgerRepo.upsertAccount(
            Account(
                id = "acct_dav_card_0469",
                institutionId = dav.id,
                parentAccountId = "acct_global_davivienda",
                name = "Visa Davivienda *0469",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.COP,
                accountNumberHint = "0469"
            )
        )
        ledgerRepo.upsertInstitution(dav.copy(routingMode = com.camilo.wallet.domain.model.InstitutionRoutingMode.GLOBAL_ONLY))

        val smsInGlobalMode = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.messaging",
                title = "Davivienda",
                body = "DAVIVIENDA: Compra . Aprobado(a), $40,000, Tarjeta *0469, Hora 19:23,Lugar RICO RAPIDO .",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded

        assertThat(smsInGlobalMode.notification.processingStatus).isEqualTo(NotificationProcessingStatus.AUTO_POSTED)
        assertThat(smsInGlobalMode.affectedTransaction?.accountId).isEqualTo("acct_global_davivienda")
        assertThat(smsInGlobalMode.discoveredSubAccount).isEqualTo(null)
    }

    @Test
    fun `editing a notification transaction from 6 COP to 6 EUR recalculates account balance and preserves notification link`() = runTest {
        ledgerRepo.ensureSeeded()

        // 1. Notification arrives misparsed as $6 COP in Otros
        val misparsed = processNotification(
            RawNotificationInput(
                packageName = "com.google.android.apps.walletnfcrel",
                title = "CAFE MADRID",
                body = "$ 6 •••• 7711",
                postedAtEpochMillis = dec8NoonMs
            )
        ) as NotificationProcessResult.Recorded
        val originalTx = misparsed.affectedTransaction!!
        assertThat(originalTx.originalMoney).isEqualTo(Money(600L, CurrencyCode.COP))
        assertThat(originalTx.accountId).isEqualTo(DefaultCatalog.ACCT_OTROS_ID)

        // 2. User edits it in Historial: changes currency COP -> EUR (6.00 EUR) and moves to Bancolombia Global
        val edited = recordManual(
            existingTransactionId = originalTx.id,
            type = TransactionType.EXPENSE,
            originalMoney = Money(600L, CurrencyCode.EUR),
            accountId = "acct_global_bancolombia",
            categoryId = DefaultCatalog.CAT_DINING,
            merchantName = "CAFE MADRID",
            note = "Corregido a euros"
        )!!

        // Verify currency, converted COP amount (6 EUR * 4200 / 0.92 ≈ 27,391.30 COP), preserved date & notification link!
        assertThat(edited.id).isEqualTo(originalTx.id)
        assertThat(edited.originalMoney).isEqualTo(Money(600L, CurrencyCode.EUR))
        assertThat(edited.accountId).isEqualTo("acct_global_bancolombia")
        assertThat(edited.accountMoney.currency).isEqualTo(CurrencyCode.COP)
        assertThat(edited.accountMoney.amountMinor).isEqualTo(2_739_130L)
        assertThat(edited.dateIso).isEqualTo(originalTx.dateIso)
        assertThat(edited.linkedNotificationIds).isEqualTo(originalTx.linkedNotificationIds)
        assertThat(edited.source).isEqualTo(originalTx.source)

        // 3. User also adjusts the transaction's date & time via Advanced Options (2026-11-15 14:30)
        val pastDateMs = java.time.LocalDate.of(2026, 11, 15)
            .atTime(14, 30)
            .atZone(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val editedDate = recordManual(
            existingTransactionId = originalTx.id,
            type = TransactionType.EXPENSE,
            originalMoney = Money(600L, CurrencyCode.EUR),
            accountId = "acct_global_bancolombia",
            categoryId = DefaultCatalog.CAT_DINING,
            merchantName = "CAFE MADRID",
            note = "Corregido a euros y fecha",
            overrideTimestampEpochMillis = pastDateMs
        )!!
        assertThat(editedDate.dateIso).isEqualTo("2026-11-15")
        assertThat(editedDate.timestampEpochMillis).isEqualTo(pastDateMs)
        assertThat(editedDate.linkedNotificationIds).isEqualTo(originalTx.linkedNotificationIds)
    }

    @Test
    fun `computes daily Total Balance Trend points and period delta over last 7 days`() = runTest {
        ledgerRepo.ensureSeeded()
        val bcol = ledgerRepo.getAccountsSnapshot().first { it.id == "acct_global_bancolombia" }
        ledgerRepo.upsertAccount(bcol.copy(initialBalanceMinor = 100_000_000L)) // $1,000,000 COP

        val refDate = java.time.LocalDate.of(2026, 12, 9)
        val day1Ms = refDate.minusDays(5).atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val day2Ms = refDate.minusDays(2).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

        // Dec 4: +$500,000 income -> balance becomes $1,500,000
        recordManual(
            type = TransactionType.INCOME,
            originalMoney = Money(50_000_000L, CurrencyCode.COP),
            accountId = "acct_global_bancolombia",
            categoryId = DefaultCatalog.CAT_SALARY,
            merchantName = "Pago",
            overrideTimestampEpochMillis = day1Ms
        )
        // Dec 7: -$200,000 expense -> balance becomes $1,300,000
        recordManual(
            type = TransactionType.EXPENSE,
            originalMoney = Money(20_000_000L, CurrencyCode.COP),
            accountId = "acct_global_bancolombia",
            categoryId = DefaultCatalog.CAT_DINING,
            merchantName = "Cena",
            overrideTimestampEpochMillis = day2Ms
        )

        val summary = observeDashboard.buildSummary(
            institutions = ledgerRepo.getInstitutionsSnapshot(),
            accounts = ledgerRepo.getAccountsSnapshot(),
            categories = ledgerRepo.getCategoriesSnapshot(),
            transactions = ledgerRepo.getTransactionsSnapshot(),
            pendingNotifs = emptyList(),
            suggestions = emptyList(),
            baseCurrency = CurrencyCode.COP,
            cachedRates = emptyList(),
            balanceTrendPeriod = com.camilo.wallet.domain.model.BalanceTrendPeriod.LAST_7_DAYS,
            referenceYearMonth = YearMonth.of(2026, 12),
            referenceDate = refDate
        )

        // 7 daily points: Dec 3 ($1.0M), Dec 4..6 ($1.5M), Dec 7..9 ($1.3M) -> delta = +$300,000
        assertThat(summary.balanceTrendPoints).hasSize(7)
        assertThat(summary.balanceTrendPoints.first().balanceInBase).isEqualTo(Money(100_000_000L, CurrencyCode.COP))
        assertThat(summary.balanceTrendPoints.last().balanceInBase).isEqualTo(Money(130_000_000L, CurrencyCode.COP))
        assertThat(summary.balanceTrendDeltaInBase).isEqualTo(Money(30_000_000L, CurrencyCode.COP))
    }
}

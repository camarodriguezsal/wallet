package com.camilo.wallet.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.designsystem.components.CategoryDonutChart
import com.camilo.wallet.designsystem.components.ChartCategorySliceUi
import com.camilo.wallet.designsystem.components.ChartMonthlyBarUi
import com.camilo.wallet.designsystem.components.MonthlyCashFlowBarChart
import com.camilo.wallet.designsystem.theme.LocalFinanceColors
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onNavigateToInbox: () -> Unit,
    onNavigateToAccounts: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit
) {
    val summary = state.dashboard ?: return
    val financeColors = LocalFinanceColors.current
    var showCurrencyMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header with Base Currency Selector & FX Refresh
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mi Finanzas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "FX: ${summary.latestFxProviderLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        AssistChip(
                            onClick = { showCurrencyMenu = true },
                            label = {
                                Text(
                                    text = "Base: ${state.baseCurrency.name}",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.CurrencyExchange,
                                    contentDescription = "Cambiar moneda base",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = showCurrencyMenu,
                            onDismissRequest = { showCurrencyMenu = false }
                        ) {
                            CurrencyCode.entries.forEach { currency ->
                                DropdownMenuItem(
                                    text = { Text("${currency.name} — ${currency.displayNameEs} (${currency.symbol})") },
                                    onClick = {
                                        showCurrencyMenu = false
                                        onAction(WalletAction.ChangeBaseCurrency(currency))
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onAction(WalletAction.RefreshExchangeRates) },
                        enabled = !state.isRefreshingFx && !state.offlineFxOnly
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Actualizar tasas de cambio"
                        )
                    }
                }
            }
            if (state.isRefreshingFx) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }

        // 2. Notification Access Quick Banner if not yet granted
        if (!state.isNotificationAccessGranted) {
            item(key = "notif_permission_banner") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Activa la lectura de notificaciones",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Habilita el acceso para capturar pagos de tus bancos seleccionados o usa el Simulador NLP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        FilledTonalButton(onClick = onOpenNotificationAccessSettings) {
                            Text("Activar")
                        }
                    }
                }
            }
        }

        // 3. Actionable Alerts: Pending NLP Reviews & Newly Discovered Sub-Accounts (*1234)
        if (summary.pendingSubAccountSuggestions.isNotEmpty()) {
            item(key = "subaccount_alert") {
                val first = summary.pendingSubAccountSuggestions.first()
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToAccounts() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.pendingSubAccountSuggestions.size} nueva(s) tarjeta/subcuenta detectada(s)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Ej: ${first.institutionName} *${first.extractedDigits}. Toca para nombrarla o dejarla global.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }

        if (summary.pendingReviewNotifications.isNotEmpty()) {
            item(key = "inbox_alert") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToInbox() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.pendingReviewNotifications.size} movimiento(s) por revisar y entrenar NLP",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Confirma en 1 toque para que el motor local aprenda el comercio o reverso.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 4. Net Worth Hero Card (Multi-currency consolidated in Base Currency)
        item(key = "net_worth_hero") {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Patrimonio Neto Consolidado (${summary.baseCurrency.name})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = summary.totalNetWorthInBase.format(includeCurrencyCode = true),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = financeColors.incomeContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Liquidez / Ahorros",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = financeColors.onIncomeContainer
                                )
                                Text(
                                    text = summary.availableLiquidInBase.format(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = financeColors.onIncomeContainer
                                )
                            }
                        }
                        Surface(
                            color = financeColors.expenseContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Deuda T. Crédito",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = financeColors.onExpenseContainer
                                )
                                Text(
                                    text = summary.creditCardDebtInBase.format(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = financeColors.onExpenseContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Quick Bank / Account Chips Overview
        item(key = "institution_pills") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bancos y Cuentas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gestionar →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onNavigateToAccounts() }
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    summary.institutionGroups.forEach { group ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier.clickable { onNavigateToAccounts() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    val subCount = group.subAccounts.size
                                    Text(
                                        text = if (subCount > 0) "${group.groupTitle} ($subCount sub)" else group.groupTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = group.totalInBaseCurrency.format(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5b. Active Automatic Contributions Summary Card
        if (summary.activeAutoContributionRules.isNotEmpty()) {
            item(key = "active_auto_contributions") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToAccounts() }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Aportes Automáticos Activos (${summary.activeAutoContributionRules.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        summary.activeAutoContributionRules.take(3).forEach { rule ->
                            val nextHint = if (rule.nextExecutionDateIso.isNotBlank()) {
                                " • Próximo: ${rule.nextExecutionDateIso}"
                            } else {
                                " • Al recibir ingreso"
                            }
                            Text(
                                text = "• ${rule.name}$nextHint",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 6. Monthly Cash Flow Card (Excludes own-account transfers, declined & reversed purchases!)
        item(key = "monthly_cash_flow") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Flujo de Caja del Mes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Excluye transferencias entre tus cuentas y compras reversadas/rechazadas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TrendingUp, null, tint = financeColors.income, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ingresos", style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                text = summary.currentMonthIncomeInBase.format(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.income
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TrendingDown, null, tint = financeColors.expense, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Gastos", style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                text = summary.currentMonthExpenseInBase.format(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.expense
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Balance neto: ${summary.currentMonthNetCashFlowInBase.format(true)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 7. Category Breakdown Donut Chart
        item(key = "category_donut") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Distribución por Categorías",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    CategoryDonutChart(
                        slices = summary.categoryBreakdown.map {
                            ChartCategorySliceUi(
                                label = it.category.name,
                                formattedAmount = it.amountInBase.format(),
                                fraction = it.shareFraction,
                                colorHex = it.category.colorHex
                            )
                        },
                        centerLabel = summary.currentMonthExpenseInBase.format(),
                        centerSubLabel = "Gastos"
                    )
                }
            }
        }

        // 8. 6-Month Historical Cash Flow Bar Chart
        item(key = "six_month_trend") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Evolución Últimos 6 Meses (${summary.baseCurrency.name})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    MonthlyCashFlowBarChart(
                        points = summary.sixMonthTrend.map {
                            ChartMonthlyBarUi(
                                monthLabel = it.labelEs,
                                incomeMajor = it.incomeInBase.toMajorDouble(),
                                expenseMajor = it.expenseInBase.toMajorDouble()
                            )
                        }
                    )
                }
            }
        }

        // 9. Recent Transactions Preview
        if (summary.recentTransactions.isNotEmpty()) {
            item(key = "recent_header") {
                Text(
                    text = "Últimos Movimientos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(
                items = summary.recentTransactions.take(6),
                key = { it.id }
            ) { tx ->
                val acctName = state.accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Cuenta"
                val destName = tx.destinationAccountId?.let { dstId ->
                    state.accounts.firstOrNull { it.id == dstId }?.name
                }
                val catName = tx.categoryId?.let { cId ->
                    state.categories.firstOrNull { it.id == cId }?.name
                }
                TransactionRowCard(
                    tx = tx,
                    accountName = acctName,
                    destinationAccountName = destName,
                    categoryName = catName
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: LedgerTransaction,
    accountName: String,
    destinationAccountName: String?,
    categoryName: String?,
    onDelete: (() -> Unit)? = null
) {
    val financeColors = LocalFinanceColors.current
    val isReversed = tx.lifecycleStatus == TransactionLifecycleStatus.REVERSED
    val isDeclined = tx.lifecycleStatus == TransactionLifecycleStatus.DECLINED

    val amountColor = when {
        isReversed -> financeColors.reversed
        isDeclined -> MaterialTheme.colorScheme.onSurfaceVariant
        tx.type == TransactionType.INCOME -> financeColors.income
        tx.type == TransactionType.TRANSFER -> financeColors.transfer
        else -> financeColors.expense
    }

    val prefix = when {
        isReversed || isDeclined -> ""
        tx.type == TransactionType.INCOME -> "+"
        tx.type == TransactionType.EXPENSE -> "-"
        else -> "⇄ "
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(amountColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when (tx.type) {
                        TransactionType.INCOME -> Icons.Default.TrendingUp
                        TransactionType.TRANSFER -> Icons.Default.SwapHoriz
                        TransactionType.EXPENSE -> Icons.Default.CheckCircle
                    }
                    Icon(icon, contentDescription = null, tint = amountColor, modifier = Modifier.size(20.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.merchantName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isReversed || isDeclined) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append(accountName)
                        if (!destinationAccountName.isNullOrBlank()) append(" → $destinationAccountName")
                        if (!categoryName.isNullOrBlank()) append(" • $categoryName")
                        append(" • ${tx.dateIso}")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$prefix${tx.accountMoney.format(includeCurrencyCode = true)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = amountColor,
                        textDecoration = if (isReversed || isDeclined) TextDecoration.LineThrough else TextDecoration.None
                    )
                    if (tx.originalMoney.currency != tx.accountMoney.currency) {
                        Text(
                            text = "Orig: ${tx.originalMoney.format(true)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Lifecycle, Deduplication & Note Badges
            val badges = buildList {
                if (isReversed) add("COMPRA REVERSADA (Neto 0)" to financeColors.reversed)
                if (isDeclined) add("RECHAZADA (Sin cargo)" to MaterialTheme.colorScheme.error)
                if (tx.source == TransactionSource.AUTO_CONTRIBUTION || tx.autoContributionRuleId != null) {
                    add("Aporte automático" to MaterialTheme.colorScheme.primary)
                }
                if (tx.linkedNotificationIds.size > 1) {
                    add("${tx.linkedNotificationIds.size} notificaciones empatadas" to MaterialTheme.colorScheme.primary)
                }
                if (tx.note.isNotBlank()) add(tx.note to MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (badges.isNotEmpty() || onDelete != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        badges.forEach { (label, tint) ->
                            Surface(
                                color = tint.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (onDelete != null) {
                        Text(
                            text = "Eliminar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clickable { onDelete() }
                        )
                    }
                }
            }
        }
    }
}

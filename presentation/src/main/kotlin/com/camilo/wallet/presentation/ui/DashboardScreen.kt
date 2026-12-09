package com.camilo.wallet.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.designsystem.components.CategoryDonutChart
import com.camilo.wallet.designsystem.components.ChartCategorySliceUi
import com.camilo.wallet.designsystem.components.ChartMonthlyBarUi
import com.camilo.wallet.designsystem.components.MonthlyCashFlowBarChart
import com.camilo.wallet.designsystem.components.ReorderableColumn
import com.camilo.wallet.designsystem.theme.LocalFinanceColors
import com.camilo.wallet.domain.model.DashboardWidgetId
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.EvolutionGroupingMode
import com.camilo.wallet.domain.model.EvolutionRangePreset
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onNavigateToInbox: () -> Unit,
    onNavigateToAccounts: () -> Unit,
    onNavigateToAccountGroup: (String) -> Unit,
    onEditTransaction: (LedgerTransaction) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit
) {
    val summary = state.dashboard ?: return
    val financeColors = LocalFinanceColors.current
    var showCurrencyMenu by remember { mutableStateOf(false) }
    var isOrganizeMode by remember { mutableStateOf(false) }
    var showEvolutionConfigDialog by remember { mutableStateOf(false) }
    var isWidgetDragging by remember { mutableStateOf(false) }

    BackHandler(enabled = isOrganizeMode) {
        isOrganizeMode = false
    }

    val visibleWidgets = remember(
        state.dashboardWidgetOrder,
        summary.activeAutoContributionRules,
        summary.recentTransactions
    ) {
        state.dashboardWidgetOrder.filter { widgetId ->
            when (widgetId) {
                DashboardWidgetId.AUTO_CONTRIBUTIONS -> summary.activeAutoContributionRules.isNotEmpty()
                DashboardWidgetId.RECENT_TRANSACTIONS -> summary.recentTransactions.isNotEmpty()
                else -> true
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshingFx,
        onRefresh = {
            if (!state.offlineFxOnly) {
                onAction(WalletAction.RefreshExchangeRates)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), enabled = !isWidgetDragging)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 88.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Header: "Wallet" + Base Currency Selector (swipe down to refresh FX!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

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
            }

        if (isOrganizeMode) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mantén presionado un bloque o usa ↑ / ↓ para ordenar tu Inicio",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { isOrganizeMode = false }) {
                        Text("Listo")
                    }
                }
            }
        }

        // 2. Notification Access & Actionable Alerts (always pinned at top when active)
        if (!state.isNotificationAccessGranted) {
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

        if (summary.pendingSubAccountSuggestions.isNotEmpty()) {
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

        if (summary.pendingReviewNotifications.isNotEmpty()) {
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

        // 3. Reorderable Dashboard Widgets (Long-Press + Drag OR ↑/↓ arrows in Organize Mode!)
        ReorderableColumn(
            items = visibleWidgets,
            key = { it.name },
            spacing = 14.dp,
            onDraggingStateChange = { isWidgetDragging = it },
            onReorder = { newVisibleOrder ->
                val hiddenWidgets = state.dashboardWidgetOrder.filter { it !in newVisibleOrder }
                onAction(WalletAction.ReorderDashboardWidgets(newVisibleOrder + hiddenWidgets))
            }
        ) { widgetId, isDragging, index, totalCount ->
            val dragBorderModifier = if (isDragging) {
                Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
            } else {
                Modifier
            }
            val moveWidget = { delta: Int ->
                val targetIdx = (index + delta).coerceIn(0, visibleWidgets.lastIndex)
                if (targetIdx != index) {
                    val mutable = visibleWidgets.toMutableList()
                    val item = mutable.removeAt(index)
                    mutable.add(targetIdx, item)
                    val hiddenWidgets = state.dashboardWidgetOrder.filter { it !in mutable }
                    onAction(WalletAction.ReorderDashboardWidgets(mutable + hiddenWidgets))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(dragBorderModifier)
            ) {
                if (isOrganizeMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.DragIndicator,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = widgetId.displayNameEs,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { moveWidget(-1) },
                                enabled = index > 0,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Subir widget")
                            }
                            IconButton(
                                onClick = { moveWidget(1) },
                                enabled = index < totalCount - 1,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Bajar widget")
                            }
                        }
                    }
                }

                when (widgetId) {
                    DashboardWidgetId.BALANCE_HERO -> {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = if (isDragging) CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ) else CardDefaults.elevatedCardColors()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Saldo Total (${summary.baseCurrency.name})",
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
                                                text = "Disponible",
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
                                                text = "Deuda",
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

                    DashboardWidgetId.BANKS_GRID -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                            val rows = summary.institutionGroups.chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                rows.forEach { rowGroups ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowGroups.forEach { group ->
                                            val brandColor = Color(group.accentColorHex)
                                            val displayTitle = group.groupTitle
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                tonalElevation = 2.dp,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(74.dp)
                                                    .clickable { onNavigateToAccountGroup(group.groupKey) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(5.dp)
                                                            .fillMaxHeight()
                                                            .background(brandColor)
                                                    )
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(30.dp)
                                                                .clip(CircleShape)
                                                                .background(brandColor.copy(alpha = 0.16f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                Icons.Default.AccountBalance,
                                                                contentDescription = null,
                                                                tint = brandColor,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Text(
                                                                text = displayTitle,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                modifier = Modifier.basicMarquee(
                                                                    iterations = Int.MAX_VALUE,
                                                                    initialDelayMillis = 1200
                                                                )
                                                            )
                                                            Spacer(Modifier.height(2.dp))
                                                            Text(
                                                                text = group.totalInBaseCurrency.format(),
                                                                style = MaterialTheme.typography.bodySmall,
                                                                fontWeight = FontWeight.Medium,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (rowGroups.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    DashboardWidgetId.AUTO_CONTRIBUTIONS -> {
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

                    DashboardWidgetId.CASH_FLOW -> {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Flujo de Caja del Mes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Excluye transferencias propias y compras reversadas/rechazadas",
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
                                            Icon(Icons.AutoMirrored.Filled.TrendingUp, null, tint = financeColors.income, modifier = Modifier.size(16.dp))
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
                                            Icon(Icons.AutoMirrored.Filled.TrendingDown, null, tint = financeColors.expense, modifier = Modifier.size(16.dp))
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

                    DashboardWidgetId.EVOLUTION_CHART -> {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showEvolutionConfigDialog = true },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Evolución (${summary.baseCurrency.name})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = summary.evolutionSubtitleEs,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    AssistChip(
                                        onClick = { showEvolutionConfigDialog = true },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.DateRange,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Editar") }
                                    )
                                }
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

                    DashboardWidgetId.CATEGORY_DONUT -> {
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

                    DashboardWidgetId.RECENT_TRANSACTIONS -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Últimos Movimientos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            summary.recentTransactions.take(6).forEach { tx ->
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
                                    categoryName = catName,
                                    onEdit = { onEditTransaction(tx) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Discrete footer action to toggle ↑/↓ organize mode without cluttering the top header
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TextButton(onClick = { isOrganizeMode = !isOrganizeMode }) {
                Text(
                    text = if (isOrganizeMode) "Terminar de organizar Inicio" else "Personalizar orden de Inicio",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
    }

    if (showEvolutionConfigDialog) {
        EvolutionConfigDialog(
            currentConfig = state.evolutionChartConfig,
            onDismiss = { showEvolutionConfigDialog = false },
            onSave = { newConfig ->
                onAction(WalletAction.UpdateEvolutionConfig(newConfig))
                showEvolutionConfigDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EvolutionConfigDialog(
    currentConfig: EvolutionChartConfig,
    onDismiss: () -> Unit,
    onSave: (EvolutionChartConfig) -> Unit
) {
    var preset by remember(currentConfig) { mutableStateOf(currentConfig.preset) }
    var grouping by remember(currentConfig) { mutableStateOf(currentConfig.groupingMode) }
    var intervalDaysText by remember(currentConfig) { mutableStateOf(currentConfig.intervalDays.toString()) }

    val today = remember { LocalDate.now() }
    var startDateIso by remember(currentConfig) {
        mutableStateOf(currentConfig.customStartDateIso ?: today.minusDays(29).toString())
    }
    var endDateIso by remember(currentConfig) {
        mutableStateOf(currentConfig.customEndDateIso ?: today.toString())
    }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Periodo de Evolución") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Rango de tiempo", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EvolutionRangePreset.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { preset = p },
                            label = { Text(p.displayNameEs) }
                        )
                    }
                }

                if (preset == EvolutionRangePreset.CUSTOM_DATES) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingStartDate = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Desde: $startDateIso", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { pickingEndDate = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Hasta: $endDateIso", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Text("Agrupar barras por", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EvolutionGroupingMode.entries.forEach { g ->
                        FilterChip(
                            selected = grouping == g,
                            onClick = { grouping = g },
                            label = { Text(g.displayNameEs) }
                        )
                    }
                }

                if (grouping == EvolutionGroupingMode.EVERY_N_DAYS) {
                    OutlinedTextField(
                        value = intervalDaysText,
                        onValueChange = { intervalDaysText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Cada cuántos días (ej. 3, 5, 7, 15)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val interval = (intervalDaysText.toIntOrNull() ?: 7).coerceIn(1, 90)
                    onSave(
                        EvolutionChartConfig(
                            preset = preset,
                            customStartDateIso = if (preset == EvolutionRangePreset.CUSTOM_DATES) startDateIso else null,
                            customEndDateIso = if (preset == EvolutionRangePreset.CUSTOM_DATES) endDateIso else null,
                            groupingMode = grouping,
                            intervalDays = interval
                        )
                    )
                }
            ) { Text("Aplicar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (pickingStartDate) {
        val initialMs = runCatching {
            LocalDate.parse(startDateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMs)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        startDateIso = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    pickingStartDate = false
                }) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (pickingEndDate) {
        val initialMs = runCatching {
            LocalDate.parse(endDateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMs)
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        endDateIso = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    pickingEndDate = false
                }) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: LedgerTransaction,
    accountName: String,
    destinationAccountName: String?,
    categoryName: String?,
    onEdit: (() -> Unit)? = null,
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onEdit != null) Modifier.clickable(onClick = onEdit)
                else Modifier
            )
    ) {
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
                        TransactionType.INCOME -> Icons.AutoMirrored.Filled.TrendingUp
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

            val badges = buildList {
                if (isReversed) add("COMPRA REVERSADA (Neto 0)" to financeColors.reversed)
                if (isDeclined) add("RECHAZADA (Sin cargo)" to MaterialTheme.colorScheme.error)
                when (tx.source) {
                    TransactionSource.MANUAL -> add("Manual" to MaterialTheme.colorScheme.secondary)
                    TransactionSource.AUTO_CONTRIBUTION -> add("Aporte automático" to MaterialTheme.colorScheme.primary)
                    TransactionSource.NOTIFICATION_AUTO,
                    TransactionSource.NOTIFICATION_REVIEWED -> {
                        if (tx.linkedNotificationIds.size > 1) {
                            add("${tx.linkedNotificationIds.size} notif. empatadas" to MaterialTheme.colorScheme.primary)
                        } else {
                            add("Notificación" to MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (tx.note.isNotBlank()) add(tx.note to MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (badges.isNotEmpty() || onEdit != null || onDelete != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        badges.take(2).forEach { (label, tint) ->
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onEdit != null) {
                            Text(
                                text = "Editar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { onEdit() }
                            )
                        }
                        if (onDelete != null) {
                            Text(
                                text = "Eliminar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable { onDelete() }
                            )
                        }
                    }
                }
            }
        }
    }
}

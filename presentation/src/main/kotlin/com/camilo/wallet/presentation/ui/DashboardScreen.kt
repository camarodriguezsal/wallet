package com.camilo.wallet.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.designsystem.components.BalanceTrendLineChart
import com.camilo.wallet.designsystem.components.CategoryDonutChart
import com.camilo.wallet.designsystem.components.ChartBalanceTrendPointUi
import com.camilo.wallet.designsystem.components.ChartCategorySliceUi
import com.camilo.wallet.designsystem.components.ChartMonthlyBarUi
import com.camilo.wallet.designsystem.components.MonthlyCashFlowBarChart
import com.camilo.wallet.designsystem.components.ReorderableColumn
import com.camilo.wallet.designsystem.theme.LocalFinanceColors
import com.camilo.wallet.domain.model.BalanceTrendPeriod
import com.camilo.wallet.domain.model.CashFlowPeriod
import com.camilo.wallet.domain.model.DashboardWidgetId
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.EvolutionChartConfig
import com.camilo.wallet.domain.model.EvolutionGroupingMode
import com.camilo.wallet.domain.model.EvolutionRangePreset
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionSource
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.usecase.DashboardSummary
import com.camilo.wallet.domain.usecase.InstitutionBalanceGroup
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onNavigateToInbox: () -> Unit,
    onNavigateToAccounts: () -> Unit,
    onOpenAutoContributions: () -> Unit = {},
    onNavigateToTransactions: () -> Unit = {},
    onOpenAddBank: () -> Unit = {},
    onNavigateToAccountGroup: (String) -> Unit,
    onEditTransaction: (LedgerTransaction) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit
) {
    val summary = state.dashboard ?: return
    val financeColors = LocalFinanceColors.current
    var showCurrencyMenu by remember { mutableStateOf(false) }
    var showAlertsCenter by remember { mutableStateOf(false) }
    var acceptSuggestionTarget by remember { mutableStateOf<DiscoveredSubAccountSuggestion?>(null) }
    var isOrganizeMode by remember { mutableStateOf(false) }
    var showEvolutionConfigDialog by remember { mutableStateOf(false) }
    var isWidgetDragging by remember { mutableStateOf(false) }

    val totalAlertsCount = summary.pendingReviewNotifications.size +
        summary.pendingSubAccountSuggestions.size +
        (if (!state.isNotificationAccessGranted) 1 else 0)

    val trendPctLabel = remember(summary.balanceTrendPoints) {
        val pts = summary.balanceTrendPoints
        if (pts.size >= 2) {
            val first = pts.first().balanceInBase.toMajorDouble()
            val last = pts.last().balanceInBase.toMajorDouble()
            if (abs(first) > 0.0001) {
                val pct = (((last - first) / abs(first)) * 100.0).roundToInt()
                if (pct > 0) "+$pct%" else "$pct%"
            } else {
                "0%"
            }
        } else {
            "0%"
        }
    }
    val trendDeltaColor = when {
        summary.balanceTrendDeltaInBase.amountMinor > 0L -> financeColors.income
        summary.balanceTrendDeltaInBase.amountMinor < 0L -> financeColors.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val cardColors = walletCardColors()
    val cardBorder = walletCardBorder()

    BackHandler(enabled = isOrganizeMode) {
        isOrganizeMode = false
    }

    val pinnedTopWidgets = remember(state.dashboardWidgetOrder) {
        val topSet = setOf(DashboardWidgetId.BALANCE_HERO, DashboardWidgetId.BANKS_GRID)
        val ordered = state.dashboardWidgetOrder.filter { it in topSet }
        if (ordered.size == 2) ordered else listOf(DashboardWidgetId.BANKS_GRID, DashboardWidgetId.BALANCE_HERO)
    }

    val reorderableWidgets = remember(
        state.dashboardWidgetOrder,
        summary.activeAutoContributionRules,
        summary.recentTransactions
    ) {
        val topSet = setOf(DashboardWidgetId.BALANCE_HERO, DashboardWidgetId.BANKS_GRID)
        state.dashboardWidgetOrder.filter { widgetId ->
            if (widgetId in topSet) return@filter false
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
            // 1. Sleek Top Bar: "Inicio" + Bell Notification Center with Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inicio",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = { showAlertsCenter = true }) {
                    BadgedBox(
                        badge = {
                            if (totalAlertsCount > 0) {
                                Badge {
                                    Text(
                                        text = if (totalAlertsCount > 99) "99+" else totalAlertsCount.toString(),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (totalAlertsCount > 0) {
                                Icons.Default.NotificationsActive
                            } else {
                                Icons.Default.Notifications
                            },
                            contentDescription = "Centro de avisos",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isOrganizeMode,
                enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
            ) {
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

            // 2. Pinned Static Top Sections: Saldo Total & Mis Cuentas (never draggable)
            pinnedTopWidgets.forEach { pinnedId ->
                when (pinnedId) {
                    DashboardWidgetId.BALANCE_HERO -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = WalletCardShape,
                            border = cardBorder,
                            colors = cardColors
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Saldo Total",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "HOY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            letterSpacing = 0.6.sp
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = summary.totalNetWorthInBase.format(includeCurrencyCode = true),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "vs. periodo",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = trendPctLabel,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = trendDeltaColor
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = financeColors.incomeContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "Disponible",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = financeColors.onIncomeContainer
                                            )
                                            Text(
                                                text = summary.availableLiquidInBase.format(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = financeColors.onIncomeContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        color = financeColors.expenseContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "Deuda",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = financeColors.onExpenseContainer
                                            )
                                            Text(
                                                text = summary.creditCardDebtInBase.format(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = financeColors.onExpenseContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
                                    text = "Mis Cuentas",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { onNavigateToAccounts() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Ver todas las cuentas",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Slimmer 3-column solid vibrant capsules + trailing "+ Agregar cuenta"
                            val gridItems: List<InstitutionBalanceGroup?> =
                                summary.institutionGroups + listOf(null)
                            val rows = gridItems.chunked(3)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { group ->
                                            if (group != null) {
                                                val brandColor = Color(group.accentColorHex)
                                                val onBrand = if (brandColor.luminance() > 0.52f) {
                                                    Color(0xFF111418)
                                                } else {
                                                    Color.White
                                                }
                                                Surface(
                                                    color = brandColor,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(54.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { onNavigateToAccountGroup(group.groupKey) }
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(
                                                            2.dp,
                                                            Alignment.CenterVertically
                                                        )
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.AccountBalance,
                                                                contentDescription = null,
                                                                tint = onBrand.copy(alpha = 0.85f),
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                            Text(
                                                                text = group.groupTitle,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Medium,
                                                                color = onBrand.copy(alpha = 0.92f),
                                                                maxLines = 1,
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .basicMarquee(
                                                                        iterations = Int.MAX_VALUE,
                                                                        initialDelayMillis = 3500,
                                                                        repeatDelayMillis = 3500
                                                                    )
                                                            )
                                                        }
                                                        Text(
                                                            text = group.totalInBaseCurrency.format(),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = onBrand,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            } else {
                                                Surface(
                                                    color = Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(54.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { onOpenAddBank() }
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = "Agregar\ncuenta",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            lineHeight = 13.sp
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = "Agregar cuenta",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(17.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            // Quick-action horizontal pill bar (Historial, Aportes, Base Currency)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AssistChip(
                                    onClick = onNavigateToTransactions,
                                    shape = RoundedCornerShape(20.dp),
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Historial") }
                                )
                                AssistChip(
                                    onClick = onOpenAutoContributions,
                                    shape = RoundedCornerShape(20.dp),
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Autorenew,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Aportes") }
                                )
                                Box {
                                    AssistChip(
                                        onClick = { showCurrencyMenu = true },
                                        shape = RoundedCornerShape(20.dp),
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.CurrencyExchange,
                                                contentDescription = "Cambiar moneda base",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Default.KeyboardArrowDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Base: ${state.baseCurrency.name}",
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    )
                                    DropdownMenu(
                                        expanded = showCurrencyMenu,
                                        onDismissRequest = { showCurrencyMenu = false }
                                    ) {
                                        CurrencyCode.entries.forEach { currency ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text("${currency.name} — ${currency.displayNameEs} (${currency.symbol})")
                                                },
                                                onClick = {
                                                    showCurrencyMenu = false
                                                    onAction(WalletAction.ChangeBaseCurrency(currency))
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> Unit
                }
            }

            // 3. Reorderable Lower Dashboard Widgets (Long-Press + Drag OR ↑/↓ arrows in Organize Mode!)
            ReorderableColumn(
                items = reorderableWidgets,
                key = { it.name },
                spacing = 14.dp,
                onDraggingStateChange = { isWidgetDragging = it },
                onReorder = { newLowerOrder ->
                    val combined = pinnedTopWidgets + newLowerOrder
                    val hiddenWidgets = state.dashboardWidgetOrder.filter { it !in combined }
                    onAction(WalletAction.ReorderDashboardWidgets(combined + hiddenWidgets))
                }
            ) { widgetId, isDragging, index, totalCount ->
                val dragBorderModifier = if (isDragging) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
                val moveWidget = { delta: Int ->
                    val targetIdx = (index + delta).coerceIn(0, reorderableWidgets.lastIndex)
                    if (targetIdx != index) {
                        val mutable = reorderableWidgets.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(targetIdx, item)
                        val combined = pinnedTopWidgets + mutable
                        val hiddenWidgets = state.dashboardWidgetOrder.filter { it !in combined }
                        onAction(WalletAction.ReorderDashboardWidgets(combined + hiddenWidgets))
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
                        DashboardWidgetId.BALANCE_HERO,
                        DashboardWidgetId.BANKS_GRID -> Unit

                        DashboardWidgetId.AUTO_CONTRIBUTIONS -> {
                            Card(
                                shape = WalletCardShape,
                                border = cardBorder,
                                colors = cardColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(WalletCardShape)
                                    .clickable { onNavigateToAccounts() }
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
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
                            var cashFlowMenuOpen by remember { mutableStateOf(false) }
                            Card(
                                shape = WalletCardShape,
                                border = cardBorder,
                                colors = cardColors,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Flujo de Caja",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box {
                                            AssistChip(
                                                onClick = { cashFlowMenuOpen = true },
                                                label = {
                                                    Text(
                                                        text = summary.cashFlowPeriod.displayNameEs,
                                                        maxLines = 1
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Cambiar periodo de flujo de caja",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            )
                                            DropdownMenu(
                                                expanded = cashFlowMenuOpen,
                                                onDismissRequest = { cashFlowMenuOpen = false }
                                            ) {
                                                CashFlowPeriod.entries.forEach { periodOption ->
                                                    DropdownMenuItem(
                                                        text = { Text(periodOption.displayNameEs) },
                                                        onClick = {
                                                            cashFlowMenuOpen = false
                                                            onAction(WalletAction.ChangeCashFlowPeriod(periodOption))
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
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
                                                Icon(
                                                    Icons.AutoMirrored.Filled.TrendingUp,
                                                    null,
                                                    tint = financeColors.income,
                                                    modifier = Modifier.size(16.dp)
                                                )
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
                                                Icon(
                                                    Icons.AutoMirrored.Filled.TrendingDown,
                                                    null,
                                                    tint = financeColors.expense,
                                                    modifier = Modifier.size(16.dp)
                                                )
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

                        DashboardWidgetId.BALANCE_TREND -> {
                            var trendMenuOpen by remember { mutableStateOf(false) }
                            Card(
                                shape = WalletCardShape,
                                border = cardBorder,
                                colors = cardColors,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Tendencia del Saldo",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box {
                                            AssistChip(
                                                onClick = { trendMenuOpen = true },
                                                label = {
                                                    Text(
                                                        text = summary.balanceTrendPeriod.displayNameEs,
                                                        maxLines = 1
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Cambiar periodo",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            )
                                            DropdownMenu(
                                                expanded = trendMenuOpen,
                                                onDismissRequest = { trendMenuOpen = false }
                                            ) {
                                                BalanceTrendPeriod.entries.forEach { periodOption ->
                                                    DropdownMenuItem(
                                                        text = { Text(periodOption.displayNameEs) },
                                                        onClick = {
                                                            trendMenuOpen = false
                                                            onAction(WalletAction.ChangeBalanceTrendPeriod(periodOption))
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "HOY",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                letterSpacing = 0.6.sp
                                            )
                                            Text(
                                                text = summary.totalNetWorthInBase.format(includeCurrencyCode = true),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "vs. inicio",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = trendPctLabel,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = trendDeltaColor
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    BalanceTrendLineChart(
                                        points = summary.balanceTrendPoints.map { pt ->
                                            ChartBalanceTrendPointUi(
                                                axisLabel = pt.axisLabelEs,
                                                fullDateLabel = pt.fullDateLabelEs,
                                                valueMajor = pt.balanceInBase.toMajorDouble(),
                                                formattedValue = pt.balanceInBase.format(includeCurrencyCode = true)
                                            )
                                        },
                                        currencySymbol = summary.baseCurrency.symbol
                                    )
                                }
                            }
                        }

                        DashboardWidgetId.EVOLUTION_CHART -> {
                            Card(
                                shape = WalletCardShape,
                                border = cardBorder,
                                colors = cardColors,
                                modifier = Modifier.fillMaxWidth()
                            ) {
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
                            Card(
                                shape = WalletCardShape,
                                border = cardBorder,
                                colors = cardColors,
                                modifier = Modifier.fillMaxWidth()
                            ) {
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
                            Card(
                                shape = WalletCardShape,
                                border = cardBorder,
                                colors = cardColors,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Últimos Movimientos",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "ÚLTIMOS 30 DÍAS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        letterSpacing = 0.6.sp
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    val previewTxs = summary.recentTransactions.take(5)
                                    previewTxs.forEachIndexed { txIndex, tx ->
                                        val acctName = state.accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Cuenta"
                                        val destName = tx.destinationAccountId?.let { dstId ->
                                            state.accounts.firstOrNull { it.id == dstId }?.name
                                        }
                                        CompactDashboardTransactionRow(
                                            tx = tx,
                                            accountName = acctName,
                                            destinationAccountName = destName,
                                            onClick = { onEditTransaction(tx) }
                                        )
                                        if (txIndex < previewTxs.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Ver más",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { onNavigateToTransactions() }
                                            .padding(vertical = 4.dp)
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

    if (showAlertsCenter) {
        NotificationAlertsCenterSheet(
            isNotificationAccessGranted = state.isNotificationAccessGranted,
            summary = summary,
            onDismiss = { showAlertsCenter = false },
            onOpenNotificationAccessSettings = {
                showAlertsCenter = false
                onOpenNotificationAccessSettings()
            },
            onAcceptSubAccountSuggestion = { suggestion ->
                showAlertsCenter = false
                acceptSuggestionTarget = suggestion
            },
            onKeepSubAccountGlobal = { suggestionId ->
                onAction(WalletAction.KeepSuggestionInGlobal(suggestionId))
            },
            onNavigateToInbox = {
                showAlertsCenter = false
                onNavigateToInbox()
            }
        )
    }

    acceptSuggestionTarget?.let { suggestion ->
        AcceptDiscoveredSubAccountDialog(
            suggestion = suggestion,
            onDismiss = { acceptSuggestionTarget = null },
            onConfirm = { customName, type, currency, movePast ->
                onAction(
                    WalletAction.AcceptSubAccountSuggestion(
                        suggestionId = suggestion.id,
                        customName = customName,
                        type = type,
                        currency = currency,
                        retroactivelyMove = movePast
                    )
                )
                acceptSuggestionTarget = null
            }
        )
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

@Composable
private fun NotificationAlertsCenterSheet(
    isNotificationAccessGranted: Boolean,
    summary: DashboardSummary,
    onDismiss: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onAcceptSubAccountSuggestion: (DiscoveredSubAccountSuggestion) -> Unit,
    onKeepSubAccountGlobal: (String) -> Unit,
    onNavigateToInbox: () -> Unit
) {
    val hasAnyAlert = !isNotificationAccessGranted ||
        summary.pendingSubAccountSuggestions.isNotEmpty() ||
        summary.pendingReviewNotifications.isNotEmpty()

    WalletModalSheet(
        onDismissRequest = onDismiss,
        headerContent = {
            Text(
                text = "Centro de avisos",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasAnyAlert) {
                Card(
                    colors = walletCardColors(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = LocalFinanceColors.current.income,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Todo al día",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sin avisos pendientes de lectura automática, subcuentas ni permisos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                if (!isNotificationAccessGranted) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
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
                                    text = "Lectura de notificaciones desactivada",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Habilita el permiso del sistema para capturar pagos automáticamente.",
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
                    Text(
                        text = "Tarjetas o subcuentas detectadas",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    summary.pendingSubAccountSuggestions.forEach { suggestion ->
                        Card(
                            colors = walletCardColors(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            border = walletCardBorder(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.CreditCard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${suggestion.institutionName} *${suggestion.extractedDigits}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${suggestion.inferredType.displayNameEs} • ${suggestion.inferredCurrency.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { onKeepSubAccountGlobal(suggestion.id) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Omitir", style = MaterialTheme.typography.labelMedium)
                                }
                                FilledTonalButton(
                                    onClick = { onAcceptSubAccountSuggestion(suggestion) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Crear", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                if (summary.pendingReviewNotifications.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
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
                                    text = "${summary.pendingReviewNotifications.size} movimiento(s) por revisar",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Confirma en 1 toque para que Wallet aprenda este comercio automáticamente.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDashboardTransactionRow(
    tx: LedgerTransaction,
    accountName: String,
    destinationAccountName: String?,
    onClick: () -> Unit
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
    val icon = when (tx.type) {
        TransactionType.INCOME -> Icons.AutoMirrored.Filled.TrendingUp
        TransactionType.TRANSFER -> Icons.Default.SwapHoriz
        TransactionType.EXPENSE -> Icons.AutoMirrored.Filled.ReceiptLong
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(amountColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = amountColor,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.merchantName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (isReversed || isDeclined) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = if (!destinationAccountName.isNullOrBlank()) {
                "$accountName → $destinationAccountName"
            } else {
                accountName
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix${tx.accountMoney.format(includeCurrencyCode = true)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                textDecoration = if (isReversed || isDeclined) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1
            )
            Text(
                text = formatShortFriendlyDate(tx.dateIso),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatShortFriendlyDate(dateIso: String): String {
    val parsed = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    val today = LocalDate.now()
    return when (parsed) {
        today -> "Hoy"
        today.minusDays(1) -> "Ayer"
        else -> {
            val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-CO"))
            parsed.format(fmt)
        }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRowCard(
    tx: LedgerTransaction,
    accountName: String,
    destinationAccountName: String?,
    categoryName: String?,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null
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

    val interactionModifier = when {
        onLongPress != null || onToggleSelect != null -> Modifier.combinedClickable(
            onClick = {
                if (isSelectionMode) {
                    onToggleSelect?.invoke()
                } else {
                    onEdit?.invoke()
                }
            },
            onLongClick = { onLongPress?.invoke() }
        )
        onEdit != null -> Modifier.clickable(onClick = onEdit)
        else -> Modifier
    }

    val cardBgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surface,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "tx_card_bg"
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "tx_card_border_color"
    )
    val cardBorderWidth by animateDpAsState(
        targetValue = if (isSelected) 1.5.dp else 1.dp,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "tx_card_border_width"
    )

    Card(
        shape = WalletCardShape,
        colors = walletCardColors(cardBgColor),
        border = BorderStroke(cardBorderWidth, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(tween(200, easing = FastOutSlowInEasing))
            .clip(WalletCardShape)
            .then(interactionModifier)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = isSelectionMode,
                    enter = expandHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                    exit = shrinkHorizontally(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect?.invoke() },
                        modifier = Modifier.size(24.dp)
                    )
                }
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
                    AnimatedVisibility(
                        visible = !isSelectionMode,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(130))
                    ) {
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
}

package com.camilo.wallet.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.designsystem.theme.LocalFinanceColors
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.LedgerTransaction
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.domain.usecase.InstitutionBalanceGroup
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class TxFilterMode(val label: String) {
    ALL("Todos"),
    EXPENSES("Gastos"),
    INCOMES("Ingresos"),
    TRANSFERS("Transferencias"),
    REVERSED_OR_DECLINED("Reversos")
}

private data class DayTransactionsGroup(
    val dateIso: String,
    val headerLabelEs: String,
    val transactions: List<LedgerTransaction>
)

@Composable
fun TransactionsScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onEditTransaction: (LedgerTransaction) -> Unit = {},
    onAction: (WalletAction) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val haptic = LocalHapticFeedback.current
    var query by rememberSaveable { mutableStateOf("") }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    var filterMode by rememberSaveable { mutableStateOf(TxFilterMode.ALL) }
    var selectedTxIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    val isSelectionMode = selectedTxIds.isNotEmpty()

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = isSelectionMode || isSearchExpanded) {
        if (isSelectionMode) {
            selectedTxIds = emptySet()
        } else {
            query = ""
            isSearchExpanded = false
        }
    }

    val filteredTransactions by remember(state.allTransactions, query, filterMode) {
        derivedStateOf {
            state.allTransactions.filter { tx ->
                val matchesQuery = query.isBlank() ||
                    tx.merchantName.contains(query, ignoreCase = true) ||
                    tx.note.contains(query, ignoreCase = true) ||
                    tx.originalMoney.currency.name.contains(query, ignoreCase = true)

                val matchesFilter = when (filterMode) {
                    TxFilterMode.ALL -> true
                    TxFilterMode.EXPENSES -> tx.type == TransactionType.EXPENSE &&
                        tx.lifecycleStatus == TransactionLifecycleStatus.APPROVED
                    TxFilterMode.INCOMES -> tx.type == TransactionType.INCOME &&
                        tx.lifecycleStatus == TransactionLifecycleStatus.APPROVED
                    TxFilterMode.TRANSFERS -> tx.type == TransactionType.TRANSFER
                    TxFilterMode.REVERSED_OR_DECLINED -> tx.lifecycleStatus != TransactionLifecycleStatus.APPROVED
                }
                matchesQuery && matchesFilter
            }
        }
    }

    val groupedByDay by remember(filteredTransactions) {
        derivedStateOf {
            val today = LocalDate.now()
            val yesterday = today.minusDays(1)
            filteredTransactions
                .groupBy { it.dateIso }
                .entries
                .sortedByDescending { it.key }
                .map { (dateIso, list) ->
                    val label = formatFriendlyDateEs(dateIso, today, yesterday)
                    DayTransactionsGroup(
                        dateIso = dateIso,
                        headerLabelEs = label,
                        transactions = list.sortedByDescending { it.timestampEpochMillis }
                    )
                }
        }
    }

    val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val categoriesById = remember(state.categories) { state.categories.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "tx_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnimatedContent(
                    targetState = isSelectionMode,
                    transitionSpec = {
                        if (targetState) {
                            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(200, easing = FastOutSlowInEasing)) { -it / 4 })
                                .togetherWith(fadeOut(tween(130)))
                        } else {
                            (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(180, easing = FastOutSlowInEasing)) { it / 4 })
                                .togetherWith(
                                    fadeOut(tween(140)) +
                                        slideOutVertically(tween(140)) { -it / 4 }
                                )
                        }
                    },
                    label = "history_selection_header"
                ) { selecting ->
                    if (selecting) {
                        val visibleIds = filteredTransactions.map { it.id }.toSet()
                        val allSelected = visibleIds.isNotEmpty() && selectedTxIds.containsAll(visibleIds)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { selectedTxIds = emptySet() },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Cancelar selección",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = "${selectedTxIds.size} selec.",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            selectedTxIds = if (allSelected) emptySet() else visibleIds
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.SelectAll,
                                            contentDescription = if (allSelected) "Deseleccionar todos" else "Seleccionar todos",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = { showBulkDeleteConfirm = true },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Eliminar seleccionados",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Historial",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${filteredTransactions.size} movs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isSearchExpanded) {
                                        query = ""
                                        isSearchExpanded = false
                                    } else {
                                        isSearchExpanded = true
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = if (isSearchExpanded) "Cerrar búsqueda" else "Buscar en historial",
                                    tint = if (isSearchExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isSearchExpanded && !isSelectionMode,
                    enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
                ) {
                    WalletSearchPillBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Buscar comercio, nota o moneda...",
                        onClose = {
                            query = ""
                            isSearchExpanded = false
                        },
                        modifier = Modifier.focusRequester(searchFocusRequester)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TxFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        if (groupedByDay.isEmpty()) {
            item(key = "empty_tx") {
                Card(
                    shape = WalletCardShape,
                    colors = walletCardColors(),
                    border = walletCardBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Sin movimientos para mostrar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Toca el botón '+' abajo a la derecha para registrar un gasto, ingreso o transferencia en cualquier moneda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            groupedByDay.forEach { dayGroup ->
                item(key = "day_hdr_${dayGroup.dateIso}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dayGroup.headerLabelEs,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${dayGroup.transactions.size} reg.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(
                    items = dayGroup.transactions,
                    key = { it.id }
                ) { tx ->
                    val isSelected = tx.id in selectedTxIds
                    TransactionRowCard(
                        tx = tx,
                        accountName = accountsById[tx.accountId]?.name ?: "Cuenta",
                        destinationAccountName = tx.destinationAccountId?.let { accountsById[it]?.name },
                        categoryName = tx.categoryId?.let { categoriesById[it]?.name },
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { onAction(WalletAction.DeleteTransaction(tx.id)) },
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelected,
                        onToggleSelect = {
                            selectedTxIds = if (isSelected) selectedTxIds - tx.id else selectedTxIds + tx.id
                        },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedTxIds = selectedTxIds + tx.id
                        }
                    )
                }
            }
        }
    }

    if (showBulkDeleteConfirm && selectedTxIds.isNotEmpty()) {
        val count = selectedTxIds.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text(if (count == 1) "Eliminar movimiento" else "Eliminar $count movimientos") },
            text = {
                Text(
                    if (count == 1) "¿Seguro que quieres eliminar el movimiento seleccionado?"
                    else "¿Seguro que quieres eliminar los $count movimientos seleccionados? Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onAction(WalletAction.DeleteTransactions(selectedTxIds.toList()))
                        selectedTxIds = emptySet()
                        showBulkDeleteConfirm = false
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

private fun formatFriendlyDateEs(
    dateIso: String,
    today: LocalDate,
    yesterday: LocalDate
): String {
    val parsed = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    val months = listOf(
        "ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"
    )
    val shortDate = "${parsed.dayOfMonth} ${months[parsed.monthValue - 1]} ${parsed.year}"
    return when (parsed) {
        today -> "Hoy • $shortDate"
        yesterday -> "Ayer • $shortDate"
        else -> shortDate
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun AddMultiCurrencyTransactionDialog(
    state: WalletUiState,
    editingTransaction: LedgerTransaction? = null,
    preselectedAccountId: String? = null,
    onDismiss: () -> Unit,
    onAction: (WalletAction) -> Unit
) {
    val accounts = state.accounts
    if (accounts.isEmpty()) {
        onDismiss()
        return
    }

    val isEditing = editingTransaction != null
    val financeColors = LocalFinanceColors.current
    val orderedGroups = state.dashboard?.institutionGroups.orEmpty()
    val orderedAccounts = remember(orderedGroups, accounts) {
        if (orderedGroups.isEmpty()) {
            accounts
        } else {
            val fromGroups = orderedGroups.flatMap { grp ->
                buildList {
                    grp.globalAccount?.account?.let { add(it) }
                    grp.subAccounts.forEach { add(it.account) }
                }
            }
            val includedIds = fromGroups.map { it.id }.toSet()
            fromGroups + accounts.filter { it.id !in includedIds }
        }
    }

    val initialAccount = remember(editingTransaction?.id, preselectedAccountId, orderedAccounts) {
        val targetId = editingTransaction?.accountId ?: preselectedAccountId
        targetId?.let { id -> orderedAccounts.firstOrNull { it.id == id } } ?: orderedAccounts.first()
    }
    val initialDestAccount = remember(editingTransaction?.id, initialAccount.id, orderedAccounts) {
        editingTransaction?.destinationAccountId?.let { id -> orderedAccounts.firstOrNull { it.id == id } }
            ?: orderedAccounts.firstOrNull { it.id != initialAccount.id }
            ?: orderedAccounts.first()
    }

    var type by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.type ?: TransactionType.EXPENSE)
    }
    var selectedAccount by remember(editingTransaction?.id, preselectedAccountId) {
        mutableStateOf(initialAccount)
    }
    var destinationAccount by remember(editingTransaction?.id, initialAccount.id) {
        mutableStateOf(initialDestAccount)
    }

    var paymentCurrency by remember(editingTransaction?.id, initialAccount.currency) {
        mutableStateOf(editingTransaction?.originalMoney?.currency ?: initialAccount.currency)
    }
    var currencyMenuOpen by remember { mutableStateOf(false) }

    var amountText by remember(editingTransaction?.id) {
        mutableStateOf(
            editingTransaction?.let { tx ->
                CurrencyInputFormatter.initialRawAmountFromMinor(
                    tx.originalMoney.amountMinor,
                    tx.originalMoney.currency
                )
            } ?: ""
        )
    }
    var showCustomRateField by remember(editingTransaction?.id) { mutableStateOf(false) }
    var customRateText by remember(editingTransaction?.id) { mutableStateOf("") }
    var merchantText by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.merchantName ?: "")
    }
    var noteText by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val initialZonedDateTime = remember(editingTransaction?.id) {
        val ms = editingTransaction?.timestampEpochMillis ?: System.currentTimeMillis()
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    }
    var selectedDate by remember(editingTransaction?.id) { mutableStateOf(initialZonedDateTime.toLocalDate()) }
    var selectedTime by remember(editingTransaction?.id) { mutableStateOf(initialZonedDateTime.toLocalTime().withSecond(0).withNano(0)) }
    var hasCustomDateTime by remember(editingTransaction?.id) { mutableStateOf(false) }
    var showAdvancedDateTime by remember(editingTransaction?.id) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val matchingCategories = remember(state.categories, type) {
        val targetCatType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        state.categories.filter { it.type == targetCatType }
    }
    var selectedCategory by remember(editingTransaction?.id, type) {
        mutableStateOf(
            editingTransaction?.categoryId?.let { cId ->
                matchingCategories.firstOrNull { it.id == cId }
            } ?: matchingCategories.firstOrNull()
        )
    }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var pendingCreatedCategoryName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(matchingCategories, pendingCreatedCategoryName) {
        val targetName = pendingCreatedCategoryName ?: return@LaunchedEffect
        val created = matchingCategories.lastOrNull { it.name.equals(targetName, ignoreCase = true) }
        if (created != null) {
            selectedCategory = created
            pendingCreatedCategoryName = null
        }
    }

    LaunchedEffect(paymentCurrency, selectedAccount.currency) {
        if (paymentCurrency != selectedAccount.currency) {
            onAction(WalletAction.RequestRatePreview(paymentCurrency, selectedAccount.currency))
            customRateText = ""
        }
    }

    val amountMajor = CurrencyInputFormatter.parseRawToMajor(amountText)
    val effectiveRate = if (paymentCurrency == selectedAccount.currency) {
        1.0
    } else {
        customRateText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 } ?: state.previewFxRate
    }
    val convertedPreview = if (amountMajor > 0.0 && paymentCurrency != selectedAccount.currency) {
        Money.fromMajor(amountMajor, paymentCurrency).convertTo(selectedAccount.currency, effectiveRate)
    } else {
        null
    }

    val accentColor = when (type) {
        TransactionType.EXPENSE -> financeColors.expense
        TransactionType.INCOME -> financeColors.income
        TransactionType.TRANSFER -> financeColors.transfer
    }

    WalletModalSheet(
        onDismissRequest = onDismiss,
        headerContent = if (isEditing) {
            {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Editar Movimiento",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar movimiento",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(tween(200, easing = FastOutSlowInEasing))
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // 1. Segmented Type Pill Selector
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        TransactionType.EXPENSE to "Gasto",
                        TransactionType.INCOME to "Ingreso",
                        TransactionType.TRANSFER to "Transferencia"
                    ).forEach { (t, label) ->
                        val selected = type == t
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { type = t }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 2. Hero Amount & Currency Block
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = accentColor.copy(alpha = 0.08f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Monto del movimiento",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { currencyMenuOpen = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${paymentCurrency.symbol} ${paymentCurrency.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = "Cambiar moneda",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = currencyMenuOpen,
                                onDismissRequest = { currencyMenuOpen = false }
                            ) {
                                CurrencyCode.entries.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text("${c.name} — ${c.displayNameEs} (${c.symbol})") },
                                        onClick = {
                                            paymentCurrency = c
                                            currencyMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    FormattedCurrencyTextField(
                        rawValue = amountText,
                        onRawValueChange = { amountText = it },
                        currency = paymentCurrency,
                        textStyle = TextStyle(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        prefixTextStyle = TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (paymentCurrency != selectedAccount.currency) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.CurrencyExchange,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (convertedPreview != null)
                                        "En cuenta: ≈ ${convertedPreview.format(true)}"
                                    else
                                        "Tasa hoy: 1 ${paymentCurrency.name} = %.2f ${selectedAccount.currency.name}".format(effectiveRate),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = if (showCustomRateField) "Usar tasa API" else "Editar tasa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.clickable {
                                    showCustomRateField = !showCustomRateField
                                    if (!showCustomRateField) customRateText = ""
                                }
                            )
                        }

                        if (showCustomRateField) {
                            OutlinedTextField(
                                value = customRateText,
                                onValueChange = { customRateText = it },
                                label = { Text("Tasa personalizada (${paymentCurrency.name} → ${selectedAccount.currency.name})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // 3. Hierarchical Source Account Selector (respects custom account order; shows sub-accounts only when selected!)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (type == TransactionType.TRANSFER) "Desde cuenta" else "Cuenta",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                HierarchicalAccountSelector(
                    groups = orderedGroups,
                    fallbackAccounts = orderedAccounts,
                    selectedAccountId = selectedAccount.id,
                    onSelect = { acct ->
                        selectedAccount = acct
                        if (amountText.isBlank()) {
                            paymentCurrency = acct.currency
                        }
                        if (destinationAccount.id == acct.id) {
                            orderedAccounts.firstOrNull { it.id != acct.id }?.let { destinationAccount = it }
                        }
                    }
                )
            }

            // 4. Destination Account (for Transfers) OR Category Dropdown with "+ Nueva categoría"
            if (type == TransactionType.TRANSFER) {
                if (orderedAccounts.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Hacia cuenta destino",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        HierarchicalAccountSelector(
                            groups = orderedGroups,
                            fallbackAccounts = orderedAccounts,
                            selectedAccountId = destinationAccount.id,
                            excludeAccountId = selectedAccount.id,
                            onSelect = { destinationAccount = it }
                        )
                    }
                }
            } else {
                SheetDropdownField(
                    label = "Categorías",
                    valueText = selectedCategory?.name ?: "Seleccionar categoría",
                    expanded = categoryMenuExpanded,
                    onExpandedChange = { categoryMenuExpanded = it },
                    leadingContent = selectedCategory?.let { cat ->
                        {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex))
                            )
                        }
                    }
                ) {
                    matchingCategories.forEach { cat ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = cat.name,
                                    fontWeight = if (selectedCategory?.id == cat.id) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex))
                                )
                            },
                            onClick = {
                                selectedCategory = cat
                                categoryMenuExpanded = false
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Nueva categoría",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            categoryMenuExpanded = false
                            showCreateCategoryDialog = true
                        }
                    )
                }
            }

            // 5. Merchant / Concept & Optional Note
            OutlinedTextField(
                value = merchantText,
                onValueChange = { merchantText = it },
                label = {
                    Text(
                        when (type) {
                            TransactionType.EXPENSE -> "Comercio o descripción (ej. Éxito, Almuerzo)"
                            TransactionType.INCOME -> "Origen del ingreso (ej. Nómina, Cliente)"
                            TransactionType.TRANSFER -> "Concepto de transferencia (opcional)"
                        }
                    )
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Nota adicional (opcional)") },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 5b. Collapsible Advanced Date & Time Section (closed by default)
            val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAdvancedDateTime = !showAdvancedDateTime }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (hasCustomDateTime) {
                            "Opciones avanzadas • $selectedDate ${selectedTime.format(timeFormatter)}"
                        } else {
                            "Opciones avanzadas (fecha y hora)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        if (showAdvancedDateTime) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = showAdvancedDateTime) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Icon(
                                Icons.Default.DateRange,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(selectedDate.toString())
                        }
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(selectedTime.format(timeFormatter))
                        }
                    }
                    if (hasCustomDateTime) {
                        Text(
                            text = if (isEditing) "Restablecer fecha/hora original" else "Usar fecha y hora actual",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clickable {
                                selectedDate = initialZonedDateTime.toLocalDate()
                                selectedTime = initialZonedDateTime.toLocalTime().withSecond(0).withNano(0)
                                hasCustomDateTime = false
                            }
                        )
                    }
                }
            }

            // 6. Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.8f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    enabled = amountMajor > 0.0 && (type != TransactionType.TRANSFER || destinationAccount.id != selectedAccount.id),
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val origMoney = Money.fromMajor(amountMajor, paymentCurrency)
                        val customRate = customRateText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 }
                        val customTimestampMs = if (hasCustomDateTime) {
                            selectedDate.atTime(selectedTime)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                        } else {
                            null
                        }
                        if (editingTransaction != null) {
                            onAction(
                                WalletAction.UpdateTransaction(
                                    transactionId = editingTransaction.id,
                                    type = type,
                                    originalMoney = origMoney,
                                    accountId = selectedAccount.id,
                                    destinationAccountId = if (type == TransactionType.TRANSFER) destinationAccount.id else null,
                                    categoryId = if (type == TransactionType.TRANSFER) null else selectedCategory?.id,
                                    merchantName = merchantText,
                                    note = noteText,
                                    customRateToAccount = customRate,
                                    customTimestampEpochMillis = customTimestampMs
                                )
                            )
                        } else {
                            onAction(
                                WalletAction.RecordManualTransaction(
                                    type = type,
                                    originalMoney = origMoney,
                                    accountId = selectedAccount.id,
                                    destinationAccountId = if (type == TransactionType.TRANSFER) destinationAccount.id else null,
                                    categoryId = if (type == TransactionType.TRANSFER) null else selectedCategory?.id,
                                    merchantName = merchantText,
                                    note = noteText,
                                    customRateToAccount = customRate,
                                    customTimestampEpochMillis = customTimestampMs
                                )
                            )
                        }
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.6f)
                ) {
                    val btnLabel = if (isEditing) {
                        "Guardar Cambios"
                    } else {
                        when (type) {
                            TransactionType.EXPENSE -> "Guardar Gasto"
                            TransactionType.INCOME -> "Guardar Ingreso"
                            TransactionType.TRANSFER -> "Transferir"
                        }
                    }
                    Text(btnLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { ms ->
                            selectedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            hasCustomDateTime = true
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Seleccionar hora") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        hasCustomDateTime = true
                        showTimePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancelar") }
            }
        )
    }

    if (showCreateCategoryDialog) {
        val targetCatType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        CreateCategoryDialog(
            initialType = targetCatType,
            allowTypeChange = false,
            onDismiss = { showCreateCategoryDialog = false },
            onConfirm = { newName, catType, colorHex ->
                pendingCreatedCategoryName = newName
                onAction(WalletAction.CreateCategory(name = newName, type = catType, colorHex = colorHex))
                showCreateCategoryDialog = false
            }
        )
    }

    if (showDeleteConfirm && editingTransaction != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar movimiento") },
            text = { Text("¿Seguro que quieres eliminar '${editingTransaction.merchantName}' (${editingTransaction.originalMoney.format(true)})?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onAction(WalletAction.DeleteTransaction(editingTransaction.id))
                        showDeleteConfirm = false
                        onDismiss()
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HierarchicalAccountSelector(
    groups: List<InstitutionBalanceGroup>,
    fallbackAccounts: List<Account>,
    selectedAccountId: String,
    excludeAccountId: String? = null,
    onSelect: (Account) -> Unit
) {
    // Build groups with their eligible accounts, strictly preserving the user's custom group order!
    val eligibleGroups = remember(groups, excludeAccountId) {
        groups.mapNotNull { group ->
            val allInGroup = buildList {
                group.globalAccount?.account?.let { add(it) }
                group.subAccounts.forEach { add(it.account) }
            }.filter { it.id != excludeAccountId }
            if (allInGroup.isEmpty()) null else group to allInGroup
        }
    }

    if (eligibleGroups.isEmpty()) {
        val candidates = fallbackAccounts.filter { it.id != excludeAccountId }
        AccountHorizontalSelector(
            accounts = candidates,
            selectedAccountId = selectedAccountId,
            onSelect = onSelect
        )
        return
    }

    val selectedEntry = eligibleGroups.firstOrNull { (_, accts) ->
        accts.any { it.id == selectedAccountId }
    } ?: eligibleGroups.first()
    val (selectedGroup, selectedGroupAccounts) = selectedEntry

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Level 1: Top-level banks / groups in user's exact custom order (NO sub-accounts mixed in!)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = eligibleGroups,
                key = { (grp, _) -> grp.groupKey }
            ) { (group, groupAccounts) ->
                val isGroupSelected = group.groupKey == selectedGroup.groupKey
                val accentColor = Color(group.accentColorHex)
                val defaultAcct = groupAccounts.first()
                val subtitle = if (groupAccounts.size > 1) {
                    "${groupAccounts.size} opciones"
                } else {
                    defaultAcct.currency.name
                }
                Surface(
                    color = if (isGroupSelected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(146.dp)
                        .then(
                            if (isGroupSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                            else Modifier
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (!isGroupSelected) {
                                onSelect(defaultAcct)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.groupTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isGroupSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3500, repeatDelayMillis = 3500)
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        if (isGroupSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Level 2: Only shown if the selected bank actually has Global + sub-accounts/cards!
        AnimatedVisibility(
            visible = selectedGroupAccounts.size > 1,
            enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Cuenta o tarjeta en ${selectedGroup.groupTitle}:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = selectedGroupAccounts,
                        key = { it.id }
                    ) { subAcct ->
                        val isSubSelected = subAcct.id == selectedAccountId
                        val isGlobalOption = subAcct.id == selectedGroup.globalAccount?.account?.id
                        val chipLabel = if (isGlobalOption) {
                            "Global (${subAcct.currency.name})"
                        } else {
                            val hint = subAcct.accountNumberHint?.takeIf { it.isNotBlank() }?.let { " *$it" }.orEmpty()
                            "${subAcct.name}$hint"
                        }
                        FilterChip(
                            selected = isSubSelected,
                            onClick = { onSelect(subAcct) },
                            label = {
                                Text(
                                    text = chipLabel,
                                    maxLines = 1,
                                    fontWeight = if (isSubSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountHorizontalSelector(
    accounts: List<Account>,
    selectedAccountId: String,
    onSelect: (Account) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(items = accounts, key = { it.id }) { acct ->
            val selected = acct.id == selectedAccountId
            val acctColor = Color(acct.colorHex)
            Surface(
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(152.dp)
                    .then(
                        if (selected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                        else Modifier
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(acct) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(acctColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = acct.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3500, repeatDelayMillis = 3500)
                        )
                        Text(
                            text = acct.currency.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

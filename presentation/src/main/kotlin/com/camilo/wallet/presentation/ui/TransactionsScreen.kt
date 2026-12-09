package com.camilo.wallet.presentation.ui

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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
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
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState
import java.time.LocalDate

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
    var query by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableStateOf(TxFilterMode.ALL) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Historial",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${filteredTransactions.size} movs",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar comercio, nota o moneda...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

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
                    TransactionRowCard(
                        tx = tx,
                        accountName = accountsById[tx.accountId]?.name ?: "Cuenta",
                        destinationAccountName = tx.destinationAccountId?.let { accountsById[it]?.name },
                        categoryName = tx.categoryId?.let { categoriesById[it]?.name },
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { onAction(WalletAction.DeleteTransaction(tx.id)) }
                    )
                }
            }
        }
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialAccount = remember(editingTransaction?.id, preselectedAccountId, accounts) {
        val targetId = editingTransaction?.accountId ?: preselectedAccountId
        targetId?.let { id -> accounts.firstOrNull { it.id == id } } ?: accounts.first()
    }
    val initialDestAccount = remember(editingTransaction?.id, initialAccount.id, accounts) {
        editingTransaction?.destinationAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: accounts.firstOrNull { it.id != initialAccount.id }
            ?: accounts.first()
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                modifier = Modifier.clickable { currencyMenuOpen = true }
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

            // 3. One-Tap Visual Source Account Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (type == TransactionType.TRANSFER) "Desde cuenta" else "Cuenta",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                AccountHorizontalSelector(
                    accounts = accounts,
                    selectedAccountId = selectedAccount.id,
                    onSelect = { acct ->
                        selectedAccount = acct
                        if (amountText.isBlank()) {
                            paymentCurrency = acct.currency
                        }
                        if (destinationAccount.id == acct.id) {
                            accounts.firstOrNull { it.id != acct.id }?.let { destinationAccount = it }
                        }
                    }
                )
            }

            // 4. Destination Account (for Transfers) OR Visual Category Chips
            if (type == TransactionType.TRANSFER) {
                val destCandidates = accounts.filter { it.id != selectedAccount.id }
                if (destCandidates.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Hacia cuenta destino",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        AccountHorizontalSelector(
                            accounts = destCandidates,
                            selectedAccountId = destinationAccount.id,
                            onSelect = { destinationAccount = it }
                        )
                    }
                }
            } else {
                ExposedDropdownMenuBox(
                    expanded = categoryMenuExpanded,
                    onExpandedChange = { categoryMenuExpanded = !categoryMenuExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Seleccionar categoría",
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Categorías") },
                        leadingIcon = selectedCategory?.let { cat ->
                            {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex))
                                )
                            }
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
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
                    }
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
                                    customRateToAccount = customRate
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
                                    customRateToAccount = customRate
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
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1000)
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

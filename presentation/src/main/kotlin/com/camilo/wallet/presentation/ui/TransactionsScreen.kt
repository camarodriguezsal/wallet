package com.camilo.wallet.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.TransactionLifecycleStatus
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

private enum class TxFilterMode(val label: String) {
    ALL("Todos"),
    EXPENSES("Gastos"),
    INCOMES("Ingresos"),
    TRANSFERS("Transferencias"),
    REVERSED_OR_DECLINED("Reversos / Rechazos")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit
) {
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Historial de Movimientos",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar comercio, moneda (USD, EUR) o nota...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        if (filteredTransactions.isEmpty()) {
            item(key = "empty_tx") {
                Text(
                    text = "No hay movimientos con este filtro. Usa el botón '+' para registrar un pago en cualquier moneda o prueba el Simulador NLP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            items(
                items = filteredTransactions,
                key = { it.id }
            ) { tx ->
                TransactionRowCard(
                    tx = tx,
                    accountName = accountsById[tx.accountId]?.name ?: "Cuenta",
                    destinationAccountName = tx.destinationAccountId?.let { accountsById[it]?.name },
                    categoryName = tx.categoryId?.let { categoriesById[it]?.name },
                    onDelete = { onAction(WalletAction.DeleteTransaction(tx.id)) }
                )
            }
        }
    }
}

@Composable
fun AddMultiCurrencyTransactionDialog(
    state: WalletUiState,
    onDismiss: () -> Unit,
    onAction: (WalletAction) -> Unit
) {
    val accounts = state.accounts
    if (accounts.isEmpty()) {
        onDismiss()
        return
    }

    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var selectedAccount by remember { mutableStateOf(accounts.first()) }
    var accountMenuOpen by remember { mutableStateOf(false) }

    var destinationAccount by remember {
        mutableStateOf(accounts.getOrNull(1) ?: accounts.first())
    }
    var destMenuOpen by remember { mutableStateOf(false) }

    var paymentCurrency by remember { mutableStateOf(selectedAccount.currency) }
    var currencyMenuOpen by remember { mutableStateOf(false) }

    var amountText by remember { mutableStateOf("") }
    var customRateText by remember { mutableStateOf("") }
    var merchantText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val matchingCategories = remember(state.categories, type) {
        val targetCatType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        state.categories.filter { it.type == targetCatType }
    }
    var selectedCategory by remember(type) {
        mutableStateOf(matchingCategories.firstOrNull())
    }
    var catMenuOpen by remember { mutableStateOf(false) }

    // Fetch live FX preview whenever payment currency != selected account currency!
    LaunchedEffect(paymentCurrency, selectedAccount.currency) {
        if (paymentCurrency != selectedAccount.currency) {
            onAction(WalletAction.RequestRatePreview(paymentCurrency, selectedAccount.currency))
            customRateText = ""
        }
    }

    val amountMajor = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Movimiento Multi-Moneda") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        TransactionType.EXPENSE to "Gasto",
                        TransactionType.INCOME to "Ingreso",
                        TransactionType.TRANSFER to "Transferencia"
                    ).forEach { (t, label) ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(label) }
                        )
                    }
                }

                // Amount + Payment Currency Selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Monto") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { currencyMenuOpen = true },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Text(paymentCurrency.name)
                        }
                        DropdownMenu(expanded = currencyMenuOpen, onDismissRequest = { currencyMenuOpen = false }) {
                            CurrencyCode.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} — ${c.displayNameEs}") },
                                    onClick = { paymentCurrency = c; currencyMenuOpen = false }
                                )
                            }
                        }
                    }
                }

                // Account Selector
                Column {
                    OutlinedButton(onClick = { accountMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Cuenta origen: ${selectedAccount.name} (${selectedAccount.currency.name})")
                    }
                    DropdownMenu(expanded = accountMenuOpen, onDismissRequest = { accountMenuOpen = false }) {
                        accounts.forEach { acct ->
                            DropdownMenuItem(
                                text = { Text("${acct.name} (${acct.currency.name})") },
                                onClick = {
                                    selectedAccount = acct
                                    accountMenuOpen = false
                                }
                            )
                        }
                    }
                }

                // Live FX Conversion Preview + Editable Custom Rate when paying in foreign currency!
                if (paymentCurrency != selectedAccount.currency) {
                    OutlinedTextField(
                        value = customRateText,
                        onValueChange = { customRateText = it },
                        label = {
                            Text("Tasa FX (API hoy: %.4f %s)".format(state.previewFxRate, selectedAccount.currency.name))
                        },
                        placeholder = { Text("Dejar vacío para usar tasa API") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (convertedPreview != null) {
                        Text(
                            text = "Se guardará original ${Money.fromMajor(amountMajor, paymentCurrency).format(true)} y descontará ≈ ${convertedPreview.format(true)} en la cuenta.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (type == TransactionType.TRANSFER) {
                    Column {
                        OutlinedButton(onClick = { destMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Cuenta destino: ${destinationAccount.name} (${destinationAccount.currency.name})")
                        }
                        DropdownMenu(expanded = destMenuOpen, onDismissRequest = { destMenuOpen = false }) {
                            accounts.filter { it.id != selectedAccount.id }.forEach { acct ->
                                DropdownMenuItem(
                                    text = { Text("${acct.name} (${acct.currency.name})") },
                                    onClick = {
                                        destinationAccount = acct
                                        destMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Column {
                        OutlinedButton(onClick = { catMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Categoría: ${selectedCategory?.name ?: "Seleccionar"}")
                        }
                        DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                            matchingCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCategory = cat
                                        catMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = merchantText,
                    onValueChange = { merchantText = it },
                    label = { Text(if (type == TransactionType.TRANSFER) "Concepto" else "Comercio / Pagador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota opcional") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = amountMajor > 0.0,
                onClick = {
                    val origMoney = Money.fromMajor(amountMajor, paymentCurrency)
                    val customRate = customRateText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 }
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
                    onDismiss()
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

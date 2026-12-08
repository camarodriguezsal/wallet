package com.camilo.wallet.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.InstitutionRoutingMode
import com.camilo.wallet.domain.usecase.AccountBalanceOverview
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

@Composable
fun AccountsScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit
) {
    val summary = state.dashboard ?: return

    var showNewBankDialog by remember { mutableStateOf(false) }
    var addSubAccountTarget by remember { mutableStateOf<Pair<String?, String?>?>(null) } // (institutionId, parentGlobalId)
    var renameTarget by remember { mutableStateOf<Account?>(null) }
    var acceptSuggestionTarget by remember { mutableStateOf<DiscoveredSubAccountSuggestion?>(null) }
    var createAutoContribForAccountId by remember { mutableStateOf<String?>(null) }
    var showCreateAutoContribDialog by remember { mutableStateOf(false) }

    val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }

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
        item(key = "accounts_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bancos, Cuentas y Tarjetas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Usa cuentas globales por banco o separa subcuentas/tarjetas (*1234) en cualquier moneda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(onClick = { showNewBankDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Banco")
                    }
                    OutlinedButton(onClick = {
                        createAutoContribForAccountId = null
                        showCreateAutoContribDialog = true
                    }) {
                        Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Aporte")
                    }
                }
            }
        }

        // 0. Automatic Contributions & Savings Rules Section
        if (state.autoContributionRules.isNotEmpty()) {
            item(key = "auto_contrib_title") {
                Text(
                    text = "Aportes Automáticos Activos (${state.autoContributionRules.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(
                items = state.autoContributionRules,
                key = { "auto_${it.id}" }
            ) { rule ->
                AutoContributionRuleCard(
                    rule = rule,
                    accountsById = accountsById,
                    onAction = onAction
                )
            }
        }

        // 1. Newly Discovered Sub-Accounts / Cards from Notifications!
        if (summary.pendingSubAccountSuggestions.isNotEmpty()) {
            item(key = "suggestions_title") {
                Text(
                    text = "Subcuentas / Tarjetas Detectadas en Mensajes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(
                items = summary.pendingSubAccountSuggestions,
                key = { it.id }
            ) { suggestion ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${suggestion.institutionName} • Terminada en *${suggestion.extractedDigits}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Detectada como ${suggestion.inferredType.displayNameEs} (${suggestion.inferredCurrency.name}). Ejemplo: \"${suggestion.sampleNotificationText}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { acceptSuggestionTarget = suggestion }) {
                                Text("Crear y Nombrar")
                            }
                            OutlinedButton(
                                onClick = { onAction(WalletAction.KeepSuggestionInGlobal(suggestion.id)) }
                            ) {
                                Text("Mantener Global")
                            }
                        }
                    }
                }
            }
        }

        // 2. Hierarchical Institution Groups (Bank Global + Sub-Accounts/Cards)
        items(
            items = summary.institutionGroups,
            key = { it.institution?.id ?: "standalone_group" }
        ) { group ->
            val inst = group.institution
            val globalAcct = group.globalAccount
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                                Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = group.groupTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Total (${state.baseCurrency.name}): ${group.totalInBaseCurrency.format(true)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (inst != null) {
                            AssistChip(
                                onClick = { onAction(WalletAction.ToggleInstitutionRoutingMode(inst)) },
                                label = {
                                    Text(
                                        if (inst.routingMode == InstitutionRoutingMode.GLOBAL_ONLY)
                                            "Modo: Global"
                                        else
                                            "Modo: Subcuentas"
                                    )
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider()

                    // Global Umbrella Account
                    if (globalAcct != null) {
                        AccountOverviewRow(
                            overview = globalAcct,
                            baseCurrency = state.baseCurrency,
                            isGlobal = inst != null,
                            onRename = { renameTarget = globalAcct.account },
                            onAddAutoContribution = {
                                createAutoContribForAccountId = globalAcct.account.id
                                showCreateAutoContribDialog = true
                            }
                        )
                    }

                    // Individual Sub-Accounts / Cards
                    group.subAccounts.forEach { sub ->
                        AccountOverviewRow(
                            overview = sub,
                            baseCurrency = state.baseCurrency,
                            isGlobal = false,
                            onRename = { renameTarget = sub.account },
                            onAddAutoContribution = {
                                createAutoContribForAccountId = sub.account.id
                                showCreateAutoContribDialog = true
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            addSubAccountTarget = inst?.id to globalAcct?.account?.id
                        }
                    ) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (inst != null)
                                "+ Agregar tarjeta o subcuenta en ${inst.name}"
                            else
                                "+ Agregar cuenta independiente / otra moneda"
                        )
                    }
                }
            }
        }
    }

    // Dialog 1: Create New Bank / Institution
    if (showNewBankDialog) {
        CreateBankDialog(
            defaultCurrency = state.baseCurrency,
            onDismiss = { showNewBankDialog = false },
            onConfirm = { name, country, currency, mode, initMinor ->
                onAction(WalletAction.CreateInstitution(name, country, currency, mode, initMinor))
                showNewBankDialog = false
            }
        )
    }

    // Dialog 2: Create Manual Sub-Account / Card / Standalone Multi-Currency Account
    addSubAccountTarget?.let { (instId, parentId) ->
        CreateSubAccountDialog(
            defaultCurrency = state.baseCurrency,
            isSubAccount = instId != null,
            onDismiss = { addSubAccountTarget = null },
            onConfirm = { name, type, currency, digits, initMinor, limitMinor ->
                onAction(
                    WalletAction.CreateAccountOrSubAccount(
                        institutionId = instId,
                        parentAccountId = parentId,
                        name = name,
                        type = type,
                        currency = currency,
                        accountNumberHint = digits,
                        initialBalanceMinor = initMinor,
                        creditLimitMinor = limitMinor
                    )
                )
                addSubAccountTarget = null
            }
        )
    }

    // Dialog 3: Accept Discovered Sub-Account Suggestion & Name It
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

    // Dialog 4: Rename any Account / Sub-Account
    renameTarget?.let { acct ->
        var newName by remember(acct.id) { mutableStateOf(acct.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Nombrar cuenta / tarjeta") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nombre personalizado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAction(WalletAction.RenameAccount(acct, newName))
                    renameTarget = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancelar") }
            }
        )
    }

    // Dialog 5: Create Automatic Contribution Rule
    if (showCreateAutoContribDialog) {
        CreateAutoContributionDialog(
            accounts = state.accounts,
            categories = state.categories,
            preselectedTargetAccountId = createAutoContribForAccountId,
            onDismiss = { showCreateAutoContribDialog = false },
            onAction = onAction
        )
    }
}

@Composable
private fun AccountOverviewRow(
    overview: AccountBalanceOverview,
    baseCurrency: CurrencyCode,
    isGlobal: Boolean,
    onRename: () -> Unit,
    onAddAutoContribution: () -> Unit
) {
    val acct = overview.account
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = acct.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isGlobal) FontWeight.SemiBold else FontWeight.Medium
                )
                IconButton(onClick = onRename, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Renombrar cuenta",
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(onClick = onAddAutoContribution, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.Autorenew,
                        contentDescription = "Configurar aporte automático a esta cuenta",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            val meta = buildString {
                append(acct.type.displayNameEs)
                append(" • ${acct.currency.name}")
                if (!acct.accountNumberHint.isNullOrBlank()) {
                    append(" • *${acct.accountNumberHint}")
                }
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = overview.nativeBalance.format(includeCurrencyCode = true),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (acct.currency != baseCurrency) {
                Text(
                    text = "≈ ${overview.convertedBaseBalance.format(true)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CreateBankDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onConfirm: (String, String, CurrencyCode, InstitutionRoutingMode, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("CO") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var suggestSubAccounts by remember { mutableStateOf(true) }
    var initialBalanceText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar Banco o Entidad") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del banco (ej. BBVA, Bank of America)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = countryCode,
                        onValueChange = { countryCode = it.take(3).uppercase() },
                        label = { Text("País (CO, US, ES)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { currencyExpanded = true },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Text("Moneda: ${currency.name}")
                        }
                        DropdownMenu(expanded = currencyExpanded, onDismissRequest = { currencyExpanded = false }) {
                            CurrencyCode.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} (${c.symbol})") },
                                    onClick = { currency = c; currencyExpanded = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = initialBalanceText,
                    onValueChange = { initialBalanceText = it },
                    label = { Text("Saldo inicial en ${currency.name}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = suggestSubAccounts, onCheckedChange = { suggestSubAccounts = it })
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sugerir subcuentas al detectar números (*1234)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val major = initialBalanceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val minor = Money.fromMajor(major, currency).amountMinor
                    val mode = if (suggestSubAccounts) {
                        InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS
                    } else {
                        InstitutionRoutingMode.GLOBAL_ONLY
                    }
                    onConfirm(name, countryCode, currency, mode, minor)
                }
            ) { Text("Crear Banco") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun CreateSubAccountDialog(
    defaultCurrency: CurrencyCode,
    isSubAccount: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, AccountType, CurrencyCode, String?, Long, Long?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(if (isSubAccount) AccountType.CREDIT_CARD else AccountType.SAVINGS) }
    var typeExpanded by remember { mutableStateOf(false) }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var digitsHint by remember { mutableStateOf("") }
    var initialBalanceText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isSubAccount) "Nueva Subcuenta o Tarjeta" else "Nueva Cuenta Multi-Moneda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. Visa Viajes, Ahorros USD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        OutlinedButton(onClick = { typeExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(type.displayNameEs, maxLines = 1)
                        }
                        DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            AccountType.entries.filter { it != AccountType.GLOBAL_INSTITUTION }.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.displayNameEs) },
                                    onClick = { type = t; typeExpanded = false }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        OutlinedButton(onClick = { currencyExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(currency.name)
                        }
                        DropdownMenu(expanded = currencyExpanded, onDismissRequest = { currencyExpanded = false }) {
                            CurrencyCode.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} (${c.symbol})") },
                                    onClick = { currency = c; currencyExpanded = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = digitsHint,
                    onValueChange = { digitsHint = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Últimos 3-4 dígitos en mensajes (ej. 1234, opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = initialBalanceText,
                    onValueChange = { initialBalanceText = it },
                    label = { Text("Saldo inicial (${currency.name})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val major = initialBalanceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val minor = Money.fromMajor(major, currency).amountMinor
                    onConfirm(name, type, currency, digitsHint.ifBlank { null }, minor, null)
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AcceptDiscoveredSubAccountDialog(
    suggestion: DiscoveredSubAccountSuggestion,
    onDismiss: () -> Unit,
    onConfirm: (String, AccountType, CurrencyCode, Boolean) -> Unit
) {
    var customName by remember(suggestion.id) {
        mutableStateOf("${suggestion.institutionName} *${suggestion.extractedDigits}")
    }
    var type by remember(suggestion.id) { mutableStateOf(suggestion.inferredType) }
    var typeExpanded by remember { mutableStateOf(false) }
    var currency by remember(suggestion.id) { mutableStateOf(suggestion.inferredCurrency) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var movePast by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nombrar Subcuenta *${suggestion.extractedDigits}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Nombre personalizado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        OutlinedButton(onClick = { typeExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(type.displayNameEs, maxLines = 1)
                        }
                        DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            AccountType.entries.filter { it != AccountType.GLOBAL_INSTITUTION }.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.displayNameEs) },
                                    onClick = { type = t; typeExpanded = false }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        OutlinedButton(onClick = { currencyExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(currency.name)
                        }
                        DropdownMenu(expanded = currencyExpanded, onDismissRequest = { currencyExpanded = false }) {
                            CurrencyCode.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { currency = c; currencyExpanded = false }
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = movePast, onCheckedChange = { movePast = it })
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mover movimientos previos con *${suggestion.extractedDigits} a esta subcuenta",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(customName, type, currency, movePast) }) {
                Text("Crear Subcuenta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

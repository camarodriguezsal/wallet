package com.camilo.wallet.presentation.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.designsystem.components.ReorderableColumn
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AccountType
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.model.DiscoveredSubAccountSuggestion
import com.camilo.wallet.domain.model.FinancialInstitution
import com.camilo.wallet.domain.model.InstitutionRoutingMode
import com.camilo.wallet.domain.usecase.AccountBalanceOverview
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

private val BANK_COLOR_SWATCHES = listOf(
    0xFFF5B800L, // Amarillo Bancolombia
    0xFFD32F2FL, // Rojo Davivienda / Colpatria
    0xFF820AD1L, // Morado Nu
    0xFF7B1FA2L, // Púrpura Nequi
    0xFF00ACC1L, // Turquesa Lulo
    0xFF1565C0L, // Azul BBVA / Bogotá
    0xFF2E7D32L, // Verde Efectivo
    0xFFFF5722L, // Naranja RappiPay
    0xFF607D8BL  // Gris Pizarra Otros
)

@Composable
fun AccountsScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit
) {
    val summary = state.dashboard ?: return

    var showNewBankDialog by remember { mutableStateOf(false) }
    var addSubAccountTarget by remember { mutableStateOf<Pair<String?, String?>?>(null) }
    var editAccountTarget by remember { mutableStateOf<Account?>(null) }
    var deleteInstitutionTarget by remember { mutableStateOf<FinancialInstitution?>(null) }
    var deleteAccountTarget by remember { mutableStateOf<Account?>(null) }
    var acceptSuggestionTarget by remember { mutableStateOf<DiscoveredSubAccountSuggestion?>(null) }
    var createAutoContribForAccountId by remember { mutableStateOf<String?>(null) }
    var showCreateAutoContribDialog by remember { mutableStateOf(false) }
    var isReorderingDragActive by remember { mutableStateOf(false) }

    val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !isReorderingDragActive,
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
                        text = "Mantén presionado un banco para subirlo o bajarlo de posición. Edita saldos o elimina los que no uses.",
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

        // 1. Newly Discovered Sub-Accounts / Cards from Notifications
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

        // 2. Reorderable Bank Groups (Long-press & drag up/down to customize order!)
        val bankGroups = summary.institutionGroups.filter { it.institution != null }
        val standaloneGroups = summary.institutionGroups.filter { it.institution == null }

        if (bankGroups.isNotEmpty()) {
            item(key = "reorderable_banks_section") {
                ReorderableColumn(
                    items = bankGroups,
                    key = { it.institution!!.id },
                    spacing = 14.dp,
                    onDraggingStateChange = { isReorderingDragActive = it },
                    onReorder = { reordered ->
                        onAction(
                            WalletAction.ReorderInstitutions(
                                reordered.mapNotNull { it.institution?.id }
                            )
                        )
                    }
                ) { group, isDragging, _, _ ->
                    InstitutionGroupCard(
                        group = group,
                        baseCurrency = state.baseCurrency,
                        isDragging = isDragging,
                        showDragHandle = bankGroups.size > 1,
                        onSubDraggingChange = { isReorderingDragActive = it },
                        onToggleRoutingMode = { inst -> onAction(WalletAction.ToggleInstitutionRoutingMode(inst)) },
                        onDeleteInstitution = { inst -> deleteInstitutionTarget = inst },
                        onEditAccount = { acct -> editAccountTarget = acct },
                        onDeleteAccount = { acct -> deleteAccountTarget = acct },
                        onAddAutoContribution = { acctId ->
                            createAutoContribForAccountId = acctId
                            showCreateAutoContribDialog = true
                        },
                        onAddSubAccount = { instId, parentId ->
                            addSubAccountTarget = instId to parentId
                        },
                        onReorderSubAccounts = { orderedSubIds ->
                            onAction(WalletAction.ReorderAccounts(orderedSubIds))
                        }
                    )
                }
            }
        }

        // 3. Standalone Groups (Efectivo & Otros)
        items(
            items = standaloneGroups,
            key = { "standalone_${it.groupTitle}" }
        ) { group ->
            InstitutionGroupCard(
                group = group,
                baseCurrency = state.baseCurrency,
                isDragging = false,
                showDragHandle = false,
                onSubDraggingChange = { isReorderingDragActive = it },
                onToggleRoutingMode = {},
                onDeleteInstitution = {},
                onEditAccount = { acct -> editAccountTarget = acct },
                onDeleteAccount = { acct -> deleteAccountTarget = acct },
                onAddAutoContribution = { acctId ->
                    createAutoContribForAccountId = acctId
                    showCreateAutoContribDialog = true
                },
                onAddSubAccount = { instId, parentId ->
                    addSubAccountTarget = instId to parentId
                },
                onReorderSubAccounts = { orderedSubIds ->
                    onAction(WalletAction.ReorderAccounts(orderedSubIds))
                }
            )
        }
    }

    // Dialog 1: Create New Bank / Institution (with Quick Presets Catalog & Brand Colors)
    if (showNewBankDialog) {
        CreateBankDialog(
            existingInstitutions = state.institutions,
            defaultCurrency = state.baseCurrency,
            onDismiss = { showNewBankDialog = false },
            onConfirm = { name, country, currency, mode, initMinor, colorHex, keyOverride, pkgs, senders ->
                onAction(
                    WalletAction.CreateInstitution(
                        name = name,
                        countryCode = country,
                        currency = currency,
                        routingMode = mode,
                        initialBalanceMinor = initMinor,
                        colorHex = colorHex,
                        institutionKeyOverride = keyOverride,
                        linkedPackageNames = pkgs,
                        smsSenders = senders
                    )
                )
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

    // Dialog 4: Edit Account (Name, Real Initial Balance, Type, Color)
    editAccountTarget?.let { acct ->
        EditAccountDialog(
            account = acct,
            onDismiss = { editAccountTarget = null },
            onConfirm = { newName, newType, newInitialMinor, newColor ->
                onAction(
                    WalletAction.UpdateAccount(
                        account = acct,
                        newName = newName,
                        newType = newType,
                        newInitialBalanceMinor = newInitialMinor,
                        newColorHex = newColor
                    )
                )
                editAccountTarget = null
            }
        )
    }

    // Dialog 5: Confirm Delete Institution (e.g. Nequi)
    deleteInstitutionTarget?.let { inst ->
        var moveToOtros by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { deleteInstitutionTarget = null },
            title = { Text("Eliminar ${inst.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Se eliminará ${inst.name} y sus subcuentas. Si más adelante lo quieres volver a usar, podrás agregarlo desde '+ Banco'.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = moveToOtros, onCheckedChange = { moveToOtros = it })
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Mover sus movimientos previos al apartado 'Otros'",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onAction(WalletAction.DeleteInstitution(inst.id, inst.name, moveToOtros))
                        deleteInstitutionTarget = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { deleteInstitutionTarget = null }) { Text("Cancelar") }
            }
        )
    }

    // Dialog 6: Confirm Delete Single Account / Sub-account
    deleteAccountTarget?.let { acct ->
        var moveToOtros by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { deleteAccountTarget = null },
            title = { Text("Eliminar '${acct.name}'") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("¿Seguro que quieres eliminar esta cuenta?")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = moveToOtros, onCheckedChange = { moveToOtros = it })
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Conservar sus movimientos en 'Otros'",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onAction(WalletAction.DeleteAccount(acct.id, acct.name, moveToOtros))
                        deleteAccountTarget = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { deleteAccountTarget = null }) { Text("Cancelar") }
            }
        )
    }

    // Dialog 7: Create Automatic Contribution Rule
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InstitutionGroupCard(
    group: com.camilo.wallet.domain.usecase.InstitutionBalanceGroup,
    baseCurrency: CurrencyCode,
    isDragging: Boolean,
    showDragHandle: Boolean,
    onSubDraggingChange: (Boolean) -> Unit,
    onToggleRoutingMode: (FinancialInstitution) -> Unit,
    onDeleteInstitution: (FinancialInstitution) -> Unit,
    onEditAccount: (Account) -> Unit,
    onDeleteAccount: (Account) -> Unit,
    onAddAutoContribution: (String) -> Unit,
    onAddSubAccount: (String?, String?) -> Unit,
    onReorderSubAccounts: (List<String>) -> Unit
) {
    val inst = group.institution
    val globalAcct = group.globalAccount
    val brandColor = Color(group.accentColorHex)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isDragging) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                else Modifier
            ),
        colors = if (isDragging) {
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        } else {
            CardDefaults.elevatedCardColors()
        }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top Row: [DragHandle] [BankIcon] [Marquee Bank Name]  |  [Compact Mode Pill] [Delete]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (showDragHandle) {
                        Icon(
                            Icons.Default.DragIndicator,
                            contentDescription = "Mantén presionado para mover",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(brandColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = brandColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = group.groupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 1200
                            )
                    )
                }

                if (inst != null) {
                    Spacer(Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { onToggleRoutingMode(inst) }
                        ) {
                            Text(
                                text = if (inst.routingMode == InstitutionRoutingMode.GLOBAL_ONLY)
                                    "Global"
                                else
                                    "Subcuentas",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteInstitution(inst) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar banco",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Separated Total Block below title so currency & amount never wrap or split mid-number!
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Total (${baseCurrency.name})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = group.totalInBaseCurrency.format(includeCurrencyCode = true),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider()

            if (globalAcct != null) {
                AccountOverviewRow(
                    overview = globalAcct,
                    baseCurrency = baseCurrency,
                    isGlobal = inst != null,
                    canDelete = inst == null && globalAcct.account.id != DefaultCatalog.ACCT_OTROS_ID,
                    onEdit = { onEditAccount(globalAcct.account) },
                    onDelete = { onDeleteAccount(globalAcct.account) },
                    onAddAutoContribution = { onAddAutoContribution(globalAcct.account.id) }
                )
            }

            if (group.subAccounts.size > 1) {
                ReorderableColumn(
                    items = group.subAccounts,
                    key = { it.account.id },
                    spacing = 2.dp,
                    onDraggingStateChange = onSubDraggingChange,
                    onReorder = { reordered ->
                        onReorderSubAccounts(reordered.map { it.account.id })
                    }
                ) { sub, _, _, _ ->
                    AccountOverviewRow(
                        overview = sub,
                        baseCurrency = baseCurrency,
                        isGlobal = false,
                        canDelete = sub.account.id != DefaultCatalog.ACCT_OTROS_ID,
                        onEdit = { onEditAccount(sub.account) },
                        onDelete = { onDeleteAccount(sub.account) },
                        onAddAutoContribution = { onAddAutoContribution(sub.account.id) }
                    )
                }
            } else {
                group.subAccounts.forEach { sub ->
                    AccountOverviewRow(
                        overview = sub,
                        baseCurrency = baseCurrency,
                        isGlobal = false,
                        canDelete = sub.account.id != DefaultCatalog.ACCT_OTROS_ID,
                        onEdit = { onEditAccount(sub.account) },
                        onDelete = { onDeleteAccount(sub.account) },
                        onAddAutoContribution = { onAddAutoContribution(sub.account.id) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { onAddSubAccount(inst?.id, globalAcct?.account?.id) }) {
                Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (inst != null)
                        "+ Agregar tarjeta o subcuenta en ${inst.name}"
                    else
                        "+ Agregar cuenta independiente / otra moneda",
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1400)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountOverviewRow(
    overview: AccountBalanceOverview,
    baseCurrency: CurrencyCode,
    isGlobal: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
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
                    fontWeight = if (isGlobal) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200
                        )
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(26.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Editar cuenta y saldo",
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(onClick = onAddAutoContribution, modifier = Modifier.size(26.dp)) {
                    Icon(
                        Icons.Default.Autorenew,
                        contentDescription = "Configurar aporte automático",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar cuenta",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                    }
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1400)
            )
        }

        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = overview.nativeBalance.format(includeCurrencyCode = true),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (acct.currency != baseCurrency) {
                Text(
                    text = "≈ ${overview.convertedBaseBalance.format(true)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchPicker(
    selectedColorHex: Long,
    onSelect: (Long) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BANK_COLOR_SWATCHES.forEach { hex ->
            val isSelected = hex == selectedColorHex
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .then(
                        if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}

@Composable
private fun EditAccountDialog(
    account: Account,
    onDismiss: () -> Unit,
    onConfirm: (String, AccountType, Long, Long) -> Unit
) {
    var name by remember(account.id) { mutableStateOf(account.name) }
    var type by remember(account.id) { mutableStateOf(account.type) }
    var typeExpanded by remember { mutableStateOf(false) }
    var initialBalanceText by remember(account.id) {
        val major = Money(account.initialBalanceMinor, account.currency).toMajorDouble()
        mutableStateOf(if (major == 0.0) "0" else "%.2f".format(major).removeSuffix(".00").removeSuffix(",00"))
    }
    var colorHex by remember(account.id) { mutableStateOf(account.colorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Cuenta y Saldo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre personalizado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = initialBalanceText,
                    onValueChange = { initialBalanceText = it },
                    label = { Text("Saldo base / disponible (${account.currency.name})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column {
                    OutlinedButton(onClick = { typeExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Tipo: ${type.displayNameEs}")
                    }
                    DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        AccountType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.displayNameEs) },
                                onClick = { type = t; typeExpanded = false }
                            )
                        }
                    }
                }
                Text("Color representativo", style = MaterialTheme.typography.labelMedium)
                ColorSwatchPicker(selectedColorHex = colorHex, onSelect = { colorHex = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                val major = initialBalanceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                val minor = Money.fromMajor(major, account.currency).amountMinor
                onConfirm(name, type, minor, colorHex)
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateBankDialog(
    existingInstitutions: List<FinancialInstitution>,
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onConfirm: (String, String, CurrencyCode, InstitutionRoutingMode, Long, Long, String?, List<String>, List<String>) -> Unit
) {
    val existingKeys = remember(existingInstitutions) {
        existingInstitutions.map { it.institutionKey.lowercase() }.toSet()
    }
    val availablePresets = remember(existingKeys) {
        DefaultCatalog.bankPresetsCatalog.filter { it.institutionKey.lowercase() !in existingKeys }
    }

    var name by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("CO") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var suggestSubAccounts by remember { mutableStateOf(true) }
    var initialBalanceText by remember { mutableStateOf("0") }
    var colorHex by remember { mutableStateOf(BANK_COLOR_SWATCHES.first()) }
    var presetKey by remember { mutableStateOf<String?>(null) }
    var presetPackages by remember { mutableStateOf<List<String>>(emptyList()) }
    var presetSenders by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar Banco o Entidad") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (availablePresets.isNotEmpty()) {
                    Text(
                        text = "Bancos conocidos (toca para prellenar):",
                        style = MaterialTheme.typography.labelMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availablePresets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    name = preset.name
                                    countryCode = preset.countryCode
                                    colorHex = preset.colorHex
                                    presetKey = preset.institutionKey
                                    presetPackages = preset.linkedPackageNames
                                    presetSenders = preset.smsSenders
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.colorHex))
                                    )
                                },
                                label = { Text(preset.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        presetKey = null
                    },
                    label = { Text("Nombre del banco") },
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
                    label = { Text("Saldo disponible inicial (${currency.name})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Color del banco", style = MaterialTheme.typography.labelMedium)
                ColorSwatchPicker(selectedColorHex = colorHex, onSelect = { colorHex = it })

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
                    onConfirm(name, countryCode, currency, mode, minor, colorHex, presetKey, presetPackages, presetSenders)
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
                    label = { Text("Últimos 3-4 dígitos en mensajes (ej. 0469, opcional)") },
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

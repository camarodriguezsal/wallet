package com.camilo.wallet.presentation.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.camilo.wallet.designsystem.components.ReorderableColumn
import com.camilo.wallet.designsystem.theme.LocalFinanceColors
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

private data class LinkableAppOption(
    val packageName: String,
    val displayName: String,
    val isLikelyFinancialOrSms: Boolean
)

@Composable
private fun rememberLinkableAppOptions(state: WalletUiState): List<LinkableAppOption> {
    return remember(state.installedApps, state.monitoredApps) {
        val monitoredByPkg = state.monitoredApps.associateBy { it.packageName }
        val installedByPkg = state.installedApps.associateBy { it.packageName }
        val presetNameByPkg = DefaultCatalog.bankPresetsCatalog
            .flatMap { inst -> inst.linkedPackageNames.map { it to inst.name } }
            .toMap()

        val allPkgs = (
            state.installedApps.map { it.packageName } +
                state.monitoredApps.map { it.packageName }
            ).distinct()

        allPkgs.map { pkg ->
            val inst = installedByPkg[pkg]
            val mon = monitoredByPkg[pkg]
            LinkableAppOption(
                packageName = pkg,
                displayName = inst?.displayName ?: mon?.displayName ?: presetNameByPkg[pkg] ?: pkg,
                isLikelyFinancialOrSms = (inst?.isLikelyFinancialOrSms == true) ||
                    (mon?.isLikelyFinancialOrSms == true) ||
                    presetNameByPkg.containsKey(pkg)
            )
        }.sortedBy { it.displayName.lowercase() }
    }
}

private fun resolveLinkedAppsLabel(
    packageNames: List<String>,
    appOptions: List<LinkableAppOption>
): String {
    if (packageNames.isEmpty()) return "Sin app vinculada"
    val byPkg = appOptions.associateBy { it.packageName.lowercase() }
    val presetNameByPkg = DefaultCatalog.bankPresetsCatalog
        .flatMap { inst -> inst.linkedPackageNames.map { it.lowercase() to inst.name } }
        .toMap()
    val names = packageNames.map { pkg ->
        byPkg[pkg.lowercase()]?.displayName
            ?: presetNameByPkg[pkg.lowercase()]
            ?: pkg.substringAfterLast('.')
    }.distinct()
    return names.joinToString(", ")
}

@Composable
fun AccountsScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    focusedGroupKey: String? = null,
    onSelectFocusedGroup: (String?) -> Unit = {},
    onEditTransaction: (com.camilo.wallet.domain.model.LedgerTransaction) -> Unit = {},
    onAction: (WalletAction) -> Unit
) {
    val summary = state.dashboard ?: return

    var showNewBankDialog by remember { mutableStateOf(false) }
    var editInstitutionTarget by remember { mutableStateOf<FinancialInstitution?>(null) }
    var addSubAccountTarget by remember { mutableStateOf<Pair<String?, String?>?>(null) }
    var editAccountTarget by remember { mutableStateOf<Account?>(null) }
    var deleteInstitutionTarget by remember { mutableStateOf<FinancialInstitution?>(null) }
    var deleteAccountTarget by remember { mutableStateOf<Account?>(null) }
    var acceptSuggestionTarget by remember { mutableStateOf<DiscoveredSubAccountSuggestion?>(null) }
    var createAutoContribForAccountId by remember { mutableStateOf<String?>(null) }
    var showCreateAutoContribDialog by remember { mutableStateOf(false) }
    var isReorderingDragActive by remember { mutableStateOf(false) }

    val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val categoriesById = remember(state.categories) { state.categories.associateBy { it.id } }
    val linkableApps = rememberLinkableAppOptions(state)

    val focusedGroup = remember(focusedGroupKey, summary.institutionGroups) {
        focusedGroupKey?.let { key ->
            summary.institutionGroups.firstOrNull { it.groupKey == key }
        }
    }

    if (focusedGroup != null) {
        val groupAccountIds = remember(focusedGroup) {
            buildSet {
                focusedGroup.globalAccount?.account?.id?.let { add(it) }
                focusedGroup.subAccounts.forEach { add(it.account.id) }
            }
        }
        val groupTransactions = remember(state.allTransactions, groupAccountIds) {
            state.allTransactions
                .filter { it.accountId in groupAccountIds || it.destinationAccountId in groupAccountIds }
                .sortedByDescending { it.timestampEpochMillis }
        }
        val groupSuggestions = remember(summary.pendingSubAccountSuggestions, focusedGroup) {
            val instId = focusedGroup.institution?.id ?: return@remember emptyList()
            summary.pendingSubAccountSuggestions.filter { it.institutionId == instId }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !isReorderingDragActive,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "focused_bank_header") {
                val inst = focusedGroup.institution
                val brandColor = Color(focusedGroup.accentColorHex)
                val linkedAppText = inst?.let { resolveLinkedAppsLabel(it.linkedPackageNames, linkableApps) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = { onSelectFocusedGroup(null) }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver"
                            )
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = focusedGroup.groupTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 1200
                                )
                            )
                            if (linkedAppText != null) {
                                Text(
                                    text = "Notif: $linkedAppText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        initialDelayMillis = 1500
                                    )
                                )
                            }
                        }
                    }
                    if (inst != null) {
                        Spacer(Modifier.width(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { editInstitutionTarget = inst },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Editar banco y configuración",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { deleteInstitutionTarget = inst },
                                modifier = Modifier.size(32.dp)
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
            }

            if (groupSuggestions.isNotEmpty()) {
                items(
                    items = groupSuggestions,
                    key = { "focused_sug_${it.id}" }
                ) { suggestion ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Nueva tarjeta/subcuenta detectada *${suggestion.extractedDigits}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${suggestion.inferredType.displayNameEs} (${suggestion.inferredCurrency.name})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.height(8.dp))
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

            item(key = "focused_group_card") {
                InstitutionGroupCard(
                    group = focusedGroup,
                    baseCurrency = state.baseCurrency,
                    linkedAppLabel = focusedGroup.institution?.let {
                        resolveLinkedAppsLabel(it.linkedPackageNames, linkableApps)
                    },
                    isDragging = false,
                    showDragHandle = false,
                    showCardHeader = false,
                    onOpenDetail = null,
                    onEditInstitution = { inst -> editInstitutionTarget = inst },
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

            item(key = "focused_tx_title") {
                Text(
                    text = "Movimientos de ${focusedGroup.groupTitle} (${groupTransactions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (groupTransactions.isEmpty()) {
                item(key = "focused_tx_empty") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Aún no hay movimientos registrados en ${focusedGroup.groupTitle}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = groupTransactions,
                    key = { "focused_tx_${it.id}" }
                ) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        accountName = accountsById[tx.accountId]?.name ?: focusedGroup.groupTitle,
                        destinationAccountName = tx.destinationAccountId?.let { accountsById[it]?.name },
                        categoryName = tx.categoryId?.let { categoriesById[it]?.name },
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { onAction(WalletAction.DeleteTransaction(tx.id)) }
                    )
                }
            }
        }
    } else {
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
                    Text(
                        text = "Bancos, Cuentas y Tarjetas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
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

            // 2. Unified Compact Reorderable Account Groups (Banks + Efectivo + Otros!)
            if (summary.institutionGroups.isNotEmpty()) {
                item(key = "reorderable_all_account_groups") {
                    ReorderableColumn(
                        items = summary.institutionGroups,
                        key = { it.groupKey },
                        spacing = 10.dp,
                        onDraggingStateChange = { isReorderingDragActive = it },
                        onReorder = { reordered ->
                            onAction(
                                WalletAction.ReorderAccountGroups(
                                    reordered.map { it.groupKey }
                                )
                            )
                        }
                    ) { group, isDragging, _, _ ->
                        CompactAccountGroupCard(
                            group = group,
                            isDragging = isDragging,
                            showDragHandle = summary.institutionGroups.size > 1,
                            onClick = { onSelectFocusedGroup(group.groupKey) }
                        )
                    }
                }
            }
        }
    }

    // Dialog 1: Create New Bank / Institution (Dropdown for Known Banks + Linked Notification App!)
    if (showNewBankDialog) {
        CreateBankDialog(
            existingInstitutions = state.institutions,
            linkableApps = linkableApps,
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

    // Dialog 1b: Edit Existing Bank, Linked Notification App & Sub-accounts Mode
    editInstitutionTarget?.let { inst ->
        EditInstitutionDialog(
            institution = inst,
            linkableApps = linkableApps,
            onDismiss = { editInstitutionTarget = null },
            onConfirm = { newName, newColor, linkedPkgs, smsSenders, newRoutingMode ->
                onAction(
                    WalletAction.UpdateInstitution(
                        institution = inst,
                        newName = newName,
                        newColorHex = newColor,
                        linkedPackageNames = linkedPkgs,
                        smsSenders = smsSenders,
                        routingMode = newRoutingMode
                    )
                )
                editInstitutionTarget = null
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
private fun CompactAccountGroupCard(
    group: com.camilo.wallet.domain.usecase.InstitutionBalanceGroup,
    isDragging: Boolean,
    showDragHandle: Boolean,
    onClick: () -> Unit
) {
    val brandColor = Color(group.accentColorHex)
    val financeColors = LocalFinanceColors.current
    val isDebt = group.totalInBaseCurrency.isNegative

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isDragging) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = if (isDragging) {
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        } else {
            CardDefaults.elevatedCardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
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
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200
                        )
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    if (isDebt) {
                        Text(
                            text = "Deuda",
                            style = MaterialTheme.typography.labelSmall,
                            color = financeColors.expense,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = group.totalInBaseCurrency.format(includeCurrencyCode = true),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isDebt -> financeColors.expense
                            group.totalInBaseCurrency.amountMinor > 0L -> financeColors.income
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Abrir cuenta",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InstitutionGroupCard(
    group: com.camilo.wallet.domain.usecase.InstitutionBalanceGroup,
    baseCurrency: CurrencyCode,
    linkedAppLabel: String?,
    isDragging: Boolean,
    showDragHandle: Boolean,
    showCardHeader: Boolean = true,
    onOpenDetail: (() -> Unit)?,
    onEditInstitution: (FinancialInstitution) -> Unit,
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
            if (showCardHeader) {
                // Top Row: [DragHandle] [BankIcon] [Marquee Bank Name]  |  [Compact Mode Pill] [Edit] [Delete]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onOpenDetail != null) Modifier.clickable(onClick = onOpenDetail)
                                else Modifier
                            )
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.groupTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 1200
                                )
                            )
                            if (linkedAppLabel != null) {
                                Text(
                                    text = "Notif: $linkedAppLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        initialDelayMillis = 1500
                                    )
                                )
                            }
                        }
                    }

                    if (inst != null) {
                        Spacer(Modifier.width(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onEditInstitution(inst) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Editar banco y configuración",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteInstitution(inst) },
                                modifier = Modifier.size(28.dp)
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

                Spacer(Modifier.height(10.dp))
            }

            // Separated Total Block so currency & amount never wrap or split mid-number!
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

            if (inst == null || inst.routingMode == InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS) {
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
    var initialBalanceRaw by remember(account.id) {
        mutableStateOf(CurrencyInputFormatter.initialRawAmountFromMinor(account.initialBalanceMinor, account.currency))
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
                FormattedCurrencyTextField(
                    rawValue = initialBalanceRaw,
                    onRawValueChange = { initialBalanceRaw = it },
                    currency = account.currency,
                    label = "Saldo base / disponible (${account.currency.name})",
                    overwriteInitialOnFirstType = true,
                    allowNegative = true,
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
                val minor = CurrencyInputFormatter.parseRawToMinor(initialBalanceRaw, account.currency)
                onConfirm(name, type, minor, colorHex)
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkedAppDropdownSelector(
    selectedPackages: List<String>,
    linkableApps: List<LinkableAppOption>,
    onPackagesChanged: (List<String>) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var onlyFinancial by remember { mutableStateOf(true) }

    val filteredApps = remember(linkableApps, onlyFinancial) {
        if (onlyFinancial) {
            linkableApps.filter { it.isLikelyFinancialOrSms }.ifEmpty { linkableApps }
        } else {
            linkableApps
        }
    }

    val currentLabel = remember(selectedPackages, linkableApps) {
        if (selectedPackages.isEmpty()) {
            "Ninguna (solo SMS / manual)"
        } else {
            resolveLinkedAppsLabel(selectedPackages, linkableApps)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "App de notificaciones vinculada",
                style = MaterialTheme.typography.labelMedium
            )
            FilterChip(
                selected = onlyFinancial,
                onClick = { onlyFinancial = !onlyFinancial },
                label = { Text(if (onlyFinancial) "Financieras" else "Todas") }
            )
        }
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = currentLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("Aplicación a la que hace referencia") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Ninguna (solo SMS / manual)") },
                    onClick = {
                        onPackagesChanged(emptyList())
                        expanded = false
                    }
                )
                filteredApps.forEach { app ->
                    DropdownMenuItem(
                        leadingIcon = {
                            AppIconAvatar(
                                packageName = app.packageName,
                                displayName = app.displayName,
                                size = 26.dp
                            )
                        },
                        text = { Text(app.displayName) },
                        onClick = {
                            onPackagesChanged(listOf(app.packageName))
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateBankDialog(
    existingInstitutions: List<FinancialInstitution>,
    linkableApps: List<LinkableAppOption>,
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onConfirm: (String, String, CurrencyCode, InstitutionRoutingMode, Long, Long, String?, List<String>, List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val existingKeys = remember(existingInstitutions) {
        existingInstitutions.map { it.institutionKey.lowercase() }.toSet()
    }
    val availablePresets = remember(existingKeys) {
        DefaultCatalog.bankPresetsCatalog.filter { it.institutionKey.lowercase() !in existingKeys }
    }

    var presetDropdownExpanded by remember { mutableStateOf(false) }
    var selectedPresetLabel by remember { mutableStateOf("Personalizado (escribir nombre)") }

    var name by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("CO") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var suggestSubAccounts by remember { mutableStateOf(true) }
    var initialBalanceRaw by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(BANK_COLOR_SWATCHES.first()) }
    var presetKey by remember { mutableStateOf<String?>(null) }
    var selectedPackages by remember { mutableStateOf<List<String>>(emptyList()) }
    var smsSendersText by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    val accentColor = Color(colorHex)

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
            Column {
                Text(
                    text = "Nuevo Banco o Entidad",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Elige un banco conocido o crea el tuyo y enlázalo a su app de notificaciones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 1. Known Bank Preset Dropdown
            if (availablePresets.isNotEmpty()) {
                ExposedDropdownMenuBox(
                    expanded = presetDropdownExpanded,
                    onExpandedChange = { presetDropdownExpanded = !presetDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedPresetLabel,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Banco conocido (autocompletar)") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = presetDropdownExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = presetDropdownExpanded,
                        onDismissRequest = { presetDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Personalizado (escribir nombre)") },
                            onClick = {
                                selectedPresetLabel = "Personalizado (escribir nombre)"
                                presetKey = null
                                presetDropdownExpanded = false
                            }
                        )
                        availablePresets.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(preset.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.colorHex))
                                    )
                                },
                                onClick = {
                                    selectedPresetLabel = preset.name
                                    name = preset.name
                                    countryCode = preset.countryCode
                                    colorHex = preset.colorHex
                                    presetKey = preset.institutionKey
                                    selectedPackages = preset.linkedPackageNames
                                    smsSendersText = preset.smsSenders.joinToString(", ")
                                    presetDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 2. Hero Initial Balance & Currency Card (matching Add Expense UX!)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = accentColor.copy(alpha = 0.09f)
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
                            text = "Saldo disponible inicial",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                shadowElevation = 1.dp,
                                modifier = Modifier.clickable { currencyExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${currency.symbol} ${currency.name}",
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
                                expanded = currencyExpanded,
                                onDismissRequest = { currencyExpanded = false }
                            ) {
                                CurrencyCode.entries.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text("${c.name} — ${c.displayNameEs} (${c.symbol})") },
                                        onClick = { currency = c; currencyExpanded = false }
                                    )
                                }
                            }
                        }
                    }

                    FormattedCurrencyTextField(
                        rawValue = initialBalanceRaw,
                        onRawValueChange = { initialBalanceRaw = it },
                        currency = currency,
                        overwriteInitialOnFirstType = true,
                        allowNegative = true,
                        textStyle = TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        prefixTextStyle = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 3. Name & Color
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    presetKey = null
                },
                label = { Text("Nombre del banco o cuenta") },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Color representativo", style = MaterialTheme.typography.labelMedium)
                ColorSwatchPicker(selectedColorHex = colorHex, onSelect = { colorHex = it })
            }

            // 4. Linked Notification App Selector
            LinkedAppDropdownSelector(
                selectedPackages = selectedPackages,
                linkableApps = linkableApps,
                onPackagesChanged = { selectedPackages = it }
            )

            // 5. Collapsible Advanced Options (Country, SMS Keywords, Sub-account detection)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanced = !showAdvanced }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Opciones avanzadas (SMS, país y subcuentas)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = smsSendersText,
                        onValueChange = { smsSendersText = it },
                        label = { Text("Palabras clave en SMS (opcional, ej. banco, 85888)") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = countryCode,
                        onValueChange = { countryCode = it.take(3).uppercase() },
                        label = { Text("País (CO, US, ES)") },
                        shape = RoundedCornerShape(12.dp),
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
                    enabled = name.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val minor = CurrencyInputFormatter.parseRawToMinor(initialBalanceRaw, currency)
                        val mode = if (suggestSubAccounts) {
                            InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS
                        } else {
                            InstitutionRoutingMode.GLOBAL_ONLY
                        }
                        val parsedSenders = smsSendersText
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .ifEmpty { listOf(name.trim().lowercase()) }
                        onConfirm(name, countryCode, currency, mode, minor, colorHex, presetKey, selectedPackages, parsedSenders)
                    },
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text("Crear Banco", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun EditInstitutionDialog(
    institution: FinancialInstitution,
    linkableApps: List<LinkableAppOption>,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, List<String>, List<String>, InstitutionRoutingMode) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(institution.id) { mutableStateOf(institution.name) }
    var colorHex by remember(institution.id) { mutableStateOf(institution.colorHex) }
    var selectedPackages by remember(institution.id) { mutableStateOf(institution.linkedPackageNames) }
    var smsSendersText by remember(institution.id) {
        mutableStateOf(institution.smsSenders.joinToString(", "))
    }
    var routingMode by remember(institution.id) { mutableStateOf(institution.routingMode) }
    var showAdvancedSms by remember(institution.id) { mutableStateOf(false) }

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
            Text(
                text = "Editar Banco y Notificaciones",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre del banco") },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LinkedAppDropdownSelector(
                selectedPackages = selectedPackages,
                linkableApps = linkableApps,
                onPackagesChanged = { selectedPackages = it }
            )

            // Uniform Segmented Pill Selector: "Solo global" first (left), "Subcuentas y tarjetas" second (right)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Organización de productos",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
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
                            InstitutionRoutingMode.GLOBAL_ONLY to "Solo global",
                            InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS to "Subcuentas y tarjetas"
                        ).forEach { (modeOption, label) ->
                            val isSelected = routingMode == modeOption
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSelected) 2.dp else 0.dp,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { routingMode = modeOption }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier.basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            initialDelayMillis = 1400
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = if (routingMode == InstitutionRoutingMode.SUBACCOUNTS_WITH_SUGGESTIONS) {
                        "Permite tarjetas/subcuentas separadas (*1234) y sugiere nuevas al detectarlas en mensajes."
                    } else {
                        "Todos los movimientos de este banco van directo a su cuenta global sin pedir ni mostrar subcuentas."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Color del banco", style = MaterialTheme.typography.labelMedium)
                ColorSwatchPicker(selectedColorHex = colorHex, onSelect = { colorHex = it })
            }

            // Collapsible Advanced Options (SMS Keyword Filters)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvancedSms = !showAdvancedSms }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Opciones avanzadas (filtros de SMS)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        if (showAdvancedSms) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = showAdvancedSms) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = smsSendersText,
                        onValueChange = { smsSendersText = it },
                        label = { Text("Palabras clave en SMS (separadas por coma)") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Usa palabras clave o códigos cortos (ej. davivienda, 85888) para diferenciar mensajes SMS de este banco.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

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
                    enabled = name.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val parsedSenders = smsSendersText
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                        onConfirm(name, colorHex, selectedPackages, parsedSenders, routingMode)
                    },
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text("Guardar Cambios", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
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
    var initialBalanceRaw by remember { mutableStateOf("") }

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
                FormattedCurrencyTextField(
                    rawValue = initialBalanceRaw,
                    onRawValueChange = { initialBalanceRaw = it },
                    currency = currency,
                    label = "Saldo inicial (${currency.name})",
                    overwriteInitialOnFirstType = true,
                    allowNegative = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val minor = CurrencyInputFormatter.parseRawToMinor(initialBalanceRaw, currency)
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

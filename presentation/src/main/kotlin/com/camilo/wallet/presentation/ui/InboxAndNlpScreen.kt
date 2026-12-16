package com.camilo.wallet.presentation.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import com.camilo.wallet.domain.model.NotificationProcessingStatus
import com.camilo.wallet.domain.model.NotificationRecord
import com.camilo.wallet.domain.model.ParsedNotificationIntent
import com.camilo.wallet.domain.model.TransactionType
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

private enum class NlpSectionTab(val label: String) {
    REVIEW_INBOX("Revisión"),
    SIMULATOR("Probar"),
    NOTIFICATION_BANK("Registro")
}

private data class SimulatorPreset(
    val label: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String
)

private val BUILT_IN_PRESETS = listOf(
    SimulatorPreset(
        label = "Davivienda Real ($52k *0469)",
        packageName = "com.google.android.apps.messaging",
        appName = "Mensajes SMS",
        title = "Davivienda",
        body = "DAVIVIENDA: Compra . Aprobado(a), $52,000, Tarjeta *0469, Hora 19:23,Lugar RICO RAPIDO ."
    ),
    SimulatorPreset(
        label = "Google Wallet ($52k Doble)",
        packageName = "com.google.android.apps.walletnfcrel",
        appName = "Google Wallet",
        title = "RICO RAPIDO",
        body = "$ 52.000 •••• 8812"
    ),
    SimulatorPreset(
        label = "Nómina $4M (Dispara Auto-Ahorro)",
        packageName = "com.todo1.mobile",
        appName = "Bancolombia",
        title = "Bancolombia",
        body = "Bancolombia le informa un pago de nomina por $4.000.000,00 en su cuenta *5511"
    ),
    SimulatorPreset(
        label = "Compra USD en Nu",
        packageName = "com.nu.production",
        appName = "Nu Colombia",
        title = "Compra aprobada",
        body = "Compra aprobada por USD 19.99 en AMAZON.COM con tu tarjeta *4321"
    ),
    SimulatorPreset(
        label = "Subcuenta nueva *9988",
        packageName = "com.todo1.mobile",
        appName = "Bancolombia",
        title = "Bancolombia",
        body = "Bancolombia le informa Compra por $84.500,00 en CREPES Y WAFFLES POBLADO T.Cred *9988"
    ),
    SimulatorPreset(
        label = "Doble (Google Wallet *9988)",
        packageName = "com.google.android.apps.walletnfcrel",
        appName = "Google Wallet",
        title = "CREPES Y WAFFLES",
        body = "Pagaste $ 84.500 con Visa •••• 9988"
    ),
    SimulatorPreset(
        label = "Reverso compra *9988",
        packageName = "com.todo1.mobile",
        appName = "Bancolombia",
        title = "Bancolombia",
        body = "Bancolombia le informa Reverso de compra por $84.500,00 en CREPES Y WAFFLES T.Cred *9988"
    ),
    SimulatorPreset(
        label = "Transferencia → Nequi",
        packageName = "com.todo1.mobile",
        appName = "Bancolombia",
        title = "Bancolombia",
        body = "Bancolombia: Transferencia exitosa por $150.000,00 a NEQUI desde cta *5511"
    ),
    SimulatorPreset(
        label = "SMS Smishing (Bloqueado)",
        packageName = "com.google.android.apps.messaging",
        appName = "Mensajes SMS",
        title = "899001",
        body = "Bancolombia: Compra por $980.000 retenida. Cancela aqui https://bit.ly/bcol-seguridad"
    )
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun InboxAndNlpScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var activeTab by rememberSaveable { mutableStateOf(NlpSectionTab.REVIEW_INBOX) }
    var selectedNotificationIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val pendingList = state.dashboard?.pendingReviewNotifications.orEmpty()
    val isSelectionMode = activeTab == NlpSectionTab.NOTIFICATION_BANK && selectedNotificationIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedNotificationIds = emptySet()
    }

    var simPkg by rememberSaveable { mutableStateOf("com.todo1.mobile") }
    var simAppName by rememberSaveable { mutableStateOf("Bancolombia") }
    var simTitle by rememberSaveable { mutableStateOf("Bancolombia") }
    var simBody by rememberSaveable {
        mutableStateOf("Bancolombia le informa Compra por $45.900,00 en EXITO POBLADO T.Cred *1234")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding() + 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a Ajustes")
                    }
                }
                Text(
                    text = "Lectura automática",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            // Uniform 3-column segmented pill selector — never wraps or squeezes tabs!
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NlpSectionTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val label = if (tab == NlpSectionTab.REVIEW_INBOX && pendingList.isNotEmpty()) {
                            "${tab.label} (${pendingList.size})"
                        } else {
                            tab.label
                        }
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    activeTab = tab
                                    if (tab != NlpSectionTab.NOTIFICATION_BANK) {
                                        selectedNotificationIds = emptySet()
                                    }
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (forward) it / 6 else -it / 6 } +
                    fadeIn(tween(200)))
                    .togetherWith(
                        slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) { if (forward) -it / 8 else it / 8 } +
                            fadeOut(tween(140))
                    )
            },
            label = "nlp_subtab_transition",
            modifier = Modifier.weight(1f)
        ) { currentTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 2.dp,
                    bottom = contentPadding.calculateBottomPadding() + 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (currentTab) {
            NlpSectionTab.REVIEW_INBOX -> {
                if (pendingList.isEmpty()) {
                    item(key = "inbox_empty") {
                        Card(
                            shape = WalletCardShape,
                            colors = walletCardColors(),
                            border = walletCardBorder(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Bandeja al día",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "No tienes notificaciones ambiguas pendientes. Ve a la pestaña 'Probar mensaje' para simular compras en USD, notificaciones dobles, reversos o subcuentas nuevas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(items = pendingList, key = { it.id }) { draft ->
                        PendingNotificationDraftCard(
                            draft = draft,
                            state = state,
                            onAction = onAction
                        )
                    }
                }
            }

            NlpSectionTab.SIMULATOR -> {
                item(key = "simulator_card") {
                    Card(
                        shape = WalletCardShape,
                        colors = walletCardColors(),
                        border = walletCardBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Probar lectura de mensajes",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Toca una plantilla real o pega un mensaje de tu banco para ver cómo Wallet extrae la moneda, convierte tasas, detecta tarjetas (*9988), fusiona duplicados y empata reversos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BUILT_IN_PRESETS.forEach { preset ->
                                    AssistChip(
                                        onClick = {
                                            simPkg = preset.packageName
                                            simAppName = preset.appName
                                            simTitle = preset.title
                                            simBody = preset.body
                                        },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = simPkg,
                                onValueChange = { simPkg = it },
                                label = { Text("Package Name de la app origen") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = simTitle,
                                onValueChange = { simTitle = it },
                                label = { Text("Título de la notificación") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = simBody,
                                onValueChange = { simBody = it },
                                label = { Text("Texto de la notificación / SMS") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    onAction(
                                        WalletAction.SimulateNotification(
                                            packageName = simPkg,
                                            appDisplayName = simAppName,
                                            title = simTitle,
                                            body = simBody
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Probar lectura del mensaje")
                            }
                        }
                    }
                }
            }

            NlpSectionTab.NOTIFICATION_BANK -> {
                item(key = "bank_header_bar") {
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
                        label = "registro_selection_header"
                    ) { selecting ->
                        if (selecting) {
                            val allSelected = selectedNotificationIds.size == state.allNotifications.size &&
                                state.allNotifications.isNotEmpty()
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
                                            onClick = { selectedNotificationIds = emptySet() },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Cancelar selección",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Text(
                                            text = "${selectedNotificationIds.size} selec.",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                selectedNotificationIds = if (allSelected) {
                                                    emptySet()
                                                } else {
                                                    state.allNotifications.map { it.id }.toSet()
                                                }
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.SelectAll,
                                                contentDescription = if (allSelected) "Deseleccionar todas" else "Seleccionar todas",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val chosen = state.allNotifications.filter { it.id in selectedNotificationIds }
                                                if (chosen.isNotEmpty()) {
                                                    val combined = chosen.joinToString("\n\n") { n ->
                                                        val text = if (n.title.isNotBlank()) "${n.title}: ${n.body}" else n.body
                                                        "[${n.appDisplayName}] $text"
                                                    }
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Notificaciones Wallet", combined))
                                                    val msg = if (chosen.size == 1) {
                                                        "1 notificación copiada"
                                                    } else {
                                                        "${chosen.size} notificaciones copiadas"
                                                    }
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    selectedNotificationIds = emptySet()
                                                }
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.ContentCopy,
                                                contentDescription = "Copiar seleccionadas",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val idsToDelete = selectedNotificationIds.toList()
                                                onAction(WalletAction.DeleteNotifications(idsToDelete))
                                                selectedNotificationIds = emptySet()
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Eliminar seleccionadas",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Registro local (${state.allNotifications.size}) • Mantén presionado para seleccionar varias",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (state.allNotifications.isEmpty()) {
                    item(key = "bank_empty") {
                        Card(
                            shape = WalletCardShape,
                            colors = walletCardColors(),
                            border = walletCardBorder(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Aún no hay notificaciones registradas.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = state.allNotifications,
                        key = { it.id }
                    ) { notif ->
                        val isSelected = notif.id in selectedNotificationIds
                        NotificationAuditCard(
                            notif = notif,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onToggleSelect = {
                                selectedNotificationIds = if (isSelected) {
                                    selectedNotificationIds - notif.id
                                } else {
                                    selectedNotificationIds + notif.id
                                }
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedNotificationIds = selectedNotificationIds + notif.id
                            }
                        )
                    }
                }
            }
                }
            }
        }
    }
}

@Composable
private fun PendingNotificationDraftCard(
    draft: NotificationRecord,
    state: WalletUiState,
    onAction: (WalletAction) -> Unit
) {
    val accounts = state.accounts
    val categories = state.categories
    val defaultAccount = accounts.firstOrNull { it.id == draft.suggestedAccountId }
        ?: accounts.firstOrNull()
    var selectedAccount by remember(draft.id, accounts) { mutableStateOf(defaultAccount) }
    var acctMenu by remember { mutableStateOf(false) }

    val initialType = when (draft.suggestedIntent) {
        ParsedNotificationIntent.APPROVED_INCOME -> TransactionType.INCOME
        ParsedNotificationIntent.TRANSFER_OUT,
        ParsedNotificationIntent.CARD_PAYMENT -> TransactionType.TRANSFER
        else -> TransactionType.EXPENSE
    }
    var selectedType by remember(draft.id) { mutableStateOf(initialType) }

    val defaultDest = accounts.firstOrNull { it.id == draft.suggestedDestinationAccountId }
        ?: accounts.firstOrNull { it.id != selectedAccount?.id }
    var selectedDest by remember(draft.id, accounts) { mutableStateOf(defaultDest) }
    var destMenu by remember { mutableStateOf(false) }

    val defaultCategory = categories.firstOrNull { it.id == draft.suggestedCategoryId }
        ?: categories.firstOrNull()
    var selectedCategory by remember(draft.id, categories) { mutableStateOf(defaultCategory) }
    var catMenu by remember { mutableStateOf(false) }

    var merchantName by remember(draft.id) {
        mutableStateOf(draft.extractedMerchant ?: "")
    }

    Card(
        shape = WalletCardShape,
        colors = walletCardColors(),
        border = walletCardBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${draft.appDisplayName} • ${draft.extractedMoney?.format(true) ?: "Monto?"}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Confianza ${(draft.confidence * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "\"${draft.title}: ${draft.body}\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // If this is an ambiguous Reversal with candidate transactions, show 1-tap reversal pairing!
            if (draft.suggestedIntent == ParsedNotificationIntent.REVERSAL && draft.candidateReversalTxIds.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Posibles compras originales para empatar reverso:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        draft.candidateReversalTxIds.mapNotNull { id ->
                            state.allTransactions.firstOrNull { it.id == id }
                        }.forEach { candidateTx ->
                            OutlinedButton(
                                onClick = {
                                    onAction(WalletAction.ApproveReversalPairing(draft.id, candidateTx.id))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Empatar reverso con ${candidateTx.merchantName} (${candidateTx.dateIso})")
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    TransactionType.EXPENSE to "Gasto",
                    TransactionType.INCOME to "Ingreso",
                    TransactionType.TRANSFER to "Transferencia"
                ).forEach { (t, lbl) ->
                    FilterChip(
                        selected = selectedType == t,
                        onClick = { selectedType = t },
                        label = { Text(lbl) }
                    )
                }
            }

            OutlinedTextField(
                value = merchantName,
                onValueChange = { merchantName = it },
                label = { Text("Comercio (se aprenderá)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedButton(onClick = { acctMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedAccount?.name ?: "Cuenta", maxLines = 1)
                    }
                    DropdownMenu(expanded = acctMenu, onDismissRequest = { acctMenu = false }) {
                        accounts.forEach { a ->
                            DropdownMenuItem(
                                text = { Text("${a.name} (${a.currency.name})") },
                                onClick = { selectedAccount = a; acctMenu = false }
                            )
                        }
                    }
                }

                if (selectedType == TransactionType.TRANSFER) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { destMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("→ ${selectedDest?.name ?: "Destino"}", maxLines = 1)
                        }
                        DropdownMenu(expanded = destMenu, onDismissRequest = { destMenu = false }) {
                            accounts.filter { it.id != selectedAccount?.id }.forEach { a ->
                                DropdownMenuItem(
                                    text = { Text(a.name) },
                                    onClick = { selectedDest = a; destMenu = false }
                                )
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { catMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedCategory?.name ?: "Categoría", maxLines = 1)
                        }
                        DropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                            categories.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { selectedCategory = c; catMenu = false }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onAction(WalletAction.DismissDraft(draft.id)) }) {
                    Text("Descartar")
                }
                Button(
                    enabled = selectedAccount != null && draft.extractedMoney != null,
                    onClick = {
                        val acct = selectedAccount ?: return@Button
                        val money = draft.extractedMoney ?: Money(0L, CurrencyCode.COP)
                        onAction(
                            WalletAction.ApproveDraftAsTransaction(
                                notificationId = draft.id,
                                type = selectedType,
                                originalMoney = money,
                                accountId = acct.id,
                                destinationAccountId = if (selectedType == TransactionType.TRANSFER) selectedDest?.id else null,
                                categoryId = if (selectedType == TransactionType.TRANSFER) null else selectedCategory?.id,
                                merchantName = merchantName
                            )
                        )
                    }
                ) {
                    Text("Confirmar y Aprender")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationAuditCard(
    notif: NotificationRecord,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val badgeColor = when (notif.processingStatus) {
        NotificationProcessingStatus.AUTO_POSTED,
        NotificationProcessingStatus.REVIEWED_CONFIRMED -> MaterialTheme.colorScheme.primary
        NotificationProcessingStatus.MERGED_DUPLICATE,
        NotificationProcessingStatus.AUTO_REVERSED -> MaterialTheme.colorScheme.tertiary
        NotificationProcessingStatus.BLOCKED_SMISHING,
        NotificationProcessingStatus.DECLINED_INFO -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val copyNotificationText = {
        val rawText = if (notif.title.isNotBlank()) "${notif.title}: ${notif.body}" else notif.body
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Notificación Wallet", rawText))
        Toast.makeText(context, "Notificación copiada al portapapeles", Toast.LENGTH_SHORT).show()
    }

    val cardBgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surface,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "notif_card_bg"
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "notif_card_border_color"
    )
    val cardBorderWidth by animateDpAsState(
        targetValue = if (isSelected) 1.5.dp else 1.dp,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "notif_card_border_width"
    )

    Card(
        shape = WalletCardShape,
        colors = walletCardColors(cardBgColor),
        border = BorderStroke(cardBorderWidth, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(tween(200, easing = FastOutSlowInEasing))
            .clip(WalletCardShape)
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) onToggleSelect() else copyNotificationText()
                },
                onLongClick = onLongPress
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = isSelectionMode,
                enter = expandHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkHorizontally(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notif.appDisplayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = badgeColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = notif.processingStatus.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (!isSelectionMode) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copiar notificación",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${notif.title}: ${notif.body}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (notif.matchedRuleId != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Regla: ${notif.matchedRuleId} • ${notif.extractedMoney?.format(true).orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

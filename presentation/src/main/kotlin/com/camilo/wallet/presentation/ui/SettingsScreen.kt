package com.camilo.wallet.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

private enum class SettingsSubPage {
    MAIN,
    MONITORED_APPS,
    GOOGLE_WALLET_LINK,
    NLP,
    PRIVACY_THEME,
    BACKUP
}

private data class AppToggleRowUi(
    val packageName: String,
    val displayName: String,
    val isEnabled: Boolean,
    val isLikelyFinancialOrSms: Boolean
)

@Composable
fun SettingsScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    openNlpDirectly: Boolean = false,
    onConsumeOpenNlpDirectly: () -> Unit = {},
    onAction: (WalletAction) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onRequestImportJsonFile: () -> Unit
) {
    var currentSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }

    LaunchedEffect(openNlpDirectly) {
        if (openNlpDirectly) {
            currentSubPage = SettingsSubPage.NLP
            onConsumeOpenNlpDirectly()
        }
    }

    BackHandler(enabled = currentSubPage != SettingsSubPage.MAIN) {
        currentSubPage = SettingsSubPage.MAIN
    }

    when (currentSubPage) {
        SettingsSubPage.MAIN -> SettingsMainMenu(
            state = state,
            contentPadding = contentPadding,
            onAction = onAction,
            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
            onOpenSubPage = { currentSubPage = it }
        )

        SettingsSubPage.MONITORED_APPS -> MonitoredAppsSubScreen(
            state = state,
            contentPadding = contentPadding,
            onAction = onAction,
            onBack = { currentSubPage = SettingsSubPage.MAIN }
        )

        SettingsSubPage.GOOGLE_WALLET_LINK -> GoogleWalletLinkSubScreen(
            state = state,
            contentPadding = contentPadding,
            onAction = onAction,
            onBack = { currentSubPage = SettingsSubPage.MAIN }
        )

        SettingsSubPage.NLP -> InboxAndNlpScreen(
            state = state,
            contentPadding = contentPadding,
            onAction = onAction,
            onBack = { currentSubPage = SettingsSubPage.MAIN }
        )

        SettingsSubPage.PRIVACY_THEME -> PrivacyAndThemeSubScreen(
            state = state,
            contentPadding = contentPadding,
            onAction = onAction,
            onBack = { currentSubPage = SettingsSubPage.MAIN }
        )

        SettingsSubPage.BACKUP -> BackupSubScreen(
            contentPadding = contentPadding,
            onAction = onAction,
            onRequestImportJsonFile = onRequestImportJsonFile,
            onBack = { currentSubPage = SettingsSubPage.MAIN }
        )
    }
}

@Composable
private fun SettingsMainMenu(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenSubPage: (SettingsSubPage) -> Unit
) {
    val activeAppsCount = state.monitoredApps.count { it.isEnabled }
    val linkedGwAccountName = state.googleWalletLinkedAccountId?.let { id ->
        state.accounts.firstOrNull { it.id == id }?.name
    }
    val themeLabel = when (state.themePreference) {
        AppThemePreference.SYSTEM -> "Sistema"
        AppThemePreference.LIGHT -> "Claro"
        AppThemePreference.DARK -> "Oscuro"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_title") {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Compact Notification Listener status card
        item(key = "listener_permission_card") {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (state.isNotificationAccessGranted)
                            "Acceso a Notificaciones: ACTIVO"
                        else
                            "Acceso a Notificaciones: PENDIENTE",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isNotificationAccessGranted)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.error
                    )
                    if (!state.isNotificationAccessGranted) {
                        Text(
                            text = "Habilita Wallet en Acceso a notificaciones (en Android 13+, activa primero 'Permitir ajustes restringidos' en Información de la App).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenNotificationAccessSettings) {
                            Text("Ajustes Android")
                        }
                        OutlinedButton(onClick = { onAction(WalletAction.RefreshEnvironment) }) {
                            Text("Verificar")
                        }
                    }
                }
            }
        }

        // Submenu 1: Monitored Apps
        item(key = "menu_apps") {
            SettingsMenuRowCard(
                icon = Icons.Default.NotificationsActive,
                title = "Aplicaciones con notificaciones",
                subtitle = "$activeAppsCount apps activas • Elegir bancos y mensajería",
                onClick = { onOpenSubPage(SettingsSubPage.MONITORED_APPS) }
            )
        }

        // Submenu 1b: Google Wallet Default Link
        item(key = "menu_google_wallet_link") {
            SettingsMenuRowCard(
                icon = Icons.Default.AccountBalanceWallet,
                title = "Enlace de Google Wallet",
                subtitle = if (linkedGwAccountName != null) {
                    "Enlazado a: $linkedGwAccountName"
                } else {
                    "Sin enlazar (pagos solitarios van a Otros)"
                },
                onClick = { onOpenSubPage(SettingsSubPage.GOOGLE_WALLET_LINK) }
            )
        }

        // Submenu 1c: NLP (Review Inbox, Simulator & Local Notification Bank)
        item(key = "menu_nlp") {
            val pendingCount = state.dashboard?.pendingReviewNotifications?.size ?: 0
            SettingsMenuRowCard(
                icon = Icons.Default.AutoAwesome,
                title = "NLP",
                subtitle = if (pendingCount > 0) {
                    "$pendingCount por revisar • Simulador de pruebas y banco local"
                } else {
                    "Simulador de pruebas, bandeja de revisión y banco local"
                },
                onClick = { onOpenSubPage(SettingsSubPage.NLP) }
            )
        }

        // Submenu 2: Privacy, FX & Theme
        item(key = "menu_privacy_theme") {
            SettingsMenuRowCard(
                icon = Icons.Default.Palette,
                title = "Privacidad, tasas y tema",
                subtitle = "Tema: $themeLabel • ${if (state.offlineFxOnly) "Modo sin conexión" else "Tasas automáticas"}",
                onClick = { onOpenSubPage(SettingsSubPage.PRIVACY_THEME) }
            )
        }

        // Submenu 3: Local Backup
        item(key = "menu_backup") {
            SettingsMenuRowCard(
                icon = Icons.Default.Backup,
                title = "Respaldo local",
                subtitle = "Exportar CSV, Backup JSON completo o restaurar",
                onClick = { onOpenSubPage(SettingsSubPage.BACKUP) }
            )
        }
    }
}

@Composable
private fun SettingsMenuRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SubScreenHeader(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MonitoredAppsSubScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onBack: () -> Unit
) {
    var appQuery by rememberSaveable { mutableStateOf("") }
    var showOnlyFinancialApps by rememberSaveable { mutableStateOf(false) }

    // Strictly alphabetical sorting — toggling an app NEVER jumps or hides the row!
    val mergedApps by remember(state.monitoredApps, state.installedApps, appQuery, showOnlyFinancialApps) {
        derivedStateOf {
            val monitoredByPkg = state.monitoredApps.associateBy { it.packageName }
            val allPackages = (state.monitoredApps.map { it.packageName } +
                state.installedApps.map { it.packageName }).distinct()

            allPackages.map { pkg ->
                val mon = monitoredByPkg[pkg]
                val inst = state.installedApps.firstOrNull { it.packageName == pkg }
                AppToggleRowUi(
                    packageName = pkg,
                    displayName = mon?.displayName ?: inst?.displayName ?: pkg,
                    isEnabled = mon?.isEnabled ?: false,
                    isLikelyFinancialOrSms = (mon?.isLikelyFinancialOrSms == true) ||
                        (inst?.isLikelyFinancialOrSms == true)
                )
            }.filter { row ->
                val matchesQuery = appQuery.isBlank() ||
                    row.displayName.contains(appQuery, ignoreCase = true) ||
                    row.packageName.contains(appQuery, ignoreCase = true)
                val matchesFin = !showOnlyFinancialApps || row.isLikelyFinancialOrSms
                matchesQuery && matchesFin
            }.sortedBy { it.displayName.lowercase() }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "apps_sub_header") {
            SubScreenHeader(title = "Apps con notificaciones", onBack = onBack)
        }

        item(key = "apps_filters") {
            val activeCount = remember(state.monitoredApps) { state.monitoredApps.count { it.isEnabled } }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    placeholder = {
                        Text(
                            text = "Buscar aplicación...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (appQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { appQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showOnlyFinancialApps,
                            onClick = { showOnlyFinancialApps = false },
                            label = { Text("Todas") }
                        )
                        FilterChip(
                            selected = showOnlyFinancialApps,
                            onClick = { showOnlyFinancialApps = true },
                            label = { Text("Financieras y SMS") }
                        )
                    }
                    Text(
                        text = "$activeCount activas",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (mergedApps.isEmpty()) {
            item(key = "apps_empty") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No se encontraron aplicaciones con \"$appQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = mergedApps,
                key = { it.packageName }
            ) { appRow ->
                val toggleApp = { enabled: Boolean ->
                    onAction(
                        WalletAction.ToggleMonitoredApp(
                            packageName = appRow.packageName,
                            displayName = appRow.displayName,
                            isLikelyFinancial = appRow.isLikelyFinancialOrSms,
                            enabled = enabled
                        )
                    )
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { toggleApp(!appRow.isEnabled) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AppIconAvatar(
                                packageName = appRow.packageName,
                                displayName = appRow.displayName,
                                size = 38.dp
                            )
                            Text(
                                text = appRow.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = appRow.isEnabled,
                            onCheckedChange = toggleApp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyAndThemeSubScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "privacy_header") {
            SubScreenHeader(title = "Privacidad, tasas y tema", onBack = onBack)
        }

        item(key = "privacy_card") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modo 100% Sin Conexión", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Desactiva la consulta automática del tipo de cambio y usa únicamente tasas guardadas localmente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = state.offlineFxOnly,
                            onCheckedChange = { onAction(WalletAction.SetOfflineFxOnly(it)) }
                        )
                    }

                    HorizontalDivider()

                    Text("Apariencia", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AppThemePreference.SYSTEM to "Sistema",
                            AppThemePreference.LIGHT to "Claro",
                            AppThemePreference.DARK to "Oscuro"
                        ).forEach { (pref, lbl) ->
                            FilterChip(
                                selected = state.themePreference == pref,
                                onClick = { onAction(WalletAction.ChangeTheme(pref)) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupSubScreen(
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onRequestImportJsonFile: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "backup_header") {
            SubScreenHeader(title = "Respaldo local", onBack = onBack)
        }

        item(key = "backup_options") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Guarda una copia portátil de tus cuentas, subcuentas, aportes automáticos, movimientos y aprendizaje del NLP, o exporta tus movimientos a Excel/Sheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onAction(WalletAction.ExportCsv) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar movimientos a CSV (Excel / Sheets)")
                    }
                    OutlinedButton(
                        onClick = { onAction(WalletAction.ExportJsonBackup) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar Backup completo (JSON)")
                    }
                    OutlinedButton(
                        onClick = onRequestImportJsonFile,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restaurar desde Backup JSON")
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleWalletLinkSubScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onBack: () -> Unit
) {
    val institutionsById = remember(state.institutions) { state.institutions.associateBy { it.id } }
    val selectableAccounts = remember(state.accounts) {
        state.accounts.filter { it.id != DefaultCatalog.ACCT_OTROS_ID }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "gw_header") {
            SubScreenHeader(title = "Enlace de Google Wallet", onBack = onBack)
        }

        item(key = "gw_info") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Cuando pagas con Google Wallet y no llega SMS ni notificación de tu banco, elige aquí a qué banco, cuenta o tarjeta asignar ese gasto. Si no enlazas ninguno, irá automáticamente a 'Otros'. Si sí llega el mensaje real del banco, se fusionará sin duplicar dando prioridad al banco.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        item(key = "gw_option_otros") {
            val isUnlinked = state.googleWalletLinkedAccountId.isNullOrBlank()
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAction(WalletAction.SetGoogleWalletLinkedAccount(null)) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RadioButton(
                        selected = isUnlinked,
                        onClick = { onAction(WalletAction.SetGoogleWalletLinkedAccount(null)) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No enlazar (enviar a Otros)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Los pagos solitarios de Google Wallet caerán en Otros",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(
            items = selectableAccounts,
            key = { "gw_acct_${it.id}" }
        ) { acct ->
            val isSelected = state.googleWalletLinkedAccountId == acct.id
            val bankName = acct.institutionId?.let { institutionsById[it]?.name }
            val meta = buildString {
                if (!bankName.isNullOrBlank()) append("$bankName • ")
                append(acct.type.displayNameEs)
                append(" (${acct.currency.name})")
                if (!acct.accountNumberHint.isNullOrBlank()) append(" • *${acct.accountNumberHint}")
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAction(WalletAction.SetGoogleWalletLinkedAccount(acct.id)) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onAction(WalletAction.SetGoogleWalletLinkedAccount(acct.id)) }
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(acct.colorHex))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = acct.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

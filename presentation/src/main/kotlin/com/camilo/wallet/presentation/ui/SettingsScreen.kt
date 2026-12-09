package com.camilo.wallet.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

private enum class SettingsSubPage {
    MAIN,
    MONITORED_APPS,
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
    onAction: (WalletAction) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onRequestImportJsonFile: () -> Unit
) {
    var currentSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }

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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Activa o desactiva libremente las apps que quieras leer. La lista se mantiene fija en orden alfabético.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    placeholder = { Text("Buscar aplicación...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilterChip(
                    selected = showOnlyFinancialApps,
                    onClick = { showOnlyFinancialApps = !showOnlyFinancialApps },
                    label = { Text("Solo apps financieras y SMS") }
                )
            }
        }

        items(
            items = mergedApps,
            key = { it.packageName }
        ) { appRow ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = appRow.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = appRow.isEnabled,
                        onCheckedChange = { enabled ->
                            onAction(
                                WalletAction.ToggleMonitoredApp(
                                    packageName = appRow.packageName,
                                    displayName = appRow.displayName,
                                    isLikelyFinancial = appRow.isLikelyFinancialOrSms,
                                    enabled = enabled
                                )
                            )
                        }
                    )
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

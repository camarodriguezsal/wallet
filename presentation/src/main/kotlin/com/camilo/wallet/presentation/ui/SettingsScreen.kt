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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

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
    var appQuery by rememberSaveable { mutableStateOf("") }
    var showOnlyFinancialApps by rememberSaveable { mutableStateOf(false) }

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
                val matchesFin = !showOnlyFinancialApps || row.isLikelyFinancialOrSms || row.isEnabled
                matchesQuery && matchesFin
            }.sortedWith(
                compareByDescending<AppToggleRowUi> { it.isEnabled }
                    .thenByDescending { it.isLikelyFinancialOrSms }
                    .thenBy { it.displayName.lowercase() }
            )
        }
    }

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
        item(key = "settings_title") {
            Text(
                text = "Ajustes, Apps Vigiladas y Privacidad",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Notification Access Permission Card
        item(key = "listener_permission_card") {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (state.isNotificationAccessGranted)
                            "Acceso a Notificaciones: ACTIVO"
                        else
                            "Acceso a Notificaciones: PENDIENTE",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isNotificationAccessGranted)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Android entrega notificaciones únicamente si habilitas Custom Wallet en 'Acceso a notificaciones'. Nota en Android 13+: si instalaste el APK directo, entra a Información de la App → menú (⋮) → 'Permitir ajustes restringidos' antes de activar el switch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenNotificationAccessSettings) {
                            Text("Abrir Ajustes de Android")
                        }
                        OutlinedButton(onClick = { onAction(WalletAction.RefreshEnvironment) }) {
                            Text("Verificar estado")
                        }
                    }
                }
            }
        }

        // 2. Privacy, FX Offline Toggle & Theme
        item(key = "privacy_and_theme") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Privacidad, Tasas FX y Tema",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modo 100% Sin Conexión", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Si lo activas, ni siquiera se consultará la tabla pública anónima de divisas; solo se usarán tasas locales.",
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

        // 3. Backups & CSV Export
        item(key = "backups_card") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Respaldo Local (JSON / CSV)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Exporta tus movimientos multi-moneda a Excel/Google Sheets (CSV) o guarda un backup JSON completo incluyendo tus bancos, subcuentas y el aprendizaje de tu motor NLP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onAction(WalletAction.ExportCsv) }) {
                            Text("Exportar CSV")
                        }
                        OutlinedButton(onClick = { onAction(WalletAction.ExportJsonBackup) }) {
                            Text("Backup JSON")
                        }
                        OutlinedButton(onClick = onRequestImportJsonFile) {
                            Text("Restaurar")
                        }
                    }
                }
            }
        }

        // 4. Per-App Notification Allowlist Selector!
        item(key = "monitored_apps_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "¿De qué aplicaciones leer notificaciones?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Solo se procesarán notificaciones de las apps con el interruptor activo. Todas las demás apps del teléfono se ignoran de inmediato.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    placeholder = { Text("Buscar app instalada o packageName...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilterChip(
                    selected = showOnlyFinancialApps,
                    onClick = { showOnlyFinancialApps = !showOnlyFinancialApps },
                    label = { Text("Mostrar solo apps financieras / SMS sugeridas") }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appRow.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = appRow.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

package com.camilo.wallet.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.camilo.wallet.designsystem.components.ReorderableColumn
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.designsystem.components.ReorderableColumn
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.DefaultCatalog
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiState

private enum class SettingsSubPage {
    MAIN,
    CATEGORIES,
    MONITORED_APPS,
    GOOGLE_WALLET_LINK,
    NOTIFICATIONS,
    PRIVACY_THEME,
    BACKUP,
    NLP
}

private val CATEGORY_COLOR_SWATCHES = listOf(
    0xFF2E7D32L, // Verde
    0xFFE65100L, // Naranja
    0xFF1565C0L, // Azul
    0xFF820AD1L, // Morado
    0xFFD32F2FL, // Rojo
    0xFF00ACC1L, // Turquesa
    0xFFF5B800L, // Amarillo
    0xFFEC407AL, // Rosa
    0xFF5C6BC0L, // Índigo
    0xFF607D8BL  // Pizarra
)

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

    AnimatedContent(
        targetState = currentSubPage,
        transitionSpec = {
            val enteringSub = targetState != SettingsSubPage.MAIN
            if (enteringSub) {
                (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 5 } +
                    fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 8 } +
                            fadeOut(tween(150))
                    )
            } else {
                (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 8 } +
                    fadeIn(tween(200)))
                    .togetherWith(
                        slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } +
                            fadeOut(tween(160))
                    )
            }
        },
        label = "settings_subpage_transition"
    ) { subPage ->
        when (subPage) {
            SettingsSubPage.MAIN -> SettingsMainMenu(
                state = state,
                contentPadding = contentPadding,
                onOpenSubPage = { currentSubPage = it }
            )

            SettingsSubPage.NOTIFICATIONS -> NotificationsPermissionSubScreen(
                state = state,
                contentPadding = contentPadding,
                onAction = onAction,
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                onBack = { currentSubPage = SettingsSubPage.MAIN }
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

            SettingsSubPage.CATEGORIES -> CategoriesSubScreen(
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
}

@Composable
private fun SettingsMainMenu(
    state: WalletUiState,
    contentPadding: PaddingValues,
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
    val pendingCount = state.dashboard?.pendingReviewNotifications?.size ?: 0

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

        // 1. Categorías (personalización diaria)
        item(key = "menu_categories") {
            SettingsMenuRowCard(
                icon = Icons.Default.Category,
                title = "Categorías",
                subtitle = "${state.categories.size} categorías • Crea o organiza gastos e ingresos",
                onClick = { onOpenSubPage(SettingsSubPage.CATEGORIES) }
            )
        }

        // 2. Aplicaciones con notificaciones
        item(key = "menu_apps") {
            SettingsMenuRowCard(
                icon = Icons.Default.NotificationsActive,
                title = "Aplicaciones con notificaciones",
                subtitle = "$activeAppsCount apps activas • Elegir bancos y mensajería",
                onClick = { onOpenSubPage(SettingsSubPage.MONITORED_APPS) }
            )
        }

        // 3. Enlace de Google Wallet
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

        // 4. Notificaciones (permiso del sistema y Ajustes Android)
        item(key = "menu_notifications_perm") {
            SettingsMenuRowCard(
                icon = Icons.Default.Notifications,
                title = "Notificaciones",
                subtitle = if (state.isNotificationAccessGranted) {
                    "Acceso activo • Ajustes de Android y verificación"
                } else {
                    "Permiso pendiente • Toca para activar en Android"
                },
                onClick = { onOpenSubPage(SettingsSubPage.NOTIFICATIONS) }
            )
        }

        // 5. Privacidad, tasas y tema
        item(key = "menu_privacy_theme") {
            SettingsMenuRowCard(
                icon = Icons.Default.Palette,
                title = "Privacidad, tasas y tema",
                subtitle = "Tema: $themeLabel • ${if (state.offlineFxOnly) "Modo sin conexión" else "Tasas automáticas"}",
                onClick = { onOpenSubPage(SettingsSubPage.PRIVACY_THEME) }
            )
        }

        // 6. Respaldo local
        item(key = "menu_backup") {
            SettingsMenuRowCard(
                icon = Icons.Default.Backup,
                title = "Respaldo local",
                subtitle = "Exportar CSV, Backup JSON completo o restaurar",
                onClick = { onOpenSubPage(SettingsSubPage.BACKUP) }
            )
        }

        // 7. Lectura automática (revisión, pruebas y registro local)
        item(key = "menu_nlp") {
            SettingsMenuRowCard(
                icon = Icons.Default.AutoAwesome,
                title = "Lectura automática",
                subtitle = if (pendingCount > 0) {
                    "$pendingCount por revisar • Probar mensajes y registro local"
                } else {
                    "Revisión de mensajes, pruebas y registro local"
                },
                onClick = { onOpenSubPage(SettingsSubPage.NLP) }
            )
        }
    }
}

@Composable
private fun NotificationsPermissionSubScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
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
        item(key = "notif_perm_header") {
            SubScreenHeader(title = "Notificaciones", onBack = onBack)
        }

        item(key = "notif_perm_card") {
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
                    Text(
                        text = if (state.isNotificationAccessGranted) {
                            "Wallet tiene permiso para leer las notificaciones de las aplicaciones que hayas activado."
                        } else {
                            "Habilita Wallet en Acceso a notificaciones (en Android 13+, activa primero 'Permitir ajustes restringidos' en Información de la App)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
        shape = WalletCardShape,
        colors = walletCardColors(),
        border = walletCardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(WalletCardShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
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
                WalletSearchPillBar(
                    query = appQuery,
                    onQueryChange = { appQuery = it },
                    placeholder = "Buscar aplicación..."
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
                Card(
                    shape = WalletCardShape,
                    colors = walletCardColors(),
                    border = walletCardBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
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
                    shape = WalletCardShape,
                    colors = walletCardColors(),
                    border = walletCardBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(WalletCardShape)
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
            Card(
                shape = WalletCardShape,
                colors = walletCardColors(),
                border = walletCardBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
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
            Card(
                shape = WalletCardShape,
                colors = walletCardColors(),
                border = walletCardBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Guarda una copia portátil de tus cuentas, subcuentas, aportes automáticos, movimientos y aprendizaje de lectura automática, o exporta tus movimientos a Excel/Sheets.",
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
            Card(
                shape = WalletCardShape,
                colors = walletCardColors(),
                border = walletCardBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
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
            Card(
                shape = WalletCardShape,
                colors = walletCardColors(),
                border = walletCardBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(WalletCardShape)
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
                shape = WalletCardShape,
                colors = walletCardColors(),
                border = walletCardBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(WalletCardShape)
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


@Composable
private fun CategoriesSubScreen(
    state: WalletUiState,
    contentPadding: PaddingValues,
    onAction: (WalletAction) -> Unit,
    onBack: () -> Unit
) {
    var selectedType by rememberSaveable { mutableStateOf(CategoryType.EXPENSE) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Category?>(null) }
    var isDraggingCategory by remember { mutableStateOf(false) }

    val filteredCategories = remember(state.categories, selectedType) {
        state.categories.filter { it.type == selectedType }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !isDraggingCategory,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "cat_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Text(
                        text = "Categorías",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nueva")
                }
            }
        }

        item(key = "cat_type_selector") {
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
                    listOf(
                        CategoryType.EXPENSE to "Gastos",
                        CategoryType.INCOME to "Ingresos"
                    ).forEach { (t, lbl) ->
                        val selected = selectedType == t
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedType = t }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "cat_reorder_hint") {
            Text(
                text = "Mantén presionada una categoría para moverla • La primera será tu opción predeterminada",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item(key = "cat_reorderable_list") {
            AnimatedContent(
                targetState = selectedType,
                transitionSpec = {
                    val forward = targetState == CategoryType.INCOME
                    (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (forward) it / 6 else -it / 6 } +
                        fadeIn(tween(180)))
                        .togetherWith(
                            slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) { if (forward) -it / 8 else it / 8 } +
                                fadeOut(tween(140))
                        )
                },
                label = "category_type_transition"
            ) { activeType ->
                val activeList = remember(state.categories, activeType) {
                    state.categories.filter { it.type == activeType }
                }
                ReorderableColumn(
                    items = activeList,
                    key = { it.id },
                    spacing = 10.dp,
                    dragHandleWidth = 48.dp,
                    onDraggingStateChange = { isDraggingCategory = it },
                    onReorder = { reorderedActive ->
                        val otherIds = state.categories
                            .filter { it.type != activeType }
                            .map { it.id }
                        onAction(
                            WalletAction.ReorderCategories(
                                reorderedActive.map { it.id } + otherIds
                            )
                        )
                    }
                ) { cat, isDragging, _, _ ->
                    val isProtected = cat.id == DefaultCatalog.CAT_OTHER_EXPENSE ||
                        cat.id == DefaultCatalog.CAT_OTHER_INCOME
                    Card(
                        shape = WalletCardShape,
                        colors = walletCardColors(
                            if (isDragging) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = if (isDragging) null else walletCardBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isDragging) {
                                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, WalletCardShape)
                                } else {
                                    Modifier
                                }
                            )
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (activeList.size > 1) {
                                    Icon(
                                        imageVector = Icons.Default.DragIndicator,
                                        contentDescription = "Mantén presionado para mover",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex).copy(alpha = 0.20f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(cat.colorHex))
                                    )
                                }
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (!isProtected) {
                                IconButton(
                                    onClick = { deleteTarget = cat },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Eliminar categoría",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCategoryDialog(
            initialType = selectedType,
            allowTypeChange = true,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, type, colorHex ->
                onAction(WalletAction.CreateCategory(name = name, type = type, colorHex = colorHex))
                selectedType = type
                showCreateDialog = false
            }
        )
    }

    deleteTarget?.let { cat ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Eliminar '${cat.name}'") },
            text = {
                Text("Los movimientos que tengan esta categoría pasarán automáticamente a 'Otros'.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAction(WalletAction.DeleteCategory(cat.id, cat.name))
                        deleteTarget = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateCategoryDialog(
    initialType: CategoryType,
    allowTypeChange: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: CategoryType, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember(initialType) { mutableStateOf(initialType) }
    var selectedColor by remember { mutableStateOf(CATEGORY_COLOR_SWATCHES.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva categoría") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. Mascotas, Gimnasio)") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (allowTypeChange) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == CategoryType.EXPENSE,
                            onClick = { type = CategoryType.EXPENSE },
                            label = { Text("Gasto") }
                        )
                        FilterChip(
                            selected = type == CategoryType.INCOME,
                            onClick = { type = CategoryType.INCOME },
                            label = { Text("Ingreso") }
                        )
                    }
                }
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CATEGORY_COLOR_SWATCHES.forEach { hex ->
                        val isChosen = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (isChosen) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim(), type, selectedColor) }
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

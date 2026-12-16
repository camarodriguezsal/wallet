package com.camilo.wallet.presentation.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.camilo.wallet.designsystem.theme.CustomWalletTheme
import com.camilo.wallet.domain.repository.AppThemePreference
import com.camilo.wallet.presentation.WalletAction
import com.camilo.wallet.presentation.WalletUiEffect
import com.camilo.wallet.presentation.WalletViewModel
import org.koin.androidx.compose.koinViewModel

private enum class MainTab(val title: String, val icon: ImageVector) {
    DASHBOARD("Inicio", Icons.Default.Dashboard),
    ACCOUNTS("Cuentas", Icons.Default.AccountBalanceWallet),
    TRANSACTIONS("Historial", Icons.AutoMirrored.Filled.ReceiptLong),
    SETTINGS("Ajustes", Icons.Default.Settings)
}

@Composable
fun WalletAppRoot(
    viewModel: WalletViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
    var tabBackStack by rememberSaveable { mutableStateOf(listOf<String>()) }
    var focusedAccountGroupKey by rememberSaveable { mutableStateOf<String?>(null) }
    var focusedAccountFromDashboard by rememberSaveable { mutableStateOf(false) }
    var openNlpInSettings by rememberSaveable { mutableStateOf(false) }
    var openAddBankInAccounts by rememberSaveable { mutableStateOf(false) }
    var showAddTxDialog by rememberSaveable { mutableStateOf(false) }
    var showCreateAutoContribFromHome by rememberSaveable { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<com.camilo.wallet.domain.model.LedgerTransaction?>(null) }
    var pendingFileExport by remember { mutableStateOf<WalletUiEffect.RequestSaveFile?>(null) }

    val navigateToTab: (MainTab) -> Unit = { target ->
        if (target == MainTab.ACCOUNTS) {
            focusedAccountGroupKey = null
            focusedAccountFromDashboard = false
        }
        if (target == MainTab.SETTINGS) {
            openNlpInSettings = false
        }
        if (target != currentTab) {
            tabBackStack = if (target == MainTab.DASHBOARD) {
                emptyList()
            } else {
                (tabBackStack.filterNot { it == target.name } + currentTab.name).takeLast(6)
            }
            currentTab = target
        }
    }

    val navigateToNlpFromDashboard: () -> Unit = {
        openNlpInSettings = true
        if (currentTab != MainTab.SETTINGS) {
            tabBackStack = (tabBackStack.filterNot { it == MainTab.SETTINGS.name } + currentTab.name).takeLast(6)
            currentTab = MainTab.SETTINGS
        }
    }

    val navigateToAccountGroupFromDashboard: (String) -> Unit = { groupKey ->
        focusedAccountGroupKey = groupKey
        focusedAccountFromDashboard = true
        if (currentTab != MainTab.ACCOUNTS) {
            tabBackStack = (tabBackStack.filterNot { it == MainTab.ACCOUNTS.name } + currentTab.name).takeLast(6)
            currentTab = MainTab.ACCOUNTS
        }
    }

    // Back gesture returns to the previous screen (e.g. Lulo Bank -> Inicio or all accounts) instead of exiting!
    BackHandler(
        enabled = currentTab != MainTab.DASHBOARD || tabBackStack.isNotEmpty() || focusedAccountGroupKey != null
    ) {
        if (currentTab == MainTab.ACCOUNTS && focusedAccountGroupKey != null) {
            val cameFromDashboard = focusedAccountFromDashboard
            focusedAccountGroupKey = null
            focusedAccountFromDashboard = false
            if (cameFromDashboard) {
                val previousName = tabBackStack.lastOrNull()
                if (previousName != null) {
                    tabBackStack = tabBackStack.dropLast(1)
                    currentTab = runCatching { MainTab.valueOf(previousName) }.getOrDefault(MainTab.DASHBOARD)
                } else {
                    currentTab = MainTab.DASHBOARD
                }
            }
            return@BackHandler
        }
        val previousName = tabBackStack.lastOrNull()
        if (previousName != null) {
            tabBackStack = tabBackStack.dropLast(1)
            currentTab = runCatching { MainTab.valueOf(previousName) }.getOrDefault(MainTab.DASHBOARD)
        } else {
            currentTab = MainTab.DASHBOARD
        }
    }

    // Refresh NotificationListener permission when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAction(WalletAction.RefreshEnvironment)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val payload = pendingFileExport
        pendingFileExport = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(payload.content)
                }
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                viewModel.onAction(WalletAction.ImportJsonBackup(content))
            }
        }
    }

    LaunchedEffect(Unit) {
        var activeSnackbarJob: Job? = null
        viewModel.effects.collect { effect ->
            when (effect) {
                is WalletUiEffect.ShowSnackbar -> {
                    activeSnackbarJob?.cancel()
                    snackbarHostState.currentSnackbarData?.dismiss()
                    activeSnackbarJob = launch {
                        val showJob = launch {
                            snackbarHostState.showSnackbar(
                                message = effect.message,
                                duration = SnackbarDuration.Indefinite
                            )
                        }
                        delay(1800L)
                        snackbarHostState.currentSnackbarData?.dismiss()
                        showJob.cancel()
                    }
                }
                is WalletUiEffect.RequestSaveFile -> {
                    pendingFileExport = effect
                    createDocumentLauncher.launch(effect.suggestedFileName)
                }
            }
        }
    }

    val isDark = when (state.themePreference) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }

    val openNotificationSettings = {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
        Unit
    }

    CustomWalletTheme(darkTheme = isDark) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                ) { data ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            },
            floatingActionButton = {
                val showFab = currentTab == MainTab.DASHBOARD ||
                    currentTab == MainTab.TRANSACTIONS ||
                    (currentTab == MainTab.ACCOUNTS && focusedAccountGroupKey != null)
                if (showFab) {
                    FloatingActionButton(
                        onClick = {
                            editingTransaction = null
                            showAddTxDialog = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Registrar movimiento")
                    }
                }
            },
            bottomBar = {
                Column {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(tab.icon, contentDescription = tab.title)
                                },
                                label = {
                                    Text(
                                        text = tab.title,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            // Pass innerPadding directly to screen lists and consumeWindowInsets per edge-to-edge skill
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.consumeWindowInsets(innerPadding)
            ) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.985f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
                            .togetherWith(fadeOut(tween(140, easing = FastOutSlowInEasing)))
                    },
                    label = "main_tab_transition"
                ) { tab ->
                    when (tab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            contentPadding = innerPadding,
                            onAction = viewModel::onAction,
                            onNavigateToInbox = navigateToNlpFromDashboard,
                            onNavigateToAccounts = { navigateToTab(MainTab.ACCOUNTS) },
                            onOpenAutoContributions = { showCreateAutoContribFromHome = true },
                            onNavigateToAccountGroup = navigateToAccountGroupFromDashboard,
                            onNavigateToTransactions = { navigateToTab(MainTab.TRANSACTIONS) },
                            onOpenAddBank = {
                                openAddBankInAccounts = true
                                navigateToTab(MainTab.ACCOUNTS)
                            },
                            onEditTransaction = { tx ->
                                editingTransaction = tx
                                showAddTxDialog = true
                            },
                            onOpenNotificationAccessSettings = openNotificationSettings
                        )

                        MainTab.ACCOUNTS -> AccountsScreen(
                            state = state,
                            contentPadding = innerPadding,
                            focusedGroupKey = focusedAccountGroupKey,
                            openAddBankDirectly = openAddBankInAccounts,
                            onConsumeOpenAddBank = { openAddBankInAccounts = false },
                            onSelectFocusedGroup = { groupKey ->
                                focusedAccountGroupKey = groupKey
                                focusedAccountFromDashboard = false
                            },
                            onEditTransaction = { tx ->
                                editingTransaction = tx
                                showAddTxDialog = true
                            },
                            onAction = viewModel::onAction
                        )

                        MainTab.TRANSACTIONS -> TransactionsScreen(
                            state = state,
                            contentPadding = innerPadding,
                            onEditTransaction = { tx ->
                                editingTransaction = tx
                                showAddTxDialog = true
                            },
                            onAction = viewModel::onAction
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            state = state,
                            contentPadding = innerPadding,
                            openNlpDirectly = openNlpInSettings,
                            onConsumeOpenNlpDirectly = { openNlpInSettings = false },
                            onAction = viewModel::onAction,
                            onOpenNotificationAccessSettings = openNotificationSettings,
                            onRequestImportJsonFile = {
                                openDocumentLauncher.launch(arrayOf("application/json", "text/*"))
                            }
                        )
                    }
                }
            }

            if (showCreateAutoContribFromHome) {
                CreateAutoContributionDialog(
                    accounts = state.accounts,
                    categories = state.categories,
                    preselectedTargetAccountId = null,
                    onDismiss = { showCreateAutoContribFromHome = false },
                    onAction = viewModel::onAction
                )
            }

            if (showAddTxDialog) {
                val focusedPrimaryAccountId = if (currentTab == MainTab.ACCOUNTS && focusedAccountGroupKey != null) {
                    state.dashboard?.institutionGroups
                        ?.firstOrNull { it.groupKey == focusedAccountGroupKey }
                        ?.globalAccount?.account?.id
                } else {
                    null
                }
                AddMultiCurrencyTransactionDialog(
                    state = state,
                    editingTransaction = editingTransaction,
                    preselectedAccountId = focusedPrimaryAccountId,
                    onDismiss = {
                        showAddTxDialog = false
                        editingTransaction = null
                    },
                    onAction = viewModel::onAction
                )
            }
        }
    }
}

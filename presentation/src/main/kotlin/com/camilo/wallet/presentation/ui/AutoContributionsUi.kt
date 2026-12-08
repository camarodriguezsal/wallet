package com.camilo.wallet.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.camilo.wallet.domain.model.AutoContributionFundingMode
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.AutoContributionTriggerType
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.ContributionFrequency
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.presentation.WalletAction

@Composable
fun AutoContributionRuleCard(
    rule: AutoContributionRule,
    accountsById: Map<String, Account>,
    onAction: (WalletAction) -> Unit
) {
    val targetAccount = accountsById[rule.targetAccountId]
    val sourceAccount = rule.sourceAccountId?.let { accountsById[it] }
    val targetCurrency = targetAccount?.currency ?: rule.fixedMoney.currency
    val goalMoney = rule.targetGoalMoney

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        Icons.Default.Autorenew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val routeDesc = if (rule.fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER) {
                            "${sourceAccount?.name ?: "Cuenta origen"} → ${targetAccount?.name ?: "Cuenta destino"}"
                        } else {
                            "Ingreso directo → ${targetAccount?.name ?: "Cuenta destino"}"
                        }
                        Text(
                            text = routeDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = { enabled ->
                        onAction(WalletAction.ToggleAutoContributionRule(rule, enabled))
                    }
                )
            }

            val triggerSummary = when (rule.triggerType) {
                AutoContributionTriggerType.SCHEDULED_CALENDAR -> {
                    val freqText = when (rule.frequency) {
                        ContributionFrequency.BIWEEKLY_15_AND_END -> "Quincenal (15 y fin de mes)"
                        ContributionFrequency.MONTHLY_ON_DAY -> "Mensual (día ${rule.dayOfMonth})"
                        ContributionFrequency.WEEKLY -> "Semanal"
                        ContributionFrequency.DAILY -> "Diario"
                        ContributionFrequency.CUSTOM_DAYS -> "Cada ${rule.customIntervalDays} días"
                    }
                    "$freqText • ${rule.fixedMoney.format(true)} • Próximo: ${rule.nextExecutionDateIso}"
                }
                AutoContributionTriggerType.ON_INCOME_RECEIVED -> {
                    val calcText = if (rule.calculationMode == IncomeAmountCalculationMode.PERCENTAGE) {
                        "${rule.percentageValue}% de cada ingreso recibido"
                    } else {
                        "${rule.fixedMoney.format(true)} al recibir ingreso"
                    }
                    val filterAcct = rule.incomeTriggerAccountId?.let { accountsById[it]?.name } ?: "cualquier cuenta"
                    "$calcText (en $filterAcct)"
                }
            }

            Text(
                text = triggerSummary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // Optional Goal Progress Bar
            if (goalMoney != null && goalMoney.amountMinor > 0L) {
                val contributedMoney = Money(rule.totalContributedInTargetMinor, targetCurrency)
                val progress = if (goalMoney.currency == targetCurrency) {
                    (rule.totalContributedInTargetMinor.toFloat() / goalMoney.amountMinor.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Acumulado: ${contributedMoney.format(true)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "Meta: ${goalMoney.format(true)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (goalMoney.currency == targetCurrency) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else if (rule.totalContributedInTargetMinor > 0L) {
                Text(
                    text = "Total aportado por esta regla: ${Money(rule.totalContributedInTargetMinor, targetCurrency).format(true)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val canRunNow = rule.fixedMoney.amountMinor > 0L
                if (canRunNow) {
                    TextButton(onClick = { onAction(WalletAction.RunAutoContributionNow(rule.id)) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Aportar hoy")
                    }
                } else {
                    Spacer(Modifier.width(4.dp))
                }

                Text(
                    text = "Eliminar regla",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.clickable {
                        onAction(WalletAction.DeleteAutoContributionRule(rule.id))
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAutoContributionDialog(
    accounts: List<Account>,
    categories: List<Category>,
    preselectedTargetAccountId: String?,
    onDismiss: () -> Unit,
    onAction: (WalletAction) -> Unit
) {
    if (accounts.isEmpty()) {
        onDismiss()
        return
    }

    val initialTarget = accounts.firstOrNull { it.id == preselectedTargetAccountId }
        ?: accounts.lastOrNull()
        ?: accounts.first()

    var name by remember { mutableStateOf("Ahorro Automático ${initialTarget.name}") }
    var targetAccount by remember { mutableStateOf(initialTarget) }
    var targetMenuOpen by remember { mutableStateOf(false) }

    var fundingMode by remember {
        mutableStateOf(
            if (accounts.size >= 2) AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER
            else AutoContributionFundingMode.EXTERNAL_INCOME
        )
    }
    var sourceAccount by remember(targetAccount.id) {
        mutableStateOf(accounts.firstOrNull { it.id != targetAccount.id } ?: accounts.first())
    }
    var sourceMenuOpen by remember { mutableStateOf(false) }

    val incomeCategories = remember(categories) {
        categories.filter { it.type == CategoryType.INCOME }
    }
    var selectedIncomeCategory by remember { mutableStateOf(incomeCategories.firstOrNull()) }
    var incomeCatMenuOpen by remember { mutableStateOf(false) }

    var triggerType by remember { mutableStateOf(AutoContributionTriggerType.SCHEDULED_CALENDAR) }
    var frequency by remember { mutableStateOf(ContributionFrequency.BIWEEKLY_15_AND_END) }
    var freqMenuOpen by remember { mutableStateOf(false) }

    var dayOfMonthText by remember { mutableStateOf("15") }
    var customDaysText by remember { mutableStateOf("15") }
    var executeFirstToday by remember { mutableStateOf(false) }

    var calculationMode by remember { mutableStateOf(IncomeAmountCalculationMode.PERCENTAGE) }
    var percentageText by remember { mutableStateOf("10") }
    var triggerFilterAccount by remember { mutableStateOf<Account?>(null) } // null = any account
    var triggerAcctMenuOpen by remember { mutableStateOf(false) }

    var amountCurrency by remember(targetAccount.currency) { mutableStateOf(targetAccount.currency) }
    var currencyMenuOpen by remember { mutableStateOf(false) }
    var fixedAmountText by remember { mutableStateOf("") }
    var goalAmountText by remember { mutableStateOf("") }

    val fixedMajor = fixedAmountText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val pctVal = percentageText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val isValid = name.isNotBlank() &&
        (fundingMode == AutoContributionFundingMode.EXTERNAL_INCOME || sourceAccount.id != targetAccount.id) &&
        when (triggerType) {
            AutoContributionTriggerType.SCHEDULED_CALENDAR -> fixedMajor > 0.0
            AutoContributionTriggerType.ON_INCOME_RECEIVED -> {
                if (calculationMode == IncomeAmountCalculationMode.PERCENTAGE) pctVal in 0.1..100.0
                else fixedMajor > 0.0
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo Aporte Automático") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la regla") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // 1. Target Account receiving contributions
                Column {
                    OutlinedButton(onClick = { targetMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Cuenta destino: ${targetAccount.name} (${targetAccount.currency.name})")
                    }
                    DropdownMenu(expanded = targetMenuOpen, onDismissRequest = { targetMenuOpen = false }) {
                        accounts.forEach { acct ->
                            DropdownMenuItem(
                                text = { Text("${acct.name} (${acct.currency.name})") },
                                onClick = {
                                    targetAccount = acct
                                    if (sourceAccount.id == acct.id) {
                                        accounts.firstOrNull { it.id != acct.id }?.let { sourceAccount = it }
                                    }
                                    targetMenuOpen = false
                                }
                            )
                        }
                    }
                }

                // 2. Funding Mode: Transfer from own account vs External direct income
                Text("¿De dónde proviene el aporte?", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER,
                        onClick = { fundingMode = AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER },
                        label = { Text("Desde otra cuenta mía") }
                    )
                    FilterChip(
                        selected = fundingMode == AutoContributionFundingMode.EXTERNAL_INCOME,
                        onClick = { fundingMode = AutoContributionFundingMode.EXTERNAL_INCOME },
                        label = { Text("Ingreso externo directo") }
                    )
                }

                if (fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER) {
                    Column {
                        OutlinedButton(onClick = { sourceMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Sacar de: ${sourceAccount.name} (${sourceAccount.currency.name})")
                        }
                        DropdownMenu(expanded = sourceMenuOpen, onDismissRequest = { sourceMenuOpen = false }) {
                            accounts.filter { it.id != targetAccount.id }.forEach { acct ->
                                DropdownMenuItem(
                                    text = { Text("${acct.name} (${acct.currency.name})") },
                                    onClick = { sourceAccount = acct; sourceMenuOpen = false }
                                )
                            }
                        }
                    }
                } else {
                    Column {
                        OutlinedButton(onClick = { incomeCatMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Categoría ingreso: ${selectedIncomeCategory?.name ?: "Nómina"}")
                        }
                        DropdownMenu(expanded = incomeCatMenuOpen, onDismissRequest = { incomeCatMenuOpen = false }) {
                            incomeCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = { selectedIncomeCategory = cat; incomeCatMenuOpen = false }
                                )
                            }
                        }
                    }
                }

                // 3. Trigger Type: Calendar vs On Income Received
                Text("¿Cuándo disparar el aporte?", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR,
                        onClick = { triggerType = AutoContributionTriggerType.SCHEDULED_CALENDAR },
                        label = { Text("Por calendario") }
                    )
                    FilterChip(
                        selected = triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED,
                        onClick = { triggerType = AutoContributionTriggerType.ON_INCOME_RECEIVED },
                        label = { Text("Al recibir ingreso") }
                    )
                }

                if (triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR) {
                    Column {
                        OutlinedButton(onClick = { freqMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Frecuencia: ${frequency.displayNameEs}")
                        }
                        DropdownMenu(expanded = freqMenuOpen, onDismissRequest = { freqMenuOpen = false }) {
                            ContributionFrequency.entries.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.displayNameEs) },
                                    onClick = { frequency = f; freqMenuOpen = false }
                                )
                            }
                        }
                    }

                    if (frequency == ContributionFrequency.MONTHLY_ON_DAY) {
                        OutlinedTextField(
                            value = dayOfMonthText,
                            onValueChange = { dayOfMonthText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Día del mes (1 al 31)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (frequency == ContributionFrequency.CUSTOM_DAYS) {
                        OutlinedTextField(
                            value = customDaysText,
                            onValueChange = { customDaysText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Repetir cada N días") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fixedAmountText,
                            onValueChange = { fixedAmountText = it },
                            label = { Text("Monto del aporte") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { currencyMenuOpen = true },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Text(amountCurrency.name)
                            }
                            DropdownMenu(expanded = currencyMenuOpen, onDismissRequest = { currencyMenuOpen = false }) {
                                CurrencyCode.entries.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c.name) },
                                        onClick = { amountCurrency = c; currencyMenuOpen = false }
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = executeFirstToday, onCheckedChange = { executeFirstToday = it })
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Aplicar primer aporte hoy mismo",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    // ON_INCOME_RECEIVED
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = calculationMode == IncomeAmountCalculationMode.PERCENTAGE,
                            onClick = { calculationMode = IncomeAmountCalculationMode.PERCENTAGE },
                            label = { Text("% del ingreso") }
                        )
                        FilterChip(
                            selected = calculationMode == IncomeAmountCalculationMode.FIXED_AMOUNT,
                            onClick = { calculationMode = IncomeAmountCalculationMode.FIXED_AMOUNT },
                            label = { Text("Monto fijo") }
                        )
                    }

                    if (calculationMode == IncomeAmountCalculationMode.PERCENTAGE) {
                        OutlinedTextField(
                            value = percentageText,
                            onValueChange = { percentageText = it },
                            label = { Text("Porcentaje a apartar (ej. 10 para 10%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = fixedAmountText,
                                onValueChange = { fixedAmountText = it },
                                label = { Text("Monto fijo") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { currencyMenuOpen = true },
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                ) {
                                    Text(amountCurrency.name)
                                }
                                DropdownMenu(expanded = currencyMenuOpen, onDismissRequest = { currencyMenuOpen = false }) {
                                    CurrencyCode.entries.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text(c.name) },
                                            onClick = { amountCurrency = c; currencyMenuOpen = false }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column {
                        OutlinedButton(onClick = { triggerAcctMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Vigilar ingresos en: ${triggerFilterAccount?.name ?: "Cualquier cuenta"}")
                        }
                        DropdownMenu(expanded = triggerAcctMenuOpen, onDismissRequest = { triggerAcctMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Cualquier cuenta") },
                                onClick = { triggerFilterAccount = null; triggerAcctMenuOpen = false }
                            )
                            accounts.filter { it.id != targetAccount.id }.forEach { acct ->
                                DropdownMenuItem(
                                    text = { Text(acct.name) },
                                    onClick = { triggerFilterAccount = acct; triggerAcctMenuOpen = false }
                                )
                            }
                        }
                    }
                }

                // 4. Optional Savings Goal Target
                OutlinedTextField(
                    value = goalAmountText,
                    onValueChange = { goalAmountText = it },
                    label = { Text("Meta de ahorro opcional (${targetAccount.currency.name})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    val fixedMoney = if (fixedMajor > 0.0) {
                        Money.fromMajor(fixedMajor, amountCurrency)
                    } else {
                        Money.zero(amountCurrency)
                    }
                    val goalMajor = goalAmountText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val goalMoney = if (goalMajor > 0.0) {
                        Money.fromMajor(goalMajor, targetAccount.currency)
                    } else {
                        null
                    }
                    onAction(
                        WalletAction.CreateAutoContributionRule(
                            name = name,
                            targetAccountId = targetAccount.id,
                            fundingMode = fundingMode,
                            sourceAccountId = if (fundingMode == AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER) sourceAccount.id else null,
                            incomeCategoryId = if (fundingMode == AutoContributionFundingMode.EXTERNAL_INCOME) selectedIncomeCategory?.id else null,
                            triggerType = triggerType,
                            frequency = frequency,
                            dayOfMonth = dayOfMonthText.toIntOrNull() ?: 15,
                            customIntervalDays = customDaysText.toIntOrNull() ?: 15,
                            fixedMoney = fixedMoney,
                            executeFirstTodayIfCalendar = executeFirstToday,
                            incomeTriggerAccountId = triggerFilterAccount?.id,
                            incomeTriggerCategoryId = null,
                            calculationMode = calculationMode,
                            percentageValue = pctVal.takeIf { it > 0.0 } ?: 10.0,
                            targetGoalMoney = goalMoney
                        )
                    )
                    onDismiss()
                }
            ) { Text("Activar Regla") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

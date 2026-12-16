package com.camilo.wallet.presentation.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.camilo.wallet.domain.model.Account
import com.camilo.wallet.domain.model.AutoContributionFundingMode
import com.camilo.wallet.domain.model.AutoContributionRule
import com.camilo.wallet.domain.model.AutoContributionTriggerType
import com.camilo.wallet.domain.model.Category
import com.camilo.wallet.domain.model.CategoryType
import com.camilo.wallet.domain.model.ContributionFrequency
import com.camilo.wallet.domain.model.IncomeAmountCalculationMode
import com.camilo.wallet.presentation.WalletAction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val WEEKDAY_SHORT_LABELS = listOf(
    1 to "L",
    2 to "M",
    3 to "M",
    4 to "J",
    5 to "V",
    6 to "S",
    7 to "D"
)

private fun weekdayNameEs(dayOfWeek: Int): String = when (dayOfWeek.coerceIn(1, 7)) {
    1 -> "lunes"
    2 -> "martes"
    3 -> "miércoles"
    4 -> "jueves"
    5 -> "viernes"
    6 -> "sábado"
    else -> "domingo"
}

private enum class CustomIntervalStartMode {
    TODAY,
    IN_N_DAYS,
    SPECIFIC_DATE
}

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
                        ContributionFrequency.WEEKLY -> "Semanal (cada ${weekdayNameEs(rule.dayOfWeek)})"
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    var targetAccount by remember { mutableStateOf(initialTarget) }
    var targetMenuOpen by remember { mutableStateOf(false) }

    // Default to Direct Income (no source account required!), user can toggle to "Desde otra cuenta" in 1 tap
    var useOwnSourceAccount by remember { mutableStateOf(false) }
    var sourceAccount by remember {
        mutableStateOf<Account?>(null)
    }
    var sourceMenuOpen by remember { mutableStateOf(false) }

    val incomeCategories = remember(categories) {
        categories.filter { it.type == CategoryType.INCOME }
    }
    val defaultIncomeCategory = incomeCategories.firstOrNull()

    val today = remember { LocalDate.now() }
    var triggerType by remember { mutableStateOf(AutoContributionTriggerType.SCHEDULED_CALENDAR) }
    var frequency by remember { mutableStateOf(ContributionFrequency.BIWEEKLY_15_AND_END) }
    var dayOfMonthText by remember { mutableStateOf("15") }
    var selectedDayOfWeek by remember { mutableStateOf(today.dayOfWeek.value) }
    var customDaysText by remember { mutableStateOf("15") }
    var customStartMode by remember { mutableStateOf(CustomIntervalStartMode.TODAY) }
    var customStartDate by remember { mutableStateOf(today) }
    var showCustomStartDatePicker by remember { mutableStateOf(false) }
    var executeFirstToday by remember { mutableStateOf(false) }

    var calculationMode by remember { mutableStateOf(IncomeAmountCalculationMode.PERCENTAGE) }
    var percentageText by remember { mutableStateOf("10") }

    var amountCurrency by remember(targetAccount.currency) { mutableStateOf(targetAccount.currency) }
    var currencyMenuOpen by remember { mutableStateOf(false) }
    var fixedAmountRaw by remember { mutableStateOf("") }
    var goalAmountRaw by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var showAdvancedOptions by remember { mutableStateOf(false) }

    val fixedMajor = CurrencyInputFormatter.parseRawToMajor(fixedAmountRaw)
    val pctVal = percentageText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val fundingMode = if (sourceAccount != null) {
        AutoContributionFundingMode.OWN_ACCOUNT_TRANSFER
    } else {
        AutoContributionFundingMode.EXTERNAL_INCOME
    }

    val autoGeneratedName = remember(triggerType, frequency, calculationMode, pctVal, targetAccount.name) {
        when (triggerType) {
            AutoContributionTriggerType.SCHEDULED_CALENDAR -> {
                val shortFreq = when (frequency) {
                    ContributionFrequency.BIWEEKLY_15_AND_END -> "Quincenal"
                    ContributionFrequency.MONTHLY_ON_DAY -> "Mensual"
                    ContributionFrequency.WEEKLY -> "Semanal"
                    ContributionFrequency.DAILY -> "Diario"
                    ContributionFrequency.CUSTOM_DAYS -> "Periódico"
                }
                "Aporte $shortFreq → ${targetAccount.name}"
            }
            AutoContributionTriggerType.ON_INCOME_RECEIVED -> {
                if (calculationMode == IncomeAmountCalculationMode.PERCENTAGE) {
                    val pctLabel = if (pctVal % 1.0 == 0.0) "${pctVal.toInt()}%" else "$pctVal%"
                    "Apartar $pctLabel → ${targetAccount.name}"
                } else {
                    "Aporte por ingreso → ${targetAccount.name}"
                }
            }
        }
    }

    val isValid = (fundingMode == AutoContributionFundingMode.EXTERNAL_INCOME || sourceAccount?.id != targetAccount.id) &&
        when (triggerType) {
            AutoContributionTriggerType.SCHEDULED_CALENDAR -> fixedMajor > 0.0
            AutoContributionTriggerType.ON_INCOME_RECEIVED -> {
                if (calculationMode == IncomeAmountCalculationMode.PERCENTAGE) pctVal in 0.1..100.0
                else fixedMajor > 0.0
            }
        }

    val effectiveCustomInterval = customDaysText.toIntOrNull()?.coerceAtLeast(1) ?: 15
    val effectiveCustomStartDate = when (customStartMode) {
        CustomIntervalStartMode.TODAY -> today
        CustomIntervalStartMode.IN_N_DAYS -> today.plusDays(effectiveCustomInterval.toLong())
        CustomIntervalStartMode.SPECIFIC_DATE -> customStartDate
    }

    val previewText = buildString {
        val formattedAmt = if (fixedMajor > 0.0) {
            Money.fromMajor(fixedMajor, amountCurrency).format(true)
        } else {
            "${amountCurrency.symbol} 0 ${amountCurrency.name}"
        }
        val fromPhrase = sourceAccount?.let { "desde ${it.name}" } ?: "como ingreso directo"
        if (triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR) {
            val freqPhrase = when (frequency) {
                ContributionFrequency.BIWEEKLY_15_AND_END -> "cada 15 y fin de mes"
                ContributionFrequency.MONTHLY_ON_DAY -> "el día ${dayOfMonthText.toIntOrNull()?.coerceIn(1, 31) ?: 15} de cada mes"
                ContributionFrequency.WEEKLY -> "cada ${weekdayNameEs(selectedDayOfWeek)}"
                ContributionFrequency.DAILY -> "todos los días"
                ContributionFrequency.CUSTOM_DAYS -> {
                    val startLabel = when (customStartMode) {
                        CustomIntervalStartMode.TODAY -> "empezando hoy"
                        CustomIntervalStartMode.IN_N_DAYS -> "empezando el $effectiveCustomStartDate"
                        CustomIntervalStartMode.SPECIFIC_DATE -> "empezando el $effectiveCustomStartDate"
                    }
                    "cada $effectiveCustomInterval días ($startLabel)"
                }
            }
            append("Se aportarán $formattedAmt $fromPhrase hacia ${targetAccount.name} $freqPhrase.")
        } else {
            val amountPhrase = if (calculationMode == IncomeAmountCalculationMode.PERCENTAGE) {
                val p = if (pctVal % 1.0 == 0.0) "${pctVal.toInt()}%" else "$pctVal%"
                "el $p"
            } else {
                formattedAmt
            }
            val watchPhrase = sourceAccount?.let { "en ${it.name}" } ?: "en cualquier cuenta"
            append("Cada vez que recibas un ingreso $watchPhrase, se apartará $amountPhrase hacia ${targetAccount.name}.")
        }
    }

    WalletModalSheet(
        onDismissRequest = onDismiss,
        headerContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = "Nuevo Aporte Automático",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Configura en 3 pasos cómo quieres ahorrar o apartar dinero.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // STEP 1: Visual 2-card mode selector
            Text(
                text = "1. ¿Cuándo quieres aportar?",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val isCalendar = triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR
                Surface(
                    color = if (isCalendar) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (isCalendar) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                            else Modifier
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { triggerType = AutoContributionTriggerType.SCHEDULED_CALENDAR }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = if (isCalendar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Por fecha",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Quincenal, mensual o cada N días",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val isOnIncome = triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED
                Surface(
                    color = if (isOnIncome) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (isOnIncome) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                            else Modifier
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { triggerType = AutoContributionTriggerType.ON_INCOME_RECEIVED }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Payments,
                            contentDescription = null,
                            tint = if (isOnIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Al recibir ingreso",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Aparta un % o monto al pagarte",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // STEP 2: Hero Amount / Percentage + Frequency
            Text(
                text = "2. ¿Cuánto y cada cuánto?",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = calculationMode == IncomeAmountCalculationMode.PERCENTAGE,
                                onClick = { calculationMode = IncomeAmountCalculationMode.PERCENTAGE },
                                label = { Text("Porcentaje (%)") }
                            )
                            FilterChip(
                                selected = calculationMode == IncomeAmountCalculationMode.FIXED_AMOUNT,
                                onClick = { calculationMode = IncomeAmountCalculationMode.FIXED_AMOUNT },
                                label = { Text("Monto fijo") }
                            )
                        }
                    }

                    if (triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED &&
                        calculationMode == IncomeAmountCalculationMode.PERCENTAGE
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("5", "10", "15", "20", "30").forEach { presetPct ->
                                FilterChip(
                                    selected = percentageText == presetPct,
                                    onClick = { percentageText = presetPct },
                                    label = { Text("$presetPct%") }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = percentageText,
                            onValueChange = { percentageText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                            label = { Text("Porcentaje a apartar (%)") },
                            suffix = { Text("%", fontWeight = FontWeight.Bold) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Monto del aporte",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { currencyMenuOpen = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${amountCurrency.symbol} ${amountCurrency.name}",
                                            style = MaterialTheme.typography.labelMedium,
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
                                    expanded = currencyMenuOpen,
                                    onDismissRequest = { currencyMenuOpen = false }
                                ) {
                                    CurrencyCode.entries.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text("${c.name} — ${c.displayNameEs}") },
                                            onClick = { amountCurrency = c; currencyMenuOpen = false }
                                        )
                                    }
                                }
                            }
                        }

                        FormattedCurrencyTextField(
                            rawValue = fixedAmountRaw,
                            onRawValueChange = { fixedAmountRaw = it },
                            currency = amountCurrency,
                            textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR) {
                        Text(
                            text = "Frecuencia",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                ContributionFrequency.BIWEEKLY_15_AND_END to "Quincenal (15 y fin)",
                                ContributionFrequency.MONTHLY_ON_DAY to "Mensual",
                                ContributionFrequency.WEEKLY to "Semanal",
                                ContributionFrequency.CUSTOM_DAYS to "Cada N días",
                                ContributionFrequency.DAILY to "Diario"
                            ).forEach { (freq, label) ->
                                FilterChip(
                                    selected = frequency == freq,
                                    onClick = { frequency = freq },
                                    label = { Text(label) }
                                )
                            }
                        }

                        if (frequency == ContributionFrequency.WEEKLY) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "¿Qué día de la semana? (${weekdayNameEs(selectedDayOfWeek).replaceFirstChar { it.uppercase() }})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    WEEKDAY_SHORT_LABELS.forEach { (dowValue, letter) ->
                                        val isChosen = selectedDayOfWeek == dowValue
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isChosen) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .clickable { selectedDayOfWeek = dowValue }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isChosen) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (frequency == ContributionFrequency.MONTHLY_ON_DAY) {
                            OutlinedTextField(
                                value = dayOfMonthText,
                                onValueChange = { dayOfMonthText = it.filter { ch -> ch.isDigit() }.take(2) },
                                label = { Text("¿Qué día del mes? (1 al 31)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (frequency == ContributionFrequency.CUSTOM_DAYS) {
                            OutlinedTextField(
                                value = customDaysText,
                                onValueChange = { customDaysText = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("Repetir cada cuántos días") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Empezar desde:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = customStartMode == CustomIntervalStartMode.TODAY,
                                        onClick = { customStartMode = CustomIntervalStartMode.TODAY },
                                        label = { Text("Hoy") }
                                    )
                                    FilterChip(
                                        selected = customStartMode == CustomIntervalStartMode.IN_N_DAYS,
                                        onClick = { customStartMode = CustomIntervalStartMode.IN_N_DAYS },
                                        label = { Text("En $effectiveCustomInterval días") }
                                    )
                                    FilterChip(
                                        selected = customStartMode == CustomIntervalStartMode.SPECIFIC_DATE,
                                        onClick = {
                                            customStartMode = CustomIntervalStartMode.SPECIFIC_DATE
                                            showCustomStartDatePicker = true
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.DateRange,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (customStartMode == CustomIntervalStartMode.SPECIFIC_DATE)
                                                    customStartDate.toString()
                                                else
                                                    "Elegir fecha"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // STEP 3: Destination Account + Direct Income vs Transfer Source Toggle
            Text(
                text = "3. ¿A qué cuenta entra y de dónde viene?",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            // Destination Account Dropdown (safe for ModalBottomSheet — no ExposedDropdownMenuBox!)
            SheetDropdownField(
                label = "Cuenta destino (donde entra el dinero)",
                valueText = "${targetAccount.name} (${targetAccount.currency.name})",
                expanded = targetMenuOpen,
                onExpandedChange = { targetMenuOpen = it },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color(targetAccount.colorHex))
                    )
                }
            ) {
                accounts.forEach { acct ->
                    DropdownMenuItem(
                        text = { Text("${acct.name} (${acct.currency.name})") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(acct.colorHex))
                            )
                        },
                        onClick = {
                            targetAccount = acct
                            if (useOwnSourceAccount && sourceAccount?.id == acct.id) {
                                sourceAccount = accounts.firstOrNull { it.id != acct.id }
                            }
                            targetMenuOpen = false
                        }
                    )
                }
            }

            // Clear 2-option segmented selector: "Ingreso directo" (no source account!) vs "Desde otra cuenta"
            val otherAccounts = remember(accounts, targetAccount.id) {
                accounts.filter { it.id != targetAccount.id }
            }
            if (otherAccounts.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            false to "Ingreso directo",
                            true to "Desde otra cuenta"
                        ).forEach { (fromOwn, lbl) ->
                            val selected = useOwnSourceAccount == fromOwn
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable {
                                        useOwnSourceAccount = fromOwn
                                        sourceAccount = if (fromOwn) {
                                            sourceAccount?.takeIf { it.id != targetAccount.id }
                                                ?: otherAccounts.firstOrNull()
                                        } else {
                                            null
                                        }
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !useOwnSourceAccount) {
                Text(
                    text = "Se sumará directamente como ingreso en ${targetAccount.name}, sin descontar de ninguna otra cuenta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = useOwnSourceAccount && otherAccounts.isNotEmpty()) {
                val sourceLabel = sourceAccount?.let { "${it.name} (${it.currency.name})" }
                    ?: otherAccounts.firstOrNull()?.let { "${it.name} (${it.currency.name})" }
                    ?: "Seleccionar cuenta"
                SheetDropdownField(
                    label = if (triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED)
                        "Cuenta origen / donde llega el ingreso"
                    else
                        "¿De dónde sale el dinero?",
                    valueText = sourceLabel,
                    expanded = sourceMenuOpen,
                    onExpandedChange = { sourceMenuOpen = it },
                    leadingContent = sourceAccount?.let { src ->
                        {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(Color(src.colorHex))
                            )
                        }
                    }
                ) {
                    otherAccounts.forEach { acct ->
                        DropdownMenuItem(
                            text = { Text("${acct.name} (${acct.currency.name})") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(acct.colorHex))
                                )
                            },
                            onClick = {
                                sourceAccount = acct
                                sourceMenuOpen = false
                            }
                        )
                    }
                }
            }

            // Collapsible Additional Options (Optional Custom Name, Goal, Run Today)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAdvancedOptions = !showAdvancedOptions }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Opciones adicionales (nombre, meta, aplicar hoy)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        if (showAdvancedOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = showAdvancedOptions) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Nombre personalizado (opcional)") },
                        placeholder = { Text(autoGeneratedName) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FormattedCurrencyTextField(
                        rawValue = goalAmountRaw,
                        onRawValueChange = { goalAmountRaw = it },
                        currency = targetAccount.currency,
                        label = "Meta de ahorro opcional (${targetAccount.currency.name})",
                        overwriteInitialOnFirstType = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (triggerType == AutoContributionTriggerType.SCHEDULED_CALENDAR &&
                        frequency != ContributionFrequency.CUSTOM_DAYS
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = executeFirstToday, onCheckedChange = { executeFirstToday = it })
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Hacer el primer aporte hoy mismo",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Live Human-Readable Summary Preview Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Action Buttons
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
                    enabled = isValid,
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val finalName = customName.trim().ifBlank { autoGeneratedName }
                        val fixedMoney = if (fixedMajor > 0.0) {
                            Money.fromMajor(fixedMajor, amountCurrency)
                        } else {
                            Money.zero(amountCurrency)
                        }
                        val goalMajor = CurrencyInputFormatter.parseRawToMajor(goalAmountRaw)
                        val goalMoney = if (goalMajor > 0.0) {
                            Money.fromMajor(goalMajor, targetAccount.currency)
                        } else {
                            null
                        }
                        onAction(
                            WalletAction.CreateAutoContributionRule(
                                name = finalName,
                                targetAccountId = targetAccount.id,
                                fundingMode = fundingMode,
                                sourceAccountId = sourceAccount?.id,
                                incomeCategoryId = if (fundingMode == AutoContributionFundingMode.EXTERNAL_INCOME) defaultIncomeCategory?.id else null,
                                triggerType = triggerType,
                                frequency = frequency,
                                dayOfMonth = dayOfMonthText.toIntOrNull()?.coerceIn(1, 31) ?: 15,
                                dayOfWeek = selectedDayOfWeek,
                                customIntervalDays = effectiveCustomInterval,
                                customStartDateIso = if (frequency == ContributionFrequency.CUSTOM_DAYS) {
                                    effectiveCustomStartDate.toString()
                                } else {
                                    null
                                },
                                fixedMoney = fixedMoney,
                                executeFirstTodayIfCalendar = if (frequency == ContributionFrequency.CUSTOM_DAYS) {
                                    customStartMode == CustomIntervalStartMode.TODAY
                                } else {
                                    executeFirstToday
                                },
                                incomeTriggerAccountId = if (triggerType == AutoContributionTriggerType.ON_INCOME_RECEIVED) sourceAccount?.id else null,
                                incomeTriggerCategoryId = null,
                                calculationMode = calculationMode,
                                percentageValue = pctVal.takeIf { it > 0.0 } ?: 10.0,
                                targetGoalMoney = goalMoney
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text("Crear aporte automático", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showCustomStartDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = customStartDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showCustomStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            customStartDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            customStartMode = CustomIntervalStartMode.SPECIFIC_DATE
                        }
                        showCustomStartDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomStartDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

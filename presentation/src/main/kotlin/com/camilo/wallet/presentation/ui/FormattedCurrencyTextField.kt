package com.camilo.wallet.presentation.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.camilo.wallet.core.money.CurrencyCode
import com.camilo.wallet.core.money.Money
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyInputFormatter {

    fun initialRawAmountFromMinor(amountMinor: Long, currency: CurrencyCode): String {
        if (amountMinor == 0L) return ""
        val major = Money(amountMinor, currency).toMajorDouble()
        val absMajor = abs(major)
        val whole = absMajor.roundToLong()
        return if (abs(absMajor - whole.toDouble()) < 0.0001) {
            if (amountMinor < 0L) "-$whole" else whole.toString()
        } else {
            val formatted = String.format(java.util.Locale.US, "%.2f", major)
            formatted.trimEnd('0').trimEnd('.')
        }
    }

    fun sanitizeRawMoneyInput(input: String, allowNegative: Boolean = false): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder()
        var hasDecimal = false
        var decimalsCount = 0

        for (i in input.indices) {
            val ch = input[i]
            when {
                ch == '-' && allowNegative && sb.isEmpty() -> sb.append('-')
                ch.isDigit() -> {
                    if (hasDecimal) {
                        if (decimalsCount < 2) {
                            sb.append(ch)
                            decimalsCount++
                        }
                    } else {
                        sb.append(ch)
                    }
                }
                ch == '.' && !hasDecimal -> {
                    if (sb.isEmpty() || sb.toString() == "-") {
                        sb.append('0')
                    }
                    sb.append('.')
                    hasDecimal = true
                }
            }
        }

        val raw = sb.toString()
        if (raw.isEmpty() || raw == "-") return raw

        val isNeg = raw.startsWith("-")
        val body = if (isNeg) raw.substring(1) else raw
        val dotIdx = body.indexOf('.')
        val intPart = if (dotIdx >= 0) body.substring(0, dotIdx) else body
        val decPart = if (dotIdx >= 0) body.substring(dotIdx) else ""

        val cleanedInt = intPart.trimStart('0').ifEmpty { if (decPart.isNotEmpty()) "0" else "" }
        if (cleanedInt.isEmpty() && decPart.isEmpty()) return ""
        return (if (isNeg) "-" else "") + cleanedInt + decPart
    }

    fun formatWithCommas(raw: String): String {
        if (raw.isEmpty() || raw == "-") return raw
        val isNeg = raw.startsWith("-")
        val body = if (isNeg) raw.substring(1) else raw
        val dotIdx = body.indexOf('.')
        val intPart = if (dotIdx >= 0) body.substring(0, dotIdx) else body
        val decPart = if (dotIdx >= 0) body.substring(dotIdx) else ""

        val groupedInt = buildString {
            val len = intPart.length
            for (i in intPart.indices) {
                append(intPart[i])
                val remaining = len - 1 - i
                if (remaining > 0 && remaining % 3 == 0) {
                    append(',')
                }
            }
        }
        return (if (isNeg) "-" else "") + groupedInt + decPart
    }

    /**
     * When [isFreshInitialValue] is true (e.g. an existing balance like "600000" when opening Edit):
     * - Typing a new digit immediately replaces "600000" with that new digit (e.g. "5") so the user
     *   can type "500" directly without backspacing the old value!
     * - Pressing Backspace clears the whole old value straight to "" (placeholder "0").
     */
    fun applyFirstKeystrokeOverwrite(
        previousRaw: String,
        incomingRaw: String,
        isFreshInitialValue: Boolean,
        allowNegative: Boolean = false
    ): Pair<String, Boolean> {
        if (!isFreshInitialValue) {
            return sanitizeRawMoneyInput(incomingRaw, allowNegative) to false
        }
        if (incomingRaw == previousRaw) {
            return previousRaw to true
        }
        if (previousRaw.isEmpty()) {
            return sanitizeRawMoneyInput(incomingRaw, allowNegative) to false
        }
        if (incomingRaw.length < previousRaw.length) {
            return "" to false
        }
        val newlyTyped = when {
            incomingRaw.startsWith(previousRaw) -> incomingRaw.removePrefix(previousRaw)
            incomingRaw.endsWith(previousRaw) -> incomingRaw.removeSuffix(previousRaw)
            else -> extractInsertedSegment(previousRaw, incomingRaw)
        }
        return sanitizeRawMoneyInput(newlyTyped, allowNegative) to false
    }

    private fun extractInsertedSegment(oldText: String, newText: String): String {
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var oldEnd = oldText.length
        var newEnd = newText.length
        while (oldEnd > prefix && newEnd > prefix && oldText[oldEnd - 1] == newText[newEnd - 1]) {
            oldEnd--
            newEnd--
        }
        return newText.substring(prefix, newEnd)
    }

    fun parseRawToMajor(raw: String): Double {
        if (raw.isBlank() || raw == "-" || raw == ".") return 0.0
        return raw.replace(",", "").toDoubleOrNull() ?: 0.0
    }

    fun parseRawToMinor(raw: String, currency: CurrencyCode): Long {
        val major = parseRawToMajor(raw)
        return Money.fromMajor(major, currency).amountMinor
    }
}

class ThousandCommaVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val formatted = CurrencyInputFormatter.formatWithCommas(raw)

        // Build exact bidirectional offset mapping between raw digits and comma-grouped text
        val origToTrans = IntArray(raw.length + 1)
        val transToOrig = IntArray(formatted.length + 1)

        var rawIdx = 0
        var transIdx = 0
        while (transIdx < formatted.length) {
            if (formatted[transIdx] == ',') {
                transToOrig[transIdx] = rawIdx
                transIdx++
            } else {
                origToTrans[rawIdx] = transIdx
                transToOrig[transIdx] = rawIdx
                rawIdx++
                transIdx++
            }
        }
        origToTrans[raw.length] = formatted.length
        transToOrig[formatted.length] = raw.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, raw.length)]
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transToOrig[offset.coerceIn(0, formatted.length)]
            }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

@Composable
fun FormattedCurrencyTextField(
    rawValue: String,
    onRawValueChange: (String) -> Unit,
    currency: CurrencyCode,
    label: String? = null,
    modifier: Modifier = Modifier,
    overwriteInitialOnFirstType: Boolean = true,
    allowNegative: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    prefixTextStyle: TextStyle = textStyle.copy(fontWeight = FontWeight.Bold),
    placeholderText: String = "0",
    shape: Shape = RoundedCornerShape(12.dp)
) {
    var isFreshInitial by remember { mutableStateOf(overwriteInitialOnFirstType && rawValue.isNotEmpty()) }
    var wasFocused by remember { mutableStateOf(false) }
    val visualTransformation = remember { ThousandCommaVisualTransformation() }

    OutlinedTextField(
        value = rawValue,
        onValueChange = { incoming ->
            val (nextRaw, stillFresh) = CurrencyInputFormatter.applyFirstKeystrokeOverwrite(
                previousRaw = rawValue,
                incomingRaw = incoming,
                isFreshInitialValue = isFreshInitial,
                allowNegative = allowNegative
            )
            isFreshInitial = stillFresh
            onRawValueChange(nextRaw)
        },
        label = label?.let { { Text(it) } },
        placeholder = {
            Text(
                text = placeholderText,
                style = textStyle
            )
        },
        prefix = {
            Text(
                text = "${currency.symbol} ",
                style = prefixTextStyle,
                color = MaterialTheme.colorScheme.primary
            )
        },
        textStyle = textStyle,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowNegative) KeyboardType.Number else KeyboardType.Decimal
        ),
        singleLine = true,
        shape = shape,
        modifier = modifier.onFocusChanged { focusState ->
            if (focusState.isFocused && !wasFocused && overwriteInitialOnFirstType && rawValue.isNotEmpty()) {
                isFreshInitial = true
            }
            wasFocused = focusState.isFocused
        }
    )
}

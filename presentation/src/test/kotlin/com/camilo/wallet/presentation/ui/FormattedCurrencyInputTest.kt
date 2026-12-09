package com.camilo.wallet.presentation.ui

import androidx.compose.ui.text.AnnotatedString
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import com.camilo.wallet.core.money.CurrencyCode
import org.junit.jupiter.api.Test

class FormattedCurrencyInputTest {

    @Test
    fun `formats numbers with commas live and supports optional decimals and negative balances`() {
        assertThat(CurrencyInputFormatter.formatWithCommas("")).isEqualTo("")
        assertThat(CurrencyInputFormatter.formatWithCommas("500")).isEqualTo("500")
        assertThat(CurrencyInputFormatter.formatWithCommas("5000")).isEqualTo("5,000")
        assertThat(CurrencyInputFormatter.formatWithCommas("600000")).isEqualTo("600,000")
        assertThat(CurrencyInputFormatter.formatWithCommas("1250000.50")).isEqualTo("1,250,000.50")
        assertThat(CurrencyInputFormatter.formatWithCommas("-52000")).isEqualTo("-52,000")
    }

    @Test
    fun `zero initial balance renders as empty placeholder so typing never leaves leading zero`() {
        val rawZero = CurrencyInputFormatter.initialRawAmountFromMinor(0L, CurrencyCode.COP)
        assertThat(rawZero).isEqualTo("")

        val (after5, fresh) = CurrencyInputFormatter.applyFirstKeystrokeOverwrite(
            previousRaw = rawZero,
            incomingRaw = "5",
            isFreshInitialValue = false
        )
        assertThat(after5).isEqualTo("5")
        assertThat(fresh).isFalse()

        // Even if someone enters "05", sanitizer strips the leading 0 cleanly
        assertThat(CurrencyInputFormatter.sanitizeRawMoneyInput("05")).isEqualTo("5")
    }

    @Test
    fun `typing first digit over existing 600000 balance replaces it automatically with new value`() {
        val existing = CurrencyInputFormatter.initialRawAmountFromMinor(60_000_000L, CurrencyCode.COP)
        assertThat(existing).isEqualTo("600000")

        // User taps field and types "5" (IME appends to end -> "6000005")
        val (step1, fresh1) = CurrencyInputFormatter.applyFirstKeystrokeOverwrite(
            previousRaw = existing,
            incomingRaw = "6000005",
            isFreshInitialValue = true
        )
        assertThat(step1).isEqualTo("5")
        assertThat(fresh1).isFalse()

        // User continues typing "0" then "0" -> "500"
        val (step2, _) = CurrencyInputFormatter.applyFirstKeystrokeOverwrite(step1, "50", fresh1)
        val (step3, _) = CurrencyInputFormatter.applyFirstKeystrokeOverwrite(step2, "500", false)
        assertThat(step3).isEqualTo("500")
        assertThat(CurrencyInputFormatter.parseRawToMinor(step3, CurrencyCode.COP)).isEqualTo(50_000L)

        // Pressing Backspace on a fresh initial value clears the entire previous balance immediately
        val (cleared, freshCleared) = CurrencyInputFormatter.applyFirstKeystrokeOverwrite(
            previousRaw = "600000",
            incomingRaw = "60000",
            isFreshInitialValue = true
        )
        assertThat(cleared).isEqualTo("")
        assertThat(freshCleared).isFalse()
    }

    @Test
    fun `visual transformation offset mapping stays valid across all cursor positions`() {
        val vt = ThousandCommaVisualTransformation()
        val transformed = vt.filter(AnnotatedString("1250000"))
        assertThat(transformed.text.text).isEqualTo("1,250,000")

        // Every original offset maps cleanly to transformed and back within bounds
        for (orig in 0..7) {
            val t = transformed.offsetMapping.originalToTransformed(orig)
            val back = transformed.offsetMapping.transformedToOriginal(t)
            assertThat(back).isEqualTo(orig)
        }
        assertThat(transformed.offsetMapping.originalToTransformed(7)).isEqualTo(9)
        assertThat(transformed.offsetMapping.transformedToOriginal(9)).isEqualTo(7)
    }
}

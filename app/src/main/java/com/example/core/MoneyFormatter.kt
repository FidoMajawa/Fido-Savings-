package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    private val decimalFormat = DecimalFormat("#,##0.00", symbols)
    private val wholeFormat = DecimalFormat("#,##0", symbols)

    fun formatMwk(amount: BigDecimal, includeDecimals: Boolean = true): String {
        val normalized = amount.setScale(2, RoundingMode.HALF_UP)
        val formatted = if (includeDecimals) {
            decimalFormat.format(normalized)
        } else {
            wholeFormat.format(normalized)
        }
        return "MWK $formatted"
    }

    fun formatCompactMwk(amount: BigDecimal): String {
        val abs = amount.abs()
        val sign = if (amount < BigDecimal.ZERO) "-" else ""
        return when {
            abs >= BigDecimal("1000000") -> {
                val m = abs.divide(BigDecimal("1000000"), 2, RoundingMode.HALF_UP)
                "${sign}MWK ${m.stripTrailingZeros().toPlainString()}M"
            }
            abs >= BigDecimal("100000") -> {
                val k = abs.divide(BigDecimal("1000"), 1, RoundingMode.HALF_UP)
                "${sign}MWK ${k.stripTrailingZeros().toPlainString()}K"
            }
            else -> formatMwk(amount, includeDecimals = false)
        }
    }

    fun parseMwk(input: String): BigDecimal? {
        val cleaned = input.replace(",", "").replace("MWK", "", ignoreCase = true).trim()
        if (cleaned.isEmpty()) return null
        return runCatching {
            BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
        }.getOrNull()
    }

    fun calculateLoanTotal(principal: BigDecimal, interestRatePercent: BigDecimal): BigDecimal {
        val interest = principal
            .multiply(interestRatePercent)
            .divide(BigDecimal("100"), 2, RoundingMode.HALF_UP)
        return principal.add(interest).setScale(2, RoundingMode.HALF_UP)
    }

    fun calculateMonthlyInstallment(totalPayable: BigDecimal, durationMonths: Int): BigDecimal {
        val months = durationMonths.coerceAtLeast(1)
        return totalPayable.divide(BigDecimal(months), 2, RoundingMode.HALF_UP)
    }
}

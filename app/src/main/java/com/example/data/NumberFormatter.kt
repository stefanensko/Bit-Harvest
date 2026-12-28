package com.example.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

object NumberFormatter {
    private val suffixes = arrayOf(
        "", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc"
    )

    fun formatCompact(value: Double, decimals: Int = 2): String {
        if (!value.isFinite() || value == 0.0) return "0"
        val sign = if (value < 0) "-" else ""
        val absVal = abs(value)
        if (absVal < 1_000.0) {
            return if (absVal >= 100.0 || absVal == floor(absVal)) {
                "$sign${String.format(Locale.US, "%.0f", absVal)}"
            } else {
                "$sign${String.format(Locale.US, "%.1f", absVal)}"
            }
        }
        val tier = (log10(absVal) / 3.0).toInt()
        if (tier >= suffixes.size) {
            return "$sign${String.format(Locale.US, "%.2e", absVal)}"
        }
        val scaled = absVal / 10.0.pow(tier * 3)
        val fmt = when {
            scaled >= 100.0 -> "%.1f"
            decimals <= 1 -> "%.1f"
            else -> "%.2f"
        }
        return "$sign${String.format(Locale.US, fmt, scaled)} ${suffixes[tier]}"
    }

    fun formatCash(value: Double): String = "$${formatCompact(value)}"

    fun formatMultiplier(value: Double): String =
        String.format(Locale.US, "x%.2f", value)
}

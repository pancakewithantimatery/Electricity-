package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object FormatUtils {
    private val russianSymbols = DecimalFormatSymbols(Locale("ru", "RU")).apply {
        decimalSeparator = ','
    }

    private val sectionFormat = DecimalFormat("0.##", russianSymbols)
    private val twoDecimalsFormat = DecimalFormat("0.00", russianSymbols)
    private val oneDecimalFormat = DecimalFormat("0.0", russianSymbols)
    private val fiveDecimalsFormat = DecimalFormat("0.00000", russianSymbols)

    fun formatSection(sectionMm2: Double): String = sectionFormat.format(sectionMm2)

    fun formatTwoDecimals(value: Double): String = twoDecimalsFormat.format(value)

    fun formatOneDecimal(value: Double): String = oneDecimalFormat.format(value)

    fun formatResistivity(value: Double): String = fiveDecimalsFormat.format(value)

    fun formatSignedTemp(tempC: Int): String = if (tempC > 0) "+$tempC °C" else "$tempC °C"

    fun parseDecimalInput(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.').replace(" ", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }
}

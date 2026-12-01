package com.example

import com.example.domain.CableCalculationEngine
import com.example.domain.CableInput
import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.LayingMethod
import com.example.domain.LoadInputMode
import com.example.domain.NetworkType
import com.example.domain.PowerUnit
import com.example.ui.components.ParameterHelpCatalog
import com.example.ui.components.VoltageDropChartMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты каталога контекстных подсказок (IN-01..IN-14) и расчётной модели графика ΔU(L).
 */
class VoltageDropChartAndHelpTest {

    @Test
    fun parameterHelpCatalogCoversAllSpecFieldsIn01ThroughIn14() {
        val expectedCodes = setOf(
            "IN-01", "IN-02", "IN-03", "IN-04a", "IN-04b", "IN-05",
            "IN-06", "IN-07", "IN-08", "IN-09",
            "IN-10", "IN-11", "IN-12", "IN-13", "IN-14"
        )
        assertEquals(expectedCodes, ParameterHelpCatalog.allCodes())
        expectedCodes.forEach { code ->
            assertNotNull("Отсутствует подсказка для $code", ParameterHelpCatalog.forCode(code))
        }
    }

    @Test
    fun chartMathComputesExactMaxLengthAndSafetyMarginForTc01() {
        val outcome = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_1P,
                voltageVolts = 220.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 3.5,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.95,
                directCurrentAmps = null,
                lengthMeters = 12.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.HIDDEN
            )
        ) as CalculationOutcome.Success

        val chart = VoltageDropChartMath.buildChartData(outcome)

        assertEquals(12.0, chart.currentLengthMeters, 0.001)
        assertEquals(outcome.actualVoltageDropPercent, chart.dropPercentAt(12.0), 0.001)
        assertEquals(outcome.actualVoltageDropVolts, chart.dropVoltsAt(12.0), 0.001)
        // На предельной длине L_макс потеря напряжения должна точно равняться допустимой ΔU_доп (5%)
        assertEquals(5.0, chart.dropPercentAt(chart.maxAllowableLengthMeters), 0.001)
        assertTrue(chart.lengthMarginMeters > 10.0)
        assertTrue(chart.chartMaxLengthMeters >= chart.maxAllowableLengthMeters)
        assertTrue(chart.chartMaxDropPercent >= chart.maxAllowedDropPercent)
    }
}

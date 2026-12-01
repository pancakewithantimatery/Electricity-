package com.example

import com.example.domain.CableCalculationEngine
import com.example.domain.CableInput
import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.LimitingCriterion
import com.example.domain.LoadInputMode
import com.example.domain.NetworkType
import com.example.domain.PowerUnit
import com.example.domain.ResistivityTempMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Приёмочные и модульные тесты по разделу 7 ТЗ (QA-CALC: TC-01..TC-08 + WARN-02/03/04 + режимы ρ_T).
 * Критерии приёмки: 100% совпадение S_итог и I_н; допуск непрерывных величин <= 0.05.
 */
class CableCalculationEngineTest {

    @Test
    fun tc01_household1Phase_limitedByHeating() {
        val res = CableCalculationEngine.calculate(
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
                layingMethod = LayingMethod.HIDDEN,
                ambientTempC = 25,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE
            )
        ) as CalculationOutcome.Success

        assertEquals(1.5, res.recommendedSectionMm2, 1e-6)
        assertEquals(LimitingCriterion.HEATING_PUE, res.limitingCriterion)
        assertEquals(16.75, res.calculatedCurrentAmps, 0.05)
        assertEquals(18.0, res.allowableCurrentAmps, 0.05)
        assertEquals(0.73, res.sectionByVoltageDropMm2, 0.05)
        assertEquals(5.33, res.actualVoltageDropVolts, 0.05)
        assertEquals(2.42, res.actualVoltageDropPercent, 0.05)
        assertTrue(res.isWithinVoltageDropLimit)
        // Между 16.75 А и 18.0 А нет стандартного автомата -> ближайший >= I (20 А) + шаг вверх до 2.5 мм²
        assertFalse(res.breakerMatchesCable)
        assertEquals(20, res.recommendedBreakerAmps)
        assertEquals(2.5, res.suggestedNextSectionMm2!!, 1e-6)
        assertNull(res.mechanicalStrengthMinSectionMm2)
    }

    @Test
    fun tc02_longLine1Phase_limitedByVoltageDrop() {
        val res = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_1P,
                voltageVolts = 220.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 2.2,
                powerUnit = PowerUnit.KW,
                cosPhi = 1.0,
                directCurrentAmps = null,
                lengthMeters = 65.0,
                maxVoltageDropPercent = 3.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.OPEN,
                ambientTempC = 25,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE
            )
        ) as CalculationOutcome.Success

        assertEquals(6.0, res.recommendedSectionMm2, 1e-6)
        assertEquals(LimitingCriterion.VOLTAGE_DROP, res.limitingCriterion)
        assertEquals(10.00, res.calculatedCurrentAmps, 0.05)
        assertEquals(50.0, res.allowableCurrentAmps, 0.05)
        assertEquals(4.12, res.sectionByVoltageDropMm2, 0.05)
        assertEquals(4.54, res.actualVoltageDropVolts, 0.05)
        assertEquals(2.06, res.actualVoltageDropPercent, 0.05)
        assertTrue(res.breakerMatchesCable)
        assertEquals(10, res.recommendedBreakerAmps)
    }

    @Test
    fun tc03_correctionFactors_ktAndKn() {
        val res = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_1P,
                voltageVolts = 220.0,
                loadInputMode = LoadInputMode.CURRENT,
                powerValue = null,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.95,
                directCurrentAmps = 20.0,
                lengthMeters = 15.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.HIDDEN,
                ambientTempC = 35,
                cableCount = 3,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE
            )
        ) as CalculationOutcome.Success

        assertEquals(0.88, res.ktFactor, 1e-6)
        assertEquals(0.70, res.knFactor, 1e-6)
        assertEquals(0.616, res.combinedFactor, 1e-4)
        assertEquals(32.47, res.equivalentCurrentAmps, 0.05)
        assertEquals(6.0, res.recommendedSectionMm2, 1e-6)
        assertEquals(20.00, res.calculatedCurrentAmps, 0.05)
        assertEquals(24.64, res.allowableCurrentAmps, 0.05)
        assertEquals(1.09, res.sectionByVoltageDropMm2, 0.05)
        assertEquals(1.99, res.actualVoltageDropVolts, 0.05)
        assertEquals(0.90, res.actualVoltageDropPercent, 0.05)
        assertTrue(res.breakerMatchesCable)
        assertEquals(20, res.recommendedBreakerAmps)
    }

    @Test
    fun tc04_threePhaseLargeSection_inductanceX0Applied() {
        val res = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_3P,
                voltageVolts = 380.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 75.0,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.85,
                directCurrentAmps = null,
                lengthMeters = 140.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.HIDDEN,
                ambientTempC = 25,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE,
                frequencyHz = 50.0
            )
        ) as CalculationOutcome.Success

        assertEquals(50.0, res.recommendedSectionMm2, 1e-6)
        assertEquals(134.07, res.calculatedCurrentAmps, 0.05)
        assertEquals(140.0, res.allowableCurrentAmps, 0.05)
        assertEquals(12.94, res.actualVoltageDropVolts, 0.05)
        assertEquals(3.41, res.actualVoltageDropPercent, 0.05)
        assertTrue(res.inductanceApplied)
        assertEquals(1.37, res.reactiveDropVolts, 0.05)
        assertEquals(10.6, res.reactiveDropSharePercent, 0.1)
        assertFalse(res.breakerMatchesCable)
        assertEquals(160, res.recommendedBreakerAmps)
        assertEquals(70.0, res.suggestedNextSectionMm2!!, 1e-6)
    }

    @Test
    fun tc05_aluminumInGround_ktKnAndX0() {
        val res = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_3P,
                voltageVolts = 380.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 90.0,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.80,
                directCurrentAmps = null,
                lengthMeters = 220.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.ALUMINUM,
                layingMethod = LayingMethod.GROUND,
                ambientTempC = 20,
                cableCount = 2,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE,
                frequencyHz = 50.0
            )
        ) as CalculationOutcome.Success

        assertEquals(0.94, res.ktFactor, 1e-6)
        assertEquals(0.90, res.knFactor, 1e-6)
        assertEquals(0.846, res.combinedFactor, 1e-4)
        assertEquals(170.92, res.calculatedCurrentAmps, 0.05)
        assertEquals(202.03, res.equivalentCurrentAmps, 0.05)
        assertEquals(120.0, res.recommendedSectionMm2, 1e-6)
        assertEquals(173.43, res.allowableCurrentAmps, 0.05)
        assertEquals(17.73, res.actualVoltageDropVolts, 0.05)
        assertEquals(4.67, res.actualVoltageDropPercent, 0.05)
        assertTrue(res.inductanceApplied)
        assertEquals(3.13, res.reactiveDropVolts, 0.05)
        assertEquals(17.6, res.reactiveDropSharePercent, 0.1)
        assertFalse(res.breakerMatchesCable)
        assertEquals(200, res.recommendedBreakerAmps)
        assertEquals(150.0, res.suggestedNextSectionMm2!!, 1e-6)
    }

    @Test
    fun tc06_lowVoltageDc_noCosPhiOrInductance() {
        val res = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.DC,
                voltageVolts = 24.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 600.0,
                powerUnit = PowerUnit.W,
                cosPhi = 0.5, // Должен игнорироваться для DC
                directCurrentAmps = null,
                lengthMeters = 10.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.OPEN,
                ambientTempC = 25,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE
            )
        ) as CalculationOutcome.Success

        assertEquals(10.0, res.recommendedSectionMm2, 1e-6)
        assertEquals(LimitingCriterion.VOLTAGE_DROP, res.limitingCriterion)
        assertEquals(25.00, res.calculatedCurrentAmps, 0.05)
        assertEquals(70.0, res.allowableCurrentAmps, 0.05)
        assertEquals(8.73, res.sectionByVoltageDropMm2, 0.05)
        assertEquals(1.05, res.actualVoltageDropVolts, 0.05)
        assertEquals(4.36, res.actualVoltageDropPercent, 0.05)
        assertFalse(res.inductanceApplied)
        assertTrue(res.breakerMatchesCable)
        assertEquals(25, res.recommendedBreakerAmps)
    }

    @Test
    fun tc07_exceedsMaxSection_returnsWarn01() {
        val outcome = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_3P,
                voltageVolts = 380.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 300.0,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.90,
                directCurrentAmps = null,
                lengthMeters = 50.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.HIDDEN,
                ambientTempC = 25,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE
            )
        )

        assertTrue(outcome is CalculationOutcome.ExceedsMaxSection)
        val warn = outcome as CalculationOutcome.ExceedsMaxSection
        assertEquals(506.45, warn.calculatedCurrentAmps, 0.05)
        assertEquals(355, warn.maxPueAmpsFor240)
    }

    @Test
    fun tc08_ambientOverheat_returnsErr02() {
        val outcome = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_1P,
                voltageVolts = 220.0,
                loadInputMode = LoadInputMode.POWER,
                powerValue = 2.0,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.95,
                directCurrentAmps = null,
                lengthMeters = 10.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.OPEN,
                ambientTempC = 70,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE
            )
        )

        assertTrue(outcome is CalculationOutcome.AmbientOverheatError)
    }

    @Test
    fun warn02_inductiveLimitExceeded_onVeryLongReactiveAcLine() {
        // Сильно индуктивная длинная линия (cos φ = 0.6, sin φ = 0.8), ток укладывается в 240 мм²,
        // активная потеря укладывается в лимит, но реактивная X0*L*sin φ превышает ΔU_доп
        val outcome = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_3P,
                voltageVolts = 380.0,
                loadInputMode = LoadInputMode.CURRENT,
                powerValue = null,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.60,
                directCurrentAmps = 200.0,
                lengthMeters = 400.0,
                maxVoltageDropPercent = 3.0, // ΔU_доп = 11.4 В; реакт. = sqrt(3)*200*0.00008*400*0.8 = 8.87 В, акт(240) = 7.25 В -> сумма 16.12 > 11.4, при этом акт 7.25 <= 11.4
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.OPEN,
                ambientTempC = 25,
                cableCount = 1,
                insulationType = InsulationType.PVC_RUBBER_70,
                resistivityTempMode = ResistivityTempMode.CONSERVATIVE,
                frequencyHz = 50.0
            )
        )

        assertTrue(outcome is CalculationOutcome.InductiveLimitExceeded)
    }

    @Test
    fun warn03_bundleAbove12_andWarn04_mechanicalStrength() {
        val bundleRes = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_1P,
                voltageVolts = 220.0,
                loadInputMode = LoadInputMode.CURRENT,
                powerValue = null,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.95,
                directCurrentAmps = 10.0,
                lengthMeters = 10.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.HIDDEN,
                ambientTempC = 25,
                cableCount = 15,
                insulationType = InsulationType.PVC_RUBBER_70
            )
        ) as CalculationOutcome.Success

        assertTrue(bundleRes.bundleCountExceeds12Warning)
        assertEquals(0.45, bundleRes.knFactor, 1e-6)

        val mechCu = CableCalculationEngine.calculate(
            CableInput(
                networkType = NetworkType.AC_1P,
                voltageVolts = 220.0,
                loadInputMode = LoadInputMode.CURRENT,
                powerValue = null,
                powerUnit = PowerUnit.KW,
                cosPhi = 0.95,
                directCurrentAmps = 4.0,
                lengthMeters = 5.0,
                maxVoltageDropPercent = 5.0,
                material = ConductorMaterial.COPPER,
                layingMethod = LayingMethod.HIDDEN
            )
        ) as CalculationOutcome.Success
        assertEquals(1.5, mechCu.mechanicalStrengthMinSectionMm2!!, 1e-6)
    }

    @Test
    fun resistivityModes_cold20AndRefined_produceLowerDropsThanConservative() {
        val base = CableInput(
            networkType = NetworkType.AC_1P,
            voltageVolts = 220.0,
            loadInputMode = LoadInputMode.CURRENT,
            powerValue = null,
            powerUnit = PowerUnit.KW,
            cosPhi = 1.0,
            directCurrentAmps = 10.0,
            lengthMeters = 50.0,
            maxVoltageDropPercent = 5.0,
            material = ConductorMaterial.COPPER,
            layingMethod = LayingMethod.OPEN,
            ambientTempC = 25,
            insulationType = InsulationType.PVC_RUBBER_70
        )

        val cold = CableCalculationEngine.calculate(base.copy(resistivityTempMode = ResistivityTempMode.COLD_20)) as CalculationOutcome.Success
        val refined = CableCalculationEngine.calculate(base.copy(resistivityTempMode = ResistivityTempMode.REFINED)) as CalculationOutcome.Success
        val conservative = CableCalculationEngine.calculate(base.copy(resistivityTempMode = ResistivityTempMode.CONSERVATIVE)) as CalculationOutcome.Success

        assertEquals(20.0, cold.calculatedCoreTempC, 1e-6)
        assertEquals(70.0, conservative.calculatedCoreTempC, 1e-6)
        assertTrue(refined.calculatedCoreTempC in 25.0..70.0)
        assertTrue(cold.effectiveResistivity < refined.effectiveResistivity)
        assertTrue(refined.effectiveResistivity < conservative.effectiveResistivity)
    }
}

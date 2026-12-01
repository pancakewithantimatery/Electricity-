package com.example.domain

enum class NetworkType(
    val defaultVoltage: Double,
    val loadedCores: Int,
    val shortLabel: String
) {
    DC(defaultVoltage = 24.0, loadedCores = 2, shortLabel = "DC"),
    AC_1P(defaultVoltage = 220.0, loadedCores = 2, shortLabel = "AC 1ф"),
    AC_3P(defaultVoltage = 380.0, loadedCores = 3, shortLabel = "AC 3ф")
}

enum class LoadInputMode {
    POWER,
    CURRENT
}

enum class PowerUnit(val multiplierToWatts: Double, val symbol: String) {
    W(1.0, "Вт"),
    KW(1000.0, "кВт")
}

enum class ConductorMaterial(
    val resistivity20: Double,
    val tempCoeffAlpha: Double,
    val symbol: String,
    val minHiddenSectionMm2: Double
) {
    COPPER(
        resistivity20 = 0.0175,
        tempCoeffAlpha = 0.00393,
        symbol = "Cu",
        minHiddenSectionMm2 = 1.5
    ),
    ALUMINUM(
        resistivity20 = 0.028,
        tempCoeffAlpha = 0.00403,
        symbol = "Al",
        minHiddenSectionMm2 = 16.0
    )
}

enum class LayingMethod(
    val defaultAmbientTempC: Int
) {
    OPEN(defaultAmbientTempC = 25),
    HIDDEN(defaultAmbientTempC = 25),
    GROUND(defaultAmbientTempC = 15)
}

enum class InsulationType(
    val maxCoreTempC: Int,
    val shortLabel: String
) {
    PAPER_60(maxCoreTempC = 60, shortLabel = "Бумажная (60 °C)"),
    PVC_RUBBER_70(maxCoreTempC = 70, shortLabel = "ПВХ / Резина (70 °C)"),
    XLPE_90(maxCoreTempC = 90, shortLabel = "СПЭ (90 °C)")
}

enum class ResistivityTempMode {
    COLD_20,
    CONSERVATIVE,
    REFINED
}

enum class LimitingCriterion {
    VOLTAGE_DROP,
    HEATING_PUE,
    MANUAL_STEP_UP
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class CableInput(
    val networkType: NetworkType,
    val voltageVolts: Double,
    val loadInputMode: LoadInputMode,
    val powerValue: Double?,
    val powerUnit: PowerUnit,
    val cosPhi: Double,
    val directCurrentAmps: Double?,
    val lengthMeters: Double,
    val maxVoltageDropPercent: Double,
    val material: ConductorMaterial,
    val layingMethod: LayingMethod,
    val ambientTempC: Int = layingMethod.defaultAmbientTempC,
    val cableCount: Int = 1,
    val insulationType: InsulationType = InsulationType.PVC_RUBBER_70,
    val resistivityTempMode: ResistivityTempMode = ResistivityTempMode.CONSERVATIVE,
    val frequencyHz: Double = 50.0,
    val minSectionOverrideMm2: Double? = null
)

data class PueTableRow(
    val sectionMm2: Double,
    val openAmps: Int,
    val hiddenAmps: Int,
    val groundAmps: Int
)

sealed interface CalculationOutcome {
    data object AwaitingInput : CalculationOutcome

    data object ValidationError : CalculationOutcome

    /** ERR-02: T_окр >= T_жилы.макс */
    data class AmbientOverheatError(
        val ambientTempC: Int,
        val maxInsulationTempC: Int
    ) : CalculationOutcome

    /** WARN-01: S_расч > 240 мм² или I_экв > I_табл(240 мм²) */
    data class ExceedsMaxSection(
        val calculatedCurrentAmps: Double,
        val equivalentCurrentAmps: Double,
        val requiredSectionByDropMm2: Double,
        val maxPueAmpsFor240: Int,
        val combinedFactor: Double
    ) : CalculationOutcome

    /** WARN-02: Для AC при S = 240 мм² ΔU недостижимо из-за реактивной составляющей X0 */
    data class InductiveLimitExceeded(
        val calculatedCurrentAmps: Double,
        val dropAt240Volts: Double,
        val dropAt240Percent: Double,
        val reactiveDropVolts: Double,
        val allowedDropVolts: Double,
        val maxAllowedPercent: Double
    ) : CalculationOutcome

    data class Success(
        val recommendedSectionMm2: Double,
        val calculatedCurrentAmps: Double,
        val basePueCurrentAmps: Int,
        val ktFactor: Double,
        val knFactor: Double,
        val combinedFactor: Double,
        val equivalentCurrentAmps: Double,
        val allowableCurrentAmps: Double,
        val sectionByVoltageDropMm2: Double,
        val sectionByHeatingMm2: Double,
        val limitingCriterion: LimitingCriterion,
        val calculatedCoreTempC: Double,
        val effectiveResistivity: Double,
        val actualVoltageDropVolts: Double,
        val actualVoltageDropPercent: Double,
        val maxAllowedVoltageDropPercent: Double,
        val isWithinVoltageDropLimit: Boolean,
        val inductanceApplied: Boolean,
        val reactiveDropVolts: Double,
        val reactiveDropSharePercent: Double,
        /** Номинал автомата: либо точно в диапазоне I <= I_н <= I_доп.факт, либо ближайший >= I */
        val recommendedBreakerAmps: Int?,
        /** true, если I <= I_н <= I_доп.факт выполнено; false — требуется шаг вверх или нестандартная защита */
        val breakerMatchesCable: Boolean,
        val suggestedNextSectionMm2: Double?,
        /** WARN-03: N_каб > 12 */
        val bundleCountExceeds12Warning: Boolean,
        /** WARN-04: скрытая стационарная прокладка < 1.5 мм² (Cu) или < 16 мм² (Al) */
        val mechanicalStrengthMinSectionMm2: Double?,
        val isManuallySteppedUp: Boolean,
        val lineLengthMeters: Double,
        val voltageVolts: Double
    ) : CalculationOutcome
}

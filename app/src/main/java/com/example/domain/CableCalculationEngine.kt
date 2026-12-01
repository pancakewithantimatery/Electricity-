package com.example.domain

import com.example.domain.PueAmpacityTable.ampsFor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Модуль расчёта сечения проводника по ПУЭ (Гл. 1.3) и ГОСТ Р 50571.5.52 (FR-CALC-02..04).
 */
object CableCalculationEngine {

    private val SQRT_3 = sqrt(3.0)

    fun calculate(input: CableInput): CalculationOutcome {
        val voltage = input.voltageVolts
        val length = input.lengthMeters
        val maxDropPercent = input.maxVoltageDropPercent
        val frequency = input.frequencyHz

        // ERR-01: Базовая валидация параметров
        if (voltage <= 0.0 || length <= 0.0 || maxDropPercent <= 0.0 || maxDropPercent >= 100.0) {
            return CalculationOutcome.ValidationError
        }
        if (input.cableCount < 1) {
            return CalculationOutcome.ValidationError
        }
        if (input.networkType != NetworkType.DC && frequency <= 0.0) {
            return CalculationOutcome.ValidationError
        }

        val cosPhi = when {
            input.networkType == NetworkType.DC -> 1.0
            else -> input.cosPhi
        }
        if (cosPhi <= 0.0 || cosPhi > 1.0) {
            return CalculationOutcome.ValidationError
        }

        // ERR-02: Проверка перегрева окружающей среды относительно изоляции
        val maxCoreTemp = input.insulationType.maxCoreTempC
        if (input.ambientTempC >= maxCoreTemp) {
            return CalculationOutcome.AmbientOverheatError(
                ambientTempC = input.ambientTempC,
                maxInsulationTempC = maxCoreTemp
            )
        }

        // Шаг 1. Определение расчётного тока нагрузки I (А)
        val currentAmps: Double = when (input.loadInputMode) {
            LoadInputMode.CURRENT -> {
                val directI = input.directCurrentAmps ?: return CalculationOutcome.ValidationError
                if (directI <= 0.0) return CalculationOutcome.ValidationError
                directI
            }
            LoadInputMode.POWER -> {
                val powerRaw = input.powerValue ?: return CalculationOutcome.ValidationError
                if (powerRaw <= 0.0) return CalculationOutcome.ValidationError
                val powerWatts = powerRaw * input.powerUnit.multiplierToWatts
                when (input.networkType) {
                    NetworkType.DC -> powerWatts / voltage
                    NetworkType.AC_1P -> powerWatts / (voltage * cosPhi)
                    NetworkType.AC_3P -> powerWatts / (SQRT_3 * voltage * cosPhi)
                }
            }
        }

        // Шаг 2. Поправочные коэффициенты Kt, Kn и подбор сечения по нагреву S_I
        val kt = PueAmpacityTable.getKtFactor(
            layingMethod = input.layingMethod,
            ambientTempC = input.ambientTempC,
            insulationType = input.insulationType
        ) ?: return CalculationOutcome.AmbientOverheatError(
            ambientTempC = input.ambientTempC,
            maxInsulationTempC = maxCoreTemp
        )

        val kn = PueAmpacityTable.getKnFactor(
            layingMethod = input.layingMethod,
            cableCount = input.cableCount
        )
        val combinedFactor = kt * kn
        val equivalentCurrentAmps = currentAmps / combinedFactor

        val loadedCores = input.networkType.loadedCores
        val maxPueAmps240 = PueAmpacityTable.getMaxAllowableBaseCurrent(
            material = input.material,
            layingMethod = input.layingMethod,
            loadedCores = loadedCores
        )

        val rowByHeating = PueAmpacityTable.findMinSectionForEquivalentCurrent(
            equivalentCurrentAmps = equivalentCurrentAmps,
            material = input.material,
            layingMethod = input.layingMethod,
            loadedCores = loadedCores
        )

        // Вспомогательные параметры для Шагов 3 и 4
        val allowedDropVolts = voltage * (maxDropPercent / 100.0)
        val phaseFactor = when (input.networkType) {
            NetworkType.DC, NetworkType.AC_1P -> 2.0
            NetworkType.AC_3P -> SQRT_3
        }
        val sinPhi = if (input.networkType == NetworkType.DC) {
            0.0
        } else {
            sqrt(max(0.0, 1.0 - cosPhi * cosPhi))
        }
        val x0PerMeter = if (input.networkType == NetworkType.DC) {
            0.0
        } else {
            PueAmpacityTable.BASE_INDUCTANCE_X0_AT_50HZ * (frequency / PueAmpacityTable.BASE_FREQUENCY_HZ)
        }

        // Если даже по току нагрева 240 мм² не проходит — сразу WARN-01
        if (rowByHeating == null) {
            val conservativeRho = computeRhoAtTemp(input.material, maxCoreTemp.toDouble())
            val approxDropSection = (phaseFactor * conservativeRho * length * currentAmps * cosPhi) / allowedDropVolts
            return CalculationOutcome.ExceedsMaxSection(
                calculatedCurrentAmps = currentAmps,
                equivalentCurrentAmps = equivalentCurrentAmps,
                requiredSectionByDropMm2 = approxDropSection,
                maxPueAmpsFor240 = maxPueAmps240,
                combinedFactor = combinedFactor
            )
        }

        // Шаг 3. Корректировка удельного сопротивления жилы ρ_T
        val allowableAtHeatingRow = rowByHeating.ampsFor(input.layingMethod) * combinedFactor
        val step3CoreTempC = computeCoreTemperatureC(
            mode = input.resistivityTempMode,
            ambientTempC = input.ambientTempC.toDouble(),
            maxCoreTempC = maxCoreTemp.toDouble(),
            currentAmps = currentAmps,
            allowableCurrentAmps = allowableAtHeatingRow
        )
        val step3Rho = computeRhoAtTemp(input.material, step3CoreTempC)

        // Шаг 4. Расчёт минимального сечения по потере напряжения S_ΔU
        val preliminaryActiveSectionMm2 = if (input.networkType == NetworkType.DC) {
            (2.0 * step3Rho * length * currentAmps) / allowedDropVolts
        } else {
            (phaseFactor * step3Rho * length * currentAmps * cosPhi) / allowedDropVolts
        }

        val rowsForConfig = PueAmpacityTable.getRows(input.material, loadedCores)
        val sectionByHeatingMm2 = rowByHeating.sectionMm2

        val needsInductiveEvaluation = input.networkType != NetworkType.DC &&
            (preliminaryActiveSectionMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2 ||
                sectionByHeatingMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2)

        val sectionByDropMm2: Double = if (!needsInductiveEvaluation) {
            if (preliminaryActiveSectionMm2 > 240.0) {
                return CalculationOutcome.ExceedsMaxSection(
                    calculatedCurrentAmps = currentAmps,
                    equivalentCurrentAmps = equivalentCurrentAmps,
                    requiredSectionByDropMm2 = preliminaryActiveSectionMm2,
                    maxPueAmpsFor240 = maxPueAmps240,
                    combinedFactor = combinedFactor
                )
            }
            preliminaryActiveSectionMm2
        } else {
            // Итеративный подбор наименьшего стандартного сечения S >= 35 мм² с учётом X0
            val candidateRows = rowsForConfig.filter { it.sectionMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2 }
            val matchingDropRow = candidateRows.firstOrNull { candidate ->
                val dropResult = computeVoltageDrop(
                    networkType = input.networkType,
                    phaseFactor = phaseFactor,
                    rhoT = step3Rho,
                    lengthMeters = length,
                    currentAmps = currentAmps,
                    cosPhi = cosPhi,
                    sinPhi = sinPhi,
                    x0PerMeter = x0PerMeter,
                    sectionMm2 = candidate.sectionMm2
                )
                dropResult.totalVolts <= allowedDropVolts + 1e-9
            }

            if (matchingDropRow == null) {
                // Проверяем 240 мм², чтобы различить WARN-02 (индуктивный предел) и WARN-01
                val drop240 = computeVoltageDrop(
                    networkType = input.networkType,
                    phaseFactor = phaseFactor,
                    rhoT = step3Rho,
                    lengthMeters = length,
                    currentAmps = currentAmps,
                    cosPhi = cosPhi,
                    sinPhi = sinPhi,
                    x0PerMeter = x0PerMeter,
                    sectionMm2 = 240.0
                )
                val activeOnlyAt240 = drop240.activeVolts
                if (activeOnlyAt240 <= allowedDropVolts + 1e-9 || drop240.reactiveVolts >= allowedDropVolts) {
                    return CalculationOutcome.InductiveLimitExceeded(
                        calculatedCurrentAmps = currentAmps,
                        dropAt240Volts = drop240.totalVolts,
                        dropAt240Percent = (drop240.totalVolts / voltage) * 100.0,
                        reactiveDropVolts = drop240.reactiveVolts,
                        allowedDropVolts = allowedDropVolts,
                        maxAllowedPercent = maxDropPercent
                    )
                } else {
                    return CalculationOutcome.ExceedsMaxSection(
                        calculatedCurrentAmps = currentAmps,
                        equivalentCurrentAmps = equivalentCurrentAmps,
                        requiredSectionByDropMm2 = preliminaryActiveSectionMm2,
                        maxPueAmpsFor240 = maxPueAmps240,
                        combinedFactor = combinedFactor
                    )
                }
            }
            matchingDropRow.sectionMm2
        }

        // Шаг 5. Итоговый выбор стандартного сечения S_итог
        val autoRequiredSection = max(sectionByDropMm2, sectionByHeatingMm2)
        val autoRow = PueAmpacityTable.roundUpToStandardSection(
            requiredSectionMm2 = autoRequiredSection,
            material = input.material,
            loadedCores = loadedCores
        ) ?: return CalculationOutcome.ExceedsMaxSection(
            calculatedCurrentAmps = currentAmps,
            equivalentCurrentAmps = equivalentCurrentAmps,
            requiredSectionByDropMm2 = sectionByDropMm2,
            maxPueAmpsFor240 = maxPueAmps240,
            combinedFactor = combinedFactor
        )

        val overrideSection = input.minSectionOverrideMm2
        val effectiveTargetSection = if (overrideSection != null && overrideSection > autoRow.sectionMm2) {
            overrideSection
        } else {
            autoRow.sectionMm2
        }

        val finalRow = PueAmpacityTable.roundUpToStandardSection(
            requiredSectionMm2 = effectiveTargetSection,
            material = input.material,
            loadedCores = loadedCores
        ) ?: return CalculationOutcome.ExceedsMaxSection(
            calculatedCurrentAmps = currentAmps,
            equivalentCurrentAmps = equivalentCurrentAmps,
            requiredSectionByDropMm2 = sectionByDropMm2,
            maxPueAmpsFor240 = maxPueAmps240,
            combinedFactor = combinedFactor
        )

        val isManuallySteppedUp = overrideSection != null && finalRow.sectionMm2 > autoRow.sectionMm2
        val limitingCriterion = when {
            isManuallySteppedUp -> LimitingCriterion.MANUAL_STEP_UP
            sectionByDropMm2 > sectionByHeatingMm2 -> LimitingCriterion.VOLTAGE_DROP
            else -> LimitingCriterion.HEATING_PUE
        }

        val finalSection = finalRow.sectionMm2
        val basePueCurrentAmps = finalRow.ampsFor(input.layingMethod)
        val finalAllowableCurrentAmps = basePueCurrentAmps * combinedFactor

        // Однократный пересчёт T_расч и ρ_T под итоговое сечение для режима «Уточнённый»
        val finalCoreTempC = if (input.resistivityTempMode == ResistivityTempMode.REFINED) {
            computeCoreTemperatureC(
                mode = ResistivityTempMode.REFINED,
                ambientTempC = input.ambientTempC.toDouble(),
                maxCoreTempC = maxCoreTemp.toDouble(),
                currentAmps = currentAmps,
                allowableCurrentAmps = finalAllowableCurrentAmps
            )
        } else {
            step3CoreTempC
        }
        val finalRho = computeRhoAtTemp(input.material, finalCoreTempC)

        // Фактическое падение напряжения для S_итог
        val actualDrop = computeVoltageDrop(
            networkType = input.networkType,
            phaseFactor = phaseFactor,
            rhoT = finalRho,
            lengthMeters = length,
            currentAmps = currentAmps,
            cosPhi = cosPhi,
            sinPhi = sinPhi,
            x0PerMeter = x0PerMeter,
            sectionMm2 = finalSection
        )
        val actualDropPercent = (actualDrop.totalVolts / voltage) * 100.0
        val isWithinDropLimit = actualDropPercent <= maxDropPercent + 1e-9
        val reactiveSharePercent = if (actualDrop.inductanceUsed && actualDrop.totalVolts > 1e-9) {
            (actualDrop.reactiveVolts / actualDrop.totalVolts) * 100.0
        } else {
            0.0
        }

        // Подбор автомата защиты I <= I_н <= I_доп.факт
        val exactBreaker = PueAmpacityTable.STANDARD_BREAKERS_AMPS.firstOrNull { nominal ->
            nominal.toDouble() >= currentAmps - 1e-6 &&
                nominal.toDouble() <= finalAllowableCurrentAmps + 1e-6
        }
        val nearestBreakerAboveLoad = PueAmpacityTable.STANDARD_BREAKERS_AMPS.firstOrNull { nominal ->
            nominal.toDouble() >= currentAmps - 1e-6
        }

        val breakerMatchesCable = exactBreaker != null
        val displayBreaker = exactBreaker ?: nearestBreakerAboveLoad

        val suggestedNextSection = if (!breakerMatchesCable) {
            PueAmpacityTable.nextStandardSection(
                currentSectionMm2 = finalSection,
                material = input.material,
                loadedCores = loadedCores
            )
        } else {
            null
        }

        // WARN-03: N_каб > 12
        val bundleExceeds12 = input.cableCount > PueAmpacityTable.MAX_BUNDLE_TABLE_COUNT

        // WARN-04: Стационарная скрытая прокладка < 1,5 мм² (Cu) или < 16 мм² (Al)
        val mechanicalWarningMinSection = if (
            input.layingMethod == LayingMethod.HIDDEN &&
            finalSection < input.material.minHiddenSectionMm2 - 1e-9
        ) {
            input.material.minHiddenSectionMm2
        } else {
            null
        }

        return CalculationOutcome.Success(
            recommendedSectionMm2 = finalSection,
            calculatedCurrentAmps = currentAmps,
            basePueCurrentAmps = basePueCurrentAmps,
            ktFactor = kt,
            knFactor = kn,
            combinedFactor = combinedFactor,
            equivalentCurrentAmps = equivalentCurrentAmps,
            allowableCurrentAmps = finalAllowableCurrentAmps,
            sectionByVoltageDropMm2 = sectionByDropMm2,
            sectionByHeatingMm2 = sectionByHeatingMm2,
            limitingCriterion = limitingCriterion,
            calculatedCoreTempC = finalCoreTempC,
            effectiveResistivity = finalRho,
            actualVoltageDropVolts = actualDrop.totalVolts,
            actualVoltageDropPercent = actualDropPercent,
            maxAllowedVoltageDropPercent = maxDropPercent,
            isWithinVoltageDropLimit = isWithinDropLimit,
            inductanceApplied = actualDrop.inductanceUsed,
            reactiveDropVolts = actualDrop.reactiveVolts,
            reactiveDropSharePercent = reactiveSharePercent,
            recommendedBreakerAmps = displayBreaker,
            breakerMatchesCable = breakerMatchesCable,
            suggestedNextSectionMm2 = suggestedNextSection,
            bundleCountExceeds12Warning = bundleExceeds12,
            mechanicalStrengthMinSectionMm2 = mechanicalWarningMinSection,
            isManuallySteppedUp = isManuallySteppedUp,
            lineLengthMeters = length,
            voltageVolts = voltage
        )
    }

    private fun computeCoreTemperatureC(
        mode: ResistivityTempMode,
        ambientTempC: Double,
        maxCoreTempC: Double,
        currentAmps: Double,
        allowableCurrentAmps: Double
    ): Double {
        return when (mode) {
            ResistivityTempMode.COLD_20 -> PueAmpacityTable.REFERENCE_RHO_TEMP_C
            ResistivityTempMode.CONSERVATIVE -> maxCoreTempC
            ResistivityTempMode.REFINED -> {
                val loadRatio = if (allowableCurrentAmps > 1e-9) {
                    (currentAmps / allowableCurrentAmps).coerceAtMost(1.0)
                } else {
                    1.0
                }
                ambientTempC + (maxCoreTempC - ambientTempC) * loadRatio * loadRatio
            }
        }
    }

    private fun computeRhoAtTemp(material: ConductorMaterial, coreTempC: Double): Double {
        return material.resistivity20 * (1.0 + material.tempCoeffAlpha * (coreTempC - PueAmpacityTable.REFERENCE_RHO_TEMP_C))
    }

    private data class VoltageDropResult(
        val activeVolts: Double,
        val reactiveVolts: Double,
        val totalVolts: Double,
        val inductanceUsed: Boolean
    )

    private fun computeVoltageDrop(
        networkType: NetworkType,
        phaseFactor: Double,
        rhoT: Double,
        lengthMeters: Double,
        currentAmps: Double,
        cosPhi: Double,
        sinPhi: Double,
        x0PerMeter: Double,
        sectionMm2: Double
    ): VoltageDropResult {
        if (networkType == NetworkType.DC) {
            val active = (2.0 * rhoT * lengthMeters * currentAmps) / sectionMm2
            return VoltageDropResult(
                activeVolts = active,
                reactiveVolts = 0.0,
                totalVolts = active,
                inductanceUsed = false
            )
        }

        val activePerPhase = (rhoT * lengthMeters / sectionMm2) * cosPhi
        val activeVolts = phaseFactor * currentAmps * activePerPhase

        val useInductance = sectionMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2 - 1e-9
        val reactiveVolts = if (useInductance) {
            phaseFactor * currentAmps * (x0PerMeter * lengthMeters * sinPhi)
        } else {
            0.0
        }

        return VoltageDropResult(
            activeVolts = activeVolts,
            reactiveVolts = reactiveVolts,
            totalVolts = activeVolts + reactiveVolts,
            inductanceUsed = useInductance
        )
    }
}

package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CalculationRepository
import com.example.data.CalculationResult
import com.example.data.PueAmpacityEntity
import com.example.data.PueBundleFactorEntity
import com.example.data.PueDatabaseSeeder
import com.example.data.PueTempFactorEntity
import com.example.data.ThemePreferencesRepository
import com.example.domain.CableInput
import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.FormatUtils
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.LimitingCriterion
import com.example.domain.LoadInputMode
import com.example.domain.NetworkType
import com.example.domain.PowerUnit
import com.example.domain.PueAmpacityTable
import com.example.domain.PueAmpacityTable.ampsFor
import com.example.domain.PueTableRow
import com.example.domain.ResistivityTempMode
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.sqrt

enum class InputFieldKey {
    VOLTAGE,
    POWER,
    COS_PHI,
    CURRENT,
    LENGTH,
    VOLTAGE_DROP,
    CABLE_COUNT,
    FREQUENCY
}

enum class FieldValidationError {
    REQUIRED,
    INVALID_NUMBER,
    MUST_BE_POSITIVE,
    COS_PHI_RANGE,
    VOLTAGE_DROP_RANGE,
    CABLE_COUNT_MIN
}

data class CorrectionFactorsResult(
    val kt: Double,
    val kn: Double,
    val combined: Double,
    val equivalentCurrentAmps: Double
)

data class ThermalResistivityResult(
    val coreTempC: Double,
    val rhoT: Double
)

sealed interface VoltageDropSelectionResult {
    data class Selected(val sectionMm2: Double) : VoltageDropSelectionResult
    data class ExceedsMax(val requiredSectionMm2: Double) : VoltageDropSelectionResult
    data class InductiveLimit(
        val dropAt240Volts: Double,
        val dropAt240Percent: Double,
        val reactiveDropVolts: Double,
        val allowedDropVolts: Double
    ) : VoltageDropSelectionResult
}

data class CalculatorUiState(
    // Основной блок (IN-01..IN-09)
    val networkType: NetworkType = NetworkType.AC_1P,
    val voltageInput: String = "220",
    val loadInputMode: LoadInputMode = LoadInputMode.POWER,
    val powerInput: String = "",
    val powerUnit: PowerUnit = PowerUnit.KW,
    val cosPhiInput: String = "0,95",
    val currentInput: String = "",
    val lengthInput: String = "",
    val maxVoltageDropInput: String = "5",
    val material: ConductorMaterial = ConductorMaterial.COPPER,
    val layingMethod: LayingMethod = LayingMethod.OPEN,
    // Блок доп. условий прокладки (IN-10..IN-14)
    val ambientTempC: Int = LayingMethod.OPEN.defaultAmbientTempC,
    val cableCountInput: String = "1",
    val insulationType: InsulationType = InsulationType.PVC_RUBBER_70,
    val resistivityTempMode: ResistivityTempMode = ResistivityTempMode.CONSERVATIVE,
    val frequencyInput: String = "50",
    val advancedSectionExpanded: Boolean = false,
    // Шаг вверх и состояние валидации / результата
    val minSectionOverrideMm2: Double? = null,
    val touchedFields: Set<InputFieldKey> = emptySet(),
    val fieldErrors: Map<InputFieldKey, FieldValidationError> = emptyMap(),
    val outcome: CalculationOutcome = CalculationOutcome.AwaitingInput
) {
    val hasCustomAdvancedConditions: Boolean
        get() = ambientTempC != layingMethod.defaultAmbientTempC ||
            cableCountInput.trim() != "1" ||
            insulationType != InsulationType.PVC_RUBBER_70 ||
            resistivityTempMode != ResistivityTempMode.CONSERVATIVE ||
            (networkType != NetworkType.DC && frequencyInput.trim() != "50")
}

/**
 * ViewModel модуля расчёта сечения проводника (FR-CALC-01..FR-CALC-04).
 * Выполняет автоматический реактивный перерасчёт при любом изменении состояния входных полей.
 */
class CalculationViewModel(
    private val calculationRepository: CalculationRepository? = null,
    private val themePreferencesRepository: ThemePreferencesRepository? = null
) : ViewModel() {

    private val _inputState = MutableStateFlow(CalculatorUiState())

    /**
     * Реактивный поток состояния формы и результата:
     * при каждом изменении любого входного поля автоматически выполняются валидация и расчёт FR-CALC-02.
     */
    val calcState: StateFlow<CalculatorUiState> = _inputState
        .map { draft -> validateAndCalculate(draft) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = validateAndCalculate(CalculatorUiState())
        )

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = (themePreferencesRepository?.themeModeFlow ?: flowOf(ThemeMode.SYSTEM))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeMode.SYSTEM
        )

    val allHistory: StateFlow<List<CalculationResult>> =
        (calculationRepository?.historyFlow ?: flowOf(emptyList()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val filteredHistory: StateFlow<List<CalculationResult>> = combine(
        allHistory,
        _historySearchQuery
    ) { items, query ->
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            items
        } else {
            items.filter { item ->
                item.label.lowercase().contains(trimmed) ||
                    item.materialName.lowercase().contains(trimmed) ||
                    item.networkTypeName.lowercase().contains(trimmed) ||
                    FormatUtils.formatSection(item.recommendedSectionMm2).contains(trimmed) ||
                    (item.materialName == ConductorMaterial.COPPER.name && "медь".contains(trimmed)) ||
                    (item.materialName == ConductorMaterial.ALUMINUM.name && "алюминий".contains(trimmed)) ||
                    (item.layingMethodName == LayingMethod.GROUND.name && "земл".contains(trimmed))
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    // --- Встроенный справочник ПУЭ из Room через CalculationRepository ---

    val pueAmpacityEntities: StateFlow<List<PueAmpacityEntity>> =
        (calculationRepository?.observeAllAmpacity() ?: flowOf(PueDatabaseSeeder.buildAmpacitySeed()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val pueTempFactors: StateFlow<List<PueTempFactorEntity>> =
        (calculationRepository?.observeAllTempFactors() ?: flowOf(PueDatabaseSeeder.buildTempFactorsSeed()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val pueBundleFactors: StateFlow<List<PueBundleFactorEntity>> =
        (calculationRepository?.observeBundleFactors() ?: flowOf(PueDatabaseSeeder.buildBundleFactorsSeed()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    init {
        calculationRepository?.let { repo ->
            viewModelScope.launch {
                repo.ensurePueReferenceSeeded()
            }
        }
    }

    // =========================================================================
    // БИЗНЕС-ЛОГИКА РАСЧЁТА ПО ТЗ (FR-CALC-02: Шаги 1–5)
    // =========================================================================

    /**
     * Шаг 1. Определение расчётного тока нагрузки I (А).
     * - При вводе по току (IN-05) возвращает введённое значение I.
     * - При вводе по мощности (IN-04a): переводит кВт -> Вт и вычисляет I для DC, AC 1ф или AC 3ф.
     */
    fun calculateLoadCurrent(
        networkType: NetworkType,
        voltageVolts: Double,
        loadInputMode: LoadInputMode,
        powerValue: Double?,
        powerUnit: PowerUnit,
        cosPhi: Double,
        directCurrentAmps: Double?
    ): Double? {
        if (voltageVolts <= 0.0) return null
        return when (loadInputMode) {
            LoadInputMode.CURRENT -> {
                if (directCurrentAmps == null || directCurrentAmps <= 0.0) null else directCurrentAmps
            }
            LoadInputMode.POWER -> {
                if (powerValue == null || powerValue <= 0.0) return null
                val powerWatts = powerValue * powerUnit.multiplierToWatts
                when (networkType) {
                    NetworkType.DC -> powerWatts / voltageVolts
                    NetworkType.AC_1P -> {
                        if (cosPhi <= 0.0 || cosPhi > 1.0) null else powerWatts / (voltageVolts * cosPhi)
                    }
                    NetworkType.AC_3P -> {
                        if (cosPhi <= 0.0 || cosPhi > 1.0) null else powerWatts / (SQRT_3 * voltageVolts * cosPhi)
                    }
                }
            }
        }
    }

    /**
     * Шаг 2а. Расчёт поправочных коэффициентов Kt (ПУЭ 1.3.3), Kn (ПУЭ 1.3.26),
     * результирующего K_попр = Kt * Kn и эквивалентного табличного тока I_экв = I / K_попр.
     * Возвращает null при T_окр >= T_жилы.макс (ERR-02).
     */
    fun calculateCorrectionFactors(
        layingMethod: LayingMethod,
        ambientTempC: Int,
        insulationType: InsulationType,
        cableCount: Int,
        loadCurrentAmps: Double
    ): CorrectionFactorsResult? {
        val kt = PueAmpacityTable.getKtFactor(layingMethod, ambientTempC, insulationType) ?: return null
        val kn = PueAmpacityTable.getKnFactor(layingMethod, cableCount)
        val combined = kt * kn
        val equivalentCurrent = loadCurrentAmps / combined
        return CorrectionFactorsResult(
            kt = kt,
            kn = kn,
            combined = combined,
            equivalentCurrentAmps = equivalentCurrent
        )
    }

    /**
     * Шаг 2б. Подбор минимального стандартного сечения по длительно допустимому току нагрева S_I (мм²).
     */
    fun selectSectionByHeating(
        equivalentCurrentAmps: Double,
        material: ConductorMaterial,
        layingMethod: LayingMethod,
        loadedCores: Int
    ): PueTableRow? {
        return PueAmpacityTable.findMinSectionForEquivalentCurrent(
            equivalentCurrentAmps = equivalentCurrentAmps,
            material = material,
            layingMethod = layingMethod,
            loadedCores = loadedCores
        )
    }

    /**
     * Шаг 3. Расчёт температуры жилы T_расч и удельного сопротивления ρ_T (Ом·мм²/м).
     */
    fun calculateThermalResistivity(
        mode: ResistivityTempMode,
        material: ConductorMaterial,
        ambientTempC: Double,
        maxCoreTempC: Double,
        loadCurrentAmps: Double,
        allowableCurrentAmps: Double
    ): ThermalResistivityResult {
        val coreTempC = when (mode) {
            ResistivityTempMode.COLD_20 -> PueAmpacityTable.REFERENCE_RHO_TEMP_C
            ResistivityTempMode.CONSERVATIVE -> maxCoreTempC
            ResistivityTempMode.REFINED -> {
                val loadRatio = if (allowableCurrentAmps > 1e-9) {
                    (loadCurrentAmps / allowableCurrentAmps).coerceAtMost(1.0)
                } else {
                    1.0
                }
                ambientTempC + (maxCoreTempC - ambientTempC) * loadRatio * loadRatio
            }
        }
        val rhoT = material.resistivity20 *
            (1.0 + material.tempCoeffAlpha * (coreTempC - PueAmpacityTable.REFERENCE_RHO_TEMP_C))
        return ThermalResistivityResult(coreTempC = coreTempC, rhoT = rhoT)
    }

    /**
     * Шаг 4. Расчёт и подбор минимального сечения по допустимой потере напряжения S_ΔU (мм²).
     * Для AC при S >= 35 мм² выполняет итеративный подбор с учётом индуктивного сопротивления X0.
     */
    fun selectSectionByVoltageDrop(
        input: CableInput,
        loadCurrentAmps: Double,
        cosPhi: Double,
        rhoT: Double,
        sectionByHeatingMm2: Double
    ): VoltageDropSelectionResult {
        val allowedDropVolts = input.voltageVolts * (input.maxVoltageDropPercent / 100.0)
        val phaseFactor = phaseFactorFor(input.networkType)
        val sinPhi = sinPhiFor(input.networkType, cosPhi)
        val x0PerMeter = inductancePerMeter(input.networkType, input.frequencyHz)

        val preliminaryActiveSectionMm2 = if (input.networkType == NetworkType.DC) {
            (2.0 * rhoT * input.lengthMeters * loadCurrentAmps) / allowedDropVolts
        } else {
            (phaseFactor * rhoT * input.lengthMeters * loadCurrentAmps * cosPhi) / allowedDropVolts
        }

        val needsInductiveEvaluation = input.networkType != NetworkType.DC &&
            (preliminaryActiveSectionMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2 ||
                sectionByHeatingMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2)

        if (!needsInductiveEvaluation) {
            return if (preliminaryActiveSectionMm2 > 240.0) {
                VoltageDropSelectionResult.ExceedsMax(preliminaryActiveSectionMm2)
            } else {
                VoltageDropSelectionResult.Selected(preliminaryActiveSectionMm2)
            }
        }

        val candidates = PueAmpacityTable.getRows(input.material, input.networkType.loadedCores)
            .filter { it.sectionMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2 }

        val matched = candidates.firstOrNull { candidate ->
            val drop = computeVoltageDrop(
                networkType = input.networkType,
                phaseFactor = phaseFactor,
                rhoT = rhoT,
                lengthMeters = input.lengthMeters,
                currentAmps = loadCurrentAmps,
                cosPhi = cosPhi,
                sinPhi = sinPhi,
                x0PerMeter = x0PerMeter,
                sectionMm2 = candidate.sectionMm2
            )
            drop.totalVolts <= allowedDropVolts + 1e-9
        }

        if (matched != null) {
            return VoltageDropSelectionResult.Selected(matched.sectionMm2)
        }

        val drop240 = computeVoltageDrop(
            networkType = input.networkType,
            phaseFactor = phaseFactor,
            rhoT = rhoT,
            lengthMeters = input.lengthMeters,
            currentAmps = loadCurrentAmps,
            cosPhi = cosPhi,
            sinPhi = sinPhi,
            x0PerMeter = x0PerMeter,
            sectionMm2 = 240.0
        )
        return if (drop240.activeVolts <= allowedDropVolts + 1e-9 || drop240.reactiveVolts >= allowedDropVolts) {
            VoltageDropSelectionResult.InductiveLimit(
                dropAt240Volts = drop240.totalVolts,
                dropAt240Percent = (drop240.totalVolts / input.voltageVolts) * 100.0,
                reactiveDropVolts = drop240.reactiveVolts,
                allowedDropVolts = allowedDropVolts
            )
        } else {
            VoltageDropSelectionResult.ExceedsMax(preliminaryActiveSectionMm2)
        }
    }

    /**
     * Полный сквозной расчёт (Шаги 1–5 FR-CALC-02 + граничные условия FR-CALC-04).
     */
    fun performCalculation(input: CableInput): CalculationOutcome {
        if (input.voltageVolts <= 0.0 || input.lengthMeters <= 0.0 ||
            input.maxVoltageDropPercent <= 0.0 || input.maxVoltageDropPercent >= 100.0 ||
            input.cableCount < 1
        ) {
            return CalculationOutcome.ValidationError
        }
        if (input.networkType != NetworkType.DC && input.frequencyHz <= 0.0) {
            return CalculationOutcome.ValidationError
        }

        val cosPhi = if (input.networkType == NetworkType.DC) 1.0 else input.cosPhi
        if (cosPhi <= 0.0 || cosPhi > 1.0) {
            return CalculationOutcome.ValidationError
        }

        val maxCoreTemp = input.insulationType.maxCoreTempC
        if (input.ambientTempC >= maxCoreTemp) {
            return CalculationOutcome.AmbientOverheatError(input.ambientTempC, maxCoreTemp)
        }

        // Шаг 1: Ток нагрузки I
        val loadCurrent = calculateLoadCurrent(
            networkType = input.networkType,
            voltageVolts = input.voltageVolts,
            loadInputMode = input.loadInputMode,
            powerValue = input.powerValue,
            powerUnit = input.powerUnit,
            cosPhi = cosPhi,
            directCurrentAmps = input.directCurrentAmps
        ) ?: return CalculationOutcome.ValidationError

        // Шаг 2а: Поправочные коэффициенты Kt, Kn и I_экв
        val factors = calculateCorrectionFactors(
            layingMethod = input.layingMethod,
            ambientTempC = input.ambientTempC,
            insulationType = input.insulationType,
            cableCount = input.cableCount,
            loadCurrentAmps = loadCurrent
        ) ?: return CalculationOutcome.AmbientOverheatError(input.ambientTempC, maxCoreTemp)

        val loadedCores = input.networkType.loadedCores
        val maxPue240 = PueAmpacityTable.getMaxAllowableBaseCurrent(
            material = input.material,
            layingMethod = input.layingMethod,
            loadedCores = loadedCores
        )

        // Шаг 2б: Выбор сечения по нагреву S_I
        val heatingRow = selectSectionByHeating(
            equivalentCurrentAmps = factors.equivalentCurrentAmps,
            material = input.material,
            layingMethod = input.layingMethod,
            loadedCores = loadedCores
        )
        if (heatingRow == null) {
            val conservativeRho = calculateThermalResistivity(
                mode = ResistivityTempMode.CONSERVATIVE,
                material = input.material,
                ambientTempC = input.ambientTempC.toDouble(),
                maxCoreTempC = maxCoreTemp.toDouble(),
                loadCurrentAmps = loadCurrent,
                allowableCurrentAmps = maxPue240 * factors.combined
            ).rhoT
            val allowedDropV = input.voltageVolts * (input.maxVoltageDropPercent / 100.0)
            val approxDropS = (phaseFactorFor(input.networkType) * conservativeRho * input.lengthMeters * loadCurrent * cosPhi) / allowedDropV
            return CalculationOutcome.ExceedsMaxSection(
                calculatedCurrentAmps = loadCurrent,
                equivalentCurrentAmps = factors.equivalentCurrentAmps,
                requiredSectionByDropMm2 = approxDropS,
                maxPueAmpsFor240 = maxPue240,
                combinedFactor = factors.combined
            )
        }

        // Шаг 3: Корректировка удельного сопротивления ρ_T
        val step3Thermal = calculateThermalResistivity(
            mode = input.resistivityTempMode,
            material = input.material,
            ambientTempC = input.ambientTempC.toDouble(),
            maxCoreTempC = maxCoreTemp.toDouble(),
            loadCurrentAmps = loadCurrent,
            allowableCurrentAmps = heatingRow.ampsFor(input.layingMethod) * factors.combined
        )

        // Шаг 4: Выбор сечения по падению напряжения S_ΔU
        val dropSelection = selectSectionByVoltageDrop(
            input = input,
            loadCurrentAmps = loadCurrent,
            cosPhi = cosPhi,
            rhoT = step3Thermal.rhoT,
            sectionByHeatingMm2 = heatingRow.sectionMm2
        )
        val sectionByDropMm2 = when (dropSelection) {
            is VoltageDropSelectionResult.Selected -> dropSelection.sectionMm2
            is VoltageDropSelectionResult.ExceedsMax -> {
                return CalculationOutcome.ExceedsMaxSection(
                    calculatedCurrentAmps = loadCurrent,
                    equivalentCurrentAmps = factors.equivalentCurrentAmps,
                    requiredSectionByDropMm2 = dropSelection.requiredSectionMm2,
                    maxPueAmpsFor240 = maxPue240,
                    combinedFactor = factors.combined
                )
            }
            is VoltageDropSelectionResult.InductiveLimit -> {
                return CalculationOutcome.InductiveLimitExceeded(
                    calculatedCurrentAmps = loadCurrent,
                    dropAt240Volts = dropSelection.dropAt240Volts,
                    dropAt240Percent = dropSelection.dropAt240Percent,
                    reactiveDropVolts = dropSelection.reactiveDropVolts,
                    allowedDropVolts = dropSelection.allowedDropVolts,
                    maxAllowedPercent = input.maxVoltageDropPercent
                )
            }
        }

        // Шаг 5: Итоговый выбор S_итог и расчёт выходных показателей
        val autoRequired = max(sectionByDropMm2, heatingRow.sectionMm2)
        val autoRow = PueAmpacityTable.roundUpToStandardSection(autoRequired, input.material, loadedCores)
            ?: return CalculationOutcome.ExceedsMaxSection(
                calculatedCurrentAmps = loadCurrent,
                equivalentCurrentAmps = factors.equivalentCurrentAmps,
                requiredSectionByDropMm2 = sectionByDropMm2,
                maxPueAmpsFor240 = maxPue240,
                combinedFactor = factors.combined
            )

        val overrideTarget = input.minSectionOverrideMm2
        val effectiveTarget = if (overrideTarget != null && overrideTarget > autoRow.sectionMm2) {
            overrideTarget
        } else {
            autoRow.sectionMm2
        }
        val finalRow = PueAmpacityTable.roundUpToStandardSection(effectiveTarget, input.material, loadedCores)
            ?: return CalculationOutcome.ExceedsMaxSection(
                calculatedCurrentAmps = loadCurrent,
                equivalentCurrentAmps = factors.equivalentCurrentAmps,
                requiredSectionByDropMm2 = sectionByDropMm2,
                maxPueAmpsFor240 = maxPue240,
                combinedFactor = factors.combined
            )

        val isManuallySteppedUp = overrideTarget != null && finalRow.sectionMm2 > autoRow.sectionMm2
        val limitingCriterion = when {
            isManuallySteppedUp -> LimitingCriterion.MANUAL_STEP_UP
            sectionByDropMm2 > heatingRow.sectionMm2 -> LimitingCriterion.VOLTAGE_DROP
            else -> LimitingCriterion.HEATING_PUE
        }

        val finalSection = finalRow.sectionMm2
        val basePueAmps = finalRow.ampsFor(input.layingMethod)
        val finalAllowableAmps = basePueAmps * factors.combined

        // Однократный пересчёт T_расч и ρ_T под S_итог для режима «Уточнённый»
        val finalThermal = if (input.resistivityTempMode == ResistivityTempMode.REFINED) {
            calculateThermalResistivity(
                mode = ResistivityTempMode.REFINED,
                material = input.material,
                ambientTempC = input.ambientTempC.toDouble(),
                maxCoreTempC = maxCoreTemp.toDouble(),
                loadCurrentAmps = loadCurrent,
                allowableCurrentAmps = finalAllowableAmps
            )
        } else {
            step3Thermal
        }

        val actualDrop = computeVoltageDrop(
            networkType = input.networkType,
            phaseFactor = phaseFactorFor(input.networkType),
            rhoT = finalThermal.rhoT,
            lengthMeters = input.lengthMeters,
            currentAmps = loadCurrent,
            cosPhi = cosPhi,
            sinPhi = sinPhiFor(input.networkType, cosPhi),
            x0PerMeter = inductancePerMeter(input.networkType, input.frequencyHz),
            sectionMm2 = finalSection
        )
        val actualDropPercent = (actualDrop.totalVolts / input.voltageVolts) * 100.0
        val reactiveSharePercent = if (actualDrop.inductanceUsed && actualDrop.totalVolts > 1e-9) {
            (actualDrop.reactiveVolts / actualDrop.totalVolts) * 100.0
        } else {
            0.0
        }

        // Подбор автомата защиты I <= I_н <= I_доп.факт
        val exactBreaker = PueAmpacityTable.STANDARD_BREAKERS_AMPS.firstOrNull { nominal ->
            nominal.toDouble() >= loadCurrent - 1e-6 && nominal.toDouble() <= finalAllowableAmps + 1e-6
        }
        val nearestBreakerAboveLoad = PueAmpacityTable.STANDARD_BREAKERS_AMPS.firstOrNull { nominal ->
            nominal.toDouble() >= loadCurrent - 1e-6
        }
        val breakerMatchesCable = exactBreaker != null
        val suggestedNext = if (!breakerMatchesCable) {
            PueAmpacityTable.nextStandardSection(finalSection, input.material, loadedCores)
        } else {
            null
        }

        val mechWarningMin = if (
            input.layingMethod == LayingMethod.HIDDEN &&
            finalSection < input.material.minHiddenSectionMm2 - 1e-9
        ) {
            input.material.minHiddenSectionMm2
        } else {
            null
        }

        return CalculationOutcome.Success(
            recommendedSectionMm2 = finalSection,
            calculatedCurrentAmps = loadCurrent,
            basePueCurrentAmps = basePueAmps,
            ktFactor = factors.kt,
            knFactor = factors.kn,
            combinedFactor = factors.combined,
            equivalentCurrentAmps = factors.equivalentCurrentAmps,
            allowableCurrentAmps = finalAllowableAmps,
            sectionByVoltageDropMm2 = sectionByDropMm2,
            sectionByHeatingMm2 = heatingRow.sectionMm2,
            limitingCriterion = limitingCriterion,
            calculatedCoreTempC = finalThermal.coreTempC,
            effectiveResistivity = finalThermal.rhoT,
            actualVoltageDropVolts = actualDrop.totalVolts,
            actualVoltageDropPercent = actualDropPercent,
            maxAllowedVoltageDropPercent = input.maxVoltageDropPercent,
            isWithinVoltageDropLimit = actualDropPercent <= input.maxVoltageDropPercent + 1e-9,
            inductanceApplied = actualDrop.inductanceUsed,
            reactiveDropVolts = actualDrop.reactiveVolts,
            reactiveDropSharePercent = reactiveSharePercent,
            recommendedBreakerAmps = exactBreaker ?: nearestBreakerAboveLoad,
            breakerMatchesCable = breakerMatchesCable,
            suggestedNextSectionMm2 = suggestedNext,
            bundleCountExceeds12Warning = input.cableCount > PueAmpacityTable.MAX_BUNDLE_TABLE_COUNT,
            mechanicalStrengthMinSectionMm2 = mechWarningMin,
            isManuallySteppedUp = isManuallySteppedUp,
            lineLengthMeters = input.lengthMeters,
            voltageVolts = input.voltageVolts
        )
    }

    // =========================================================================
    // ОБРАБОТЧИКИ ПОЛЕЙ ВВОДА (IN-01..IN-14) — ТРИГГЕРЯТ АВТОПЕРЕРАСЧЁТ
    // =========================================================================

    fun onNetworkTypeChanged(type: NetworkType) = updateInput { current ->
        val nextCosPhi = when {
            type == NetworkType.DC -> "1,0"
            current.networkType == NetworkType.DC -> "0,95"
            else -> current.cosPhiInput
        }
        current.copy(
            networkType = type,
            voltageInput = FormatUtils.formatSection(type.defaultVoltage),
            cosPhiInput = nextCosPhi,
            minSectionOverrideMm2 = null
        )
    }

    fun onVoltageChanged(raw: String) = updateInput { current ->
        current.copy(
            voltageInput = sanitizeDecimalInput(raw),
            touchedFields = current.touchedFields + InputFieldKey.VOLTAGE,
            minSectionOverrideMm2 = null
        )
    }

    fun onVoltagePresetSelected(volts: Int) = updateInput { current ->
        current.copy(
            voltageInput = volts.toString(),
            touchedFields = current.touchedFields + InputFieldKey.VOLTAGE,
            minSectionOverrideMm2 = null
        )
    }

    fun onLoadInputModeChanged(mode: LoadInputMode) = updateInput { current ->
        current.copy(loadInputMode = mode, minSectionOverrideMm2 = null)
    }

    fun onPowerChanged(raw: String) = updateInput { current ->
        current.copy(
            powerInput = sanitizeDecimalInput(raw),
            touchedFields = current.touchedFields + InputFieldKey.POWER,
            minSectionOverrideMm2 = null
        )
    }

    fun onPowerUnitChanged(unit: PowerUnit) = updateInput { current ->
        current.copy(powerUnit = unit, minSectionOverrideMm2 = null)
    }

    fun onCosPhiChanged(raw: String) {
        if (_inputState.value.networkType == NetworkType.DC) return
        updateInput { current ->
            current.copy(
                cosPhiInput = sanitizeDecimalInput(raw),
                touchedFields = current.touchedFields + InputFieldKey.COS_PHI,
                minSectionOverrideMm2 = null
            )
        }
    }

    fun onCurrentChanged(raw: String) = updateInput { current ->
        current.copy(
            currentInput = sanitizeDecimalInput(raw),
            touchedFields = current.touchedFields + InputFieldKey.CURRENT,
            minSectionOverrideMm2 = null
        )
    }

    fun onLengthChanged(raw: String) = updateInput { current ->
        current.copy(
            lengthInput = sanitizeDecimalInput(raw),
            touchedFields = current.touchedFields + InputFieldKey.LENGTH,
            minSectionOverrideMm2 = null
        )
    }

    fun onMaxVoltageDropChanged(raw: String) = updateInput { current ->
        current.copy(
            maxVoltageDropInput = sanitizeDecimalInput(raw),
            touchedFields = current.touchedFields + InputFieldKey.VOLTAGE_DROP,
            minSectionOverrideMm2 = null
        )
    }

    fun onVoltageDropPresetSelected(percent: Int) = updateInput { current ->
        current.copy(
            maxVoltageDropInput = percent.toString(),
            touchedFields = current.touchedFields + InputFieldKey.VOLTAGE_DROP,
            minSectionOverrideMm2 = null
        )
    }

    fun onMaterialChanged(material: ConductorMaterial) = updateInput { current ->
        current.copy(material = material, minSectionOverrideMm2 = null)
    }

    fun onLayingMethodChanged(method: LayingMethod) = updateInput { current ->
        current.copy(
            layingMethod = method,
            ambientTempC = method.defaultAmbientTempC,
            minSectionOverrideMm2 = null
        )
    }

    fun onToggleAdvancedSection() = updateInput { current ->
        current.copy(advancedSectionExpanded = !current.advancedSectionExpanded)
    }

    fun onAmbientTempChanged(tempC: Int) = updateInput { current ->
        current.copy(ambientTempC = tempC, minSectionOverrideMm2 = null)
    }

    fun onCableCountChanged(raw: String) = updateInput { current ->
        current.copy(
            cableCountInput = raw.filter { it.isDigit() }.take(3),
            touchedFields = current.touchedFields + InputFieldKey.CABLE_COUNT,
            minSectionOverrideMm2 = null
        )
    }

    fun onCableCountDelta(delta: Int) {
        val currentVal = _inputState.value.cableCountInput.toIntOrNull() ?: 1
        onCableCountChanged((currentVal + delta).coerceIn(1, 50).toString())
    }

    fun onInsulationTypeChanged(type: InsulationType) = updateInput { current ->
        current.copy(insulationType = type, minSectionOverrideMm2 = null)
    }

    fun onResistivityTempModeChanged(mode: ResistivityTempMode) = updateInput { current ->
        current.copy(resistivityTempMode = mode, minSectionOverrideMm2 = null)
    }

    fun onFrequencyChanged(raw: String) = updateInput { current ->
        current.copy(
            frequencyInput = sanitizeDecimalInput(raw),
            touchedFields = current.touchedFields + InputFieldKey.FREQUENCY,
            minSectionOverrideMm2 = null
        )
    }

    fun onStepUpSection(targetSectionMm2: Double) = updateInput { current ->
        current.copy(minSectionOverrideMm2 = targetSectionMm2)
    }

    fun onClearSectionOverride() = updateInput { current ->
        current.copy(minSectionOverrideMm2 = null)
    }

    fun applyQuickPreset(
        networkType: NetworkType,
        voltage: String,
        power: String,
        powerUnit: PowerUnit,
        cosPhi: String,
        length: String,
        maxDrop: String,
        material: ConductorMaterial,
        layingMethod: LayingMethod,
        ambientTempC: Int = layingMethod.defaultAmbientTempC,
        cableCount: Int = 1
    ) = updateInput { current ->
        CalculatorUiState(
            networkType = networkType,
            voltageInput = voltage,
            loadInputMode = LoadInputMode.POWER,
            powerInput = power,
            powerUnit = powerUnit,
            cosPhiInput = if (networkType == NetworkType.DC) "1,0" else cosPhi,
            currentInput = "",
            lengthInput = length,
            maxVoltageDropInput = maxDrop,
            material = material,
            layingMethod = layingMethod,
            ambientTempC = ambientTempC,
            cableCountInput = cableCount.toString(),
            insulationType = InsulationType.PVC_RUBBER_70,
            resistivityTempMode = ResistivityTempMode.CONSERVATIVE,
            frequencyInput = "50",
            advancedSectionExpanded = current.advancedSectionExpanded,
            minSectionOverrideMm2 = null,
            touchedFields = InputFieldKey.entries.toSet()
        )
    }

    fun resetToDefaults() {
        _inputState.value = CalculatorUiState()
    }

    // --- История и тема ---

    fun onHistorySearchChanged(query: String) {
        _historySearchQuery.value = query
    }

    fun saveCurrentCalculation(userLabel: String) {
        val repo = calculationRepository ?: return
        val state = calcState.value
        val result = state.outcome as? CalculationOutcome.Success ?: return
        val voltage = FormatUtils.parseDecimalInput(state.voltageInput) ?: return
        val length = FormatUtils.parseDecimalInput(state.lengthInput) ?: return
        val maxDrop = FormatUtils.parseDecimalInput(state.maxVoltageDropInput) ?: return
        val cosPhi = if (state.networkType == NetworkType.DC) 1.0 else (FormatUtils.parseDecimalInput(state.cosPhiInput) ?: 0.95)
        val power = FormatUtils.parseDecimalInput(state.powerInput)
        val directCurrent = FormatUtils.parseDecimalInput(state.currentInput)
        val cableCount = state.cableCountInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val frequency = FormatUtils.parseDecimalInput(state.frequencyInput) ?: 50.0

        val defaultLabel = buildString {
            append(state.networkType.shortLabel)
            append(" · ")
            if (state.loadInputMode == LoadInputMode.POWER && power != null) {
                append("${FormatUtils.formatSection(power)} ${state.powerUnit.symbol}")
            } else if (directCurrent != null) {
                append("${FormatUtils.formatSection(directCurrent)} А")
            }
            append(" · ${FormatUtils.formatSection(length)} м")
        }

        val entity = CalculationResult(
            label = userLabel.trim().ifEmpty { defaultLabel },
            timestampMillis = System.currentTimeMillis(),
            networkTypeName = state.networkType.name,
            voltageVolts = voltage,
            loadInputModeName = state.loadInputMode.name,
            powerValue = power,
            powerUnitName = state.powerUnit.name,
            cosPhi = cosPhi,
            directCurrentAmps = directCurrent,
            lengthMeters = length,
            maxVoltageDropPercent = maxDrop,
            materialName = state.material.name,
            layingMethodName = state.layingMethod.name,
            ambientTempC = state.ambientTempC,
            cableCount = cableCount,
            insulationTypeName = state.insulationType.name,
            resistivityTempModeName = state.resistivityTempMode.name,
            frequencyHz = frequency,
            minSectionOverrideMm2 = state.minSectionOverrideMm2,
            recommendedSectionMm2 = result.recommendedSectionMm2,
            calculatedCurrentAmps = result.calculatedCurrentAmps,
            allowableCurrentAmps = result.allowableCurrentAmps,
            ktFactor = result.ktFactor,
            knFactor = result.knFactor,
            combinedFactor = result.combinedFactor,
            calculatedCoreTempC = result.calculatedCoreTempC,
            actualVoltageDropVolts = result.actualVoltageDropVolts,
            actualVoltageDropPercent = result.actualVoltageDropPercent,
            limitingCriterionName = result.limitingCriterion.name,
            recommendedBreakerAmps = result.recommendedBreakerAmps,
            breakerMatchesCable = result.breakerMatchesCable
        )
        viewModelScope.launch { repo.save(entity) }
    }

    fun loadFromHistory(item: CalculationResult) = updateInput {
        CalculatorUiState(
            networkType = NetworkType.entries.firstOrNull { it.name == item.networkTypeName } ?: NetworkType.AC_1P,
            voltageInput = FormatUtils.formatSection(item.voltageVolts),
            loadInputMode = LoadInputMode.entries.firstOrNull { it.name == item.loadInputModeName } ?: LoadInputMode.POWER,
            powerInput = item.powerValue?.let { FormatUtils.formatSection(it) }.orEmpty(),
            powerUnit = PowerUnit.entries.firstOrNull { it.name == item.powerUnitName } ?: PowerUnit.KW,
            cosPhiInput = FormatUtils.formatSection(item.cosPhi),
            currentInput = item.directCurrentAmps?.let { FormatUtils.formatSection(it) }.orEmpty(),
            lengthInput = FormatUtils.formatSection(item.lengthMeters),
            maxVoltageDropInput = FormatUtils.formatSection(item.maxVoltageDropPercent),
            material = ConductorMaterial.entries.firstOrNull { it.name == item.materialName } ?: ConductorMaterial.COPPER,
            layingMethod = LayingMethod.entries.firstOrNull { it.name == item.layingMethodName } ?: LayingMethod.OPEN,
            ambientTempC = item.ambientTempC,
            cableCountInput = item.cableCount.toString(),
            insulationType = InsulationType.entries.firstOrNull { it.name == item.insulationTypeName } ?: InsulationType.PVC_RUBBER_70,
            resistivityTempMode = ResistivityTempMode.entries.firstOrNull { it.name == item.resistivityTempModeName } ?: ResistivityTempMode.CONSERVATIVE,
            frequencyInput = FormatUtils.formatSection(item.frequencyHz),
            minSectionOverrideMm2 = item.minSectionOverrideMm2,
            touchedFields = InputFieldKey.entries.toSet()
        )
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { calculationRepository?.deleteById(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { calculationRepository?.clearAll() }
    }

    fun cycleThemeMode() {
        val repo = themePreferencesRepository ?: return
        val next = when (themeMode.value) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        viewModelScope.launch { repo.setThemeMode(next) }
    }

    // --- Вспомогательные методы валидации и физики ---

    private fun updateInput(transform: (CalculatorUiState) -> CalculatorUiState) {
        _inputState.update(transform)
    }

    private fun sanitizeDecimalInput(raw: String): String =
        raw.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }.take(12)

    private fun validateAndCalculate(state: CalculatorUiState): CalculatorUiState {
        val errors = mutableMapOf<InputFieldKey, FieldValidationError>()
        var hasUntouchedEmptyRequired = false

        fun validatePositive(key: InputFieldKey, raw: String): Double? {
            if (raw.trim().isEmpty()) {
                if (key in state.touchedFields) errors[key] = FieldValidationError.REQUIRED
                else hasUntouchedEmptyRequired = true
                return null
            }
            val parsed = FormatUtils.parseDecimalInput(raw)
            return when {
                parsed == null -> { errors[key] = FieldValidationError.INVALID_NUMBER; null }
                parsed <= 0.0 -> { errors[key] = FieldValidationError.MUST_BE_POSITIVE; null }
                else -> parsed
            }
        }

        val voltage = validatePositive(InputFieldKey.VOLTAGE, state.voltageInput)
        val length = validatePositive(InputFieldKey.LENGTH, state.lengthInput)

        val maxDrop = run {
            val raw = state.maxVoltageDropInput.trim()
            if (raw.isEmpty()) {
                if (InputFieldKey.VOLTAGE_DROP in state.touchedFields) errors[InputFieldKey.VOLTAGE_DROP] = FieldValidationError.REQUIRED
                else hasUntouchedEmptyRequired = true
                null
            } else {
                val parsed = FormatUtils.parseDecimalInput(raw)
                when {
                    parsed == null -> { errors[InputFieldKey.VOLTAGE_DROP] = FieldValidationError.INVALID_NUMBER; null }
                    parsed <= 0.0 || parsed >= 100.0 -> { errors[InputFieldKey.VOLTAGE_DROP] = FieldValidationError.VOLTAGE_DROP_RANGE; null }
                    else -> parsed
                }
            }
        }

        val cableCount = state.cableCountInput.trim().toIntOrNull()?.takeIf { it >= 1 }
        if (cableCount == null) errors[InputFieldKey.CABLE_COUNT] = FieldValidationError.CABLE_COUNT_MIN

        val frequencyHz = if (state.networkType == NetworkType.DC) 50.0 else validatePositive(InputFieldKey.FREQUENCY, state.frequencyInput)

        var cosPhiVal: Double? = 1.0
        if (state.networkType != NetworkType.DC) {
            val rawCos = state.cosPhiInput.trim()
            if (rawCos.isEmpty()) {
                if (state.loadInputMode == LoadInputMode.POWER) {
                    if (InputFieldKey.COS_PHI in state.touchedFields) errors[InputFieldKey.COS_PHI] = FieldValidationError.REQUIRED
                    else hasUntouchedEmptyRequired = true
                    cosPhiVal = null
                } else {
                    cosPhiVal = 0.95
                }
            } else {
                val parsed = FormatUtils.parseDecimalInput(rawCos)
                when {
                    parsed == null -> { errors[InputFieldKey.COS_PHI] = FieldValidationError.INVALID_NUMBER; cosPhiVal = null }
                    parsed <= 0.0 || parsed > 1.0 -> { errors[InputFieldKey.COS_PHI] = FieldValidationError.COS_PHI_RANGE; cosPhiVal = null }
                    else -> cosPhiVal = parsed
                }
            }
        }

        val powerVal = if (state.loadInputMode == LoadInputMode.POWER) validatePositive(InputFieldKey.POWER, state.powerInput) else null
        val directCurrentVal = if (state.loadInputMode == LoadInputMode.CURRENT) validatePositive(InputFieldKey.CURRENT, state.currentInput) else null

        val outcome = when {
            state.ambientTempC >= state.insulationType.maxCoreTempC -> {
                CalculationOutcome.AmbientOverheatError(state.ambientTempC, state.insulationType.maxCoreTempC)
            }
            errors.isNotEmpty() -> CalculationOutcome.ValidationError
            hasUntouchedEmptyRequired || voltage == null || length == null || maxDrop == null ||
                cableCount == null || frequencyHz == null || cosPhiVal == null -> CalculationOutcome.AwaitingInput
            state.loadInputMode == LoadInputMode.POWER && powerVal == null -> CalculationOutcome.AwaitingInput
            state.loadInputMode == LoadInputMode.CURRENT && directCurrentVal == null -> CalculationOutcome.AwaitingInput
            else -> performCalculation(
                CableInput(
                    networkType = state.networkType,
                    voltageVolts = voltage,
                    loadInputMode = state.loadInputMode,
                    powerValue = powerVal,
                    powerUnit = state.powerUnit,
                    cosPhi = cosPhiVal,
                    directCurrentAmps = directCurrentVal,
                    lengthMeters = length,
                    maxVoltageDropPercent = maxDrop,
                    material = state.material,
                    layingMethod = state.layingMethod,
                    ambientTempC = state.ambientTempC,
                    cableCount = cableCount,
                    insulationType = state.insulationType,
                    resistivityTempMode = state.resistivityTempMode,
                    frequencyHz = frequencyHz,
                    minSectionOverrideMm2 = state.minSectionOverrideMm2
                )
            )
        }

        return state.copy(fieldErrors = errors, outcome = outcome)
    }

    private fun phaseFactorFor(type: NetworkType): Double =
        if (type == NetworkType.AC_3P) SQRT_3 else 2.0

    private fun sinPhiFor(type: NetworkType, cosPhi: Double): Double =
        if (type == NetworkType.DC) 0.0 else sqrt(max(0.0, 1.0 - cosPhi * cosPhi))

    private fun inductancePerMeter(type: NetworkType, frequencyHz: Double): Double =
        if (type == NetworkType.DC) 0.0 else PueAmpacityTable.BASE_INDUCTANCE_X0_AT_50HZ * (frequencyHz / PueAmpacityTable.BASE_FREQUENCY_HZ)

    private data class VoltageDropBreakdown(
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
    ): VoltageDropBreakdown {
        if (networkType == NetworkType.DC) {
            val active = (2.0 * rhoT * lengthMeters * currentAmps) / sectionMm2
            return VoltageDropBreakdown(active, 0.0, active, inductanceUsed = false)
        }
        val activeVolts = phaseFactor * currentAmps * ((rhoT * lengthMeters / sectionMm2) * cosPhi)
        val useInductance = sectionMm2 >= PueAmpacityTable.INDUCTANCE_MIN_SECTION_MM2 - 1e-9
        val reactiveVolts = if (useInductance) phaseFactor * currentAmps * (x0PerMeter * lengthMeters * sinPhi) else 0.0
        return VoltageDropBreakdown(activeVolts, reactiveVolts, activeVolts + reactiveVolts, useInductance)
    }

    companion object {
        private val SQRT_3 = sqrt(3.0)
    }

    class Factory(
        private val calculationRepository: CalculationRepository,
        private val themePreferencesRepository: ThemePreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalculationViewModel(calculationRepository, themePreferencesRepository) as T
        }
    }
}

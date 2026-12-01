package com.example

import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.LoadInputMode
import com.example.domain.NetworkType
import com.example.domain.PowerUnit
import com.example.ui.CalculationViewModel
import com.example.ui.VoltageDropSelectionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CalculationViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun automaticRecalculation_updatesImmediatelyWhenInputFieldsChange() {
        val vm = CalculationViewModel()

        // Изначально ожидает ввода обязательных полей
        assertEquals(CalculationOutcome.AwaitingInput, vm.calcState.value.outcome)

        // Вводим сценарий TC-01 (AC 1ф, 220 В, 3.5 кВт, cos φ 0.95, 12 м, Cu, труба)
        vm.onPowerChanged("3,5")
        vm.onLengthChanged("12")
        vm.onLayingMethodChanged(LayingMethod.HIDDEN)

        val tc01 = vm.calcState.value.outcome as CalculationOutcome.Success
        assertEquals(1.5, tc01.recommendedSectionMm2, 1e-6)
        assertEquals(16.75, tc01.calculatedCurrentAmps, 0.05)
        assertEquals(5.33, tc01.actualVoltageDropVolts, 0.05)

        // Изменяем температуру и число кабелей -> автоматический перерасчёт по Kt и Kn
        vm.onAmbientTempChanged(35)
        vm.onCableCountChanged("3")
        val derated = vm.calcState.value.outcome as CalculationOutcome.Success
        assertEquals(0.88, derated.ktFactor, 1e-6)
        assertEquals(0.70, derated.knFactor, 1e-6)
        assertTrue(derated.recommendedSectionMm2 > 1.5)

        // Выбираем перегрев среды (+70°C при ПВХ 70°C) -> автоматический ERR-02
        vm.onAmbientTempChanged(70)
        assertTrue(vm.calcState.value.outcome is CalculationOutcome.AmbientOverheatError)
    }

    @Test
    fun frCalc02StepFunctions_workIndividuallyAndMatchSpec() {
        val vm = CalculationViewModel()

        // Шаг 1: Ток нагрузки AC 3ф (TC-05: 90 кВт, 380 В, cos φ 0.80)
        val current = vm.calculateLoadCurrent(
            networkType = NetworkType.AC_3P,
            voltageVolts = 380.0,
            loadInputMode = LoadInputMode.POWER,
            powerValue = 90.0,
            powerUnit = PowerUnit.KW,
            cosPhi = 0.80,
            directCurrentAmps = null
        )!!
        assertEquals(170.92, current, 0.05)

        // Шаг 2а: Поправочные коэффициенты (земля, +20°C -> Kt=0.94, N=2 -> Kn=0.90)
        val factors = vm.calculateCorrectionFactors(
            layingMethod = LayingMethod.GROUND,
            ambientTempC = 20,
            insulationType = InsulationType.PVC_RUBBER_70,
            cableCount = 2,
            loadCurrentAmps = current
        )!!
        assertEquals(0.846, factors.combined, 1e-4)
        assertEquals(202.03, factors.equivalentCurrentAmps, 0.05)

        // Шаг 2б: Сечение по нагреву (Al, земля, 3 жилы -> 120 мм² при 205 А)
        val heatingRow = vm.selectSectionByHeating(
            equivalentCurrentAmps = factors.equivalentCurrentAmps,
            material = ConductorMaterial.ALUMINUM,
            layingMethod = LayingMethod.GROUND,
            loadedCores = 3
        )
        assertNotNull(heatingRow)
        assertEquals(120.0, heatingRow!!.sectionMm2, 1e-6)

        // Шаг 3 + 4: Выбор по падению напряжения с X0 при 220 м
        val thermal = vm.calculateThermalResistivity(
            mode = com.example.domain.ResistivityTempMode.CONSERVATIVE,
            material = ConductorMaterial.ALUMINUM,
            ambientTempC = 20.0,
            maxCoreTempC = 70.0,
            loadCurrentAmps = current,
            allowableCurrentAmps = heatingRow.groundAmps * factors.combined
        )
        assertEquals(0.03364, thermal.rhoT, 1e-4)

        val dropSelection = vm.selectSectionByVoltageDrop(
            input = com.example.domain.CableInput(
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
                cableCount = 2
            ),
            loadCurrentAmps = current,
            cosPhi = 0.80,
            rhoT = thermal.rhoT,
            sectionByHeatingMm2 = heatingRow.sectionMm2
        )
        assertTrue(dropSelection is VoltageDropSelectionResult.Selected)
        assertEquals(120.0, (dropSelection as VoltageDropSelectionResult.Selected).sectionMm2, 1e-6)
    }

    @Test
    fun switchingNetworkAndLayingMethod_updatesDefaultVoltageCosPhiAndAmbientTemp() {
        val vm = CalculationViewModel()

        vm.onNetworkTypeChanged(NetworkType.DC)
        assertEquals("24", vm.calcState.value.voltageInput)
        assertEquals("1,0", vm.calcState.value.cosPhiInput)

        vm.onLayingMethodChanged(LayingMethod.GROUND)
        assertEquals(15, vm.calcState.value.ambientTempC)

        vm.onNetworkTypeChanged(NetworkType.AC_3P)
        assertEquals("380", vm.calcState.value.voltageInput)
        assertEquals("0,95", vm.calcState.value.cosPhiInput)
    }
}

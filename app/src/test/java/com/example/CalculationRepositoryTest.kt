package com.example

import com.example.data.CalculationDao
import com.example.data.CalculationRepository
import com.example.data.CalculationResult
import com.example.data.PueAmpacityEntity
import com.example.data.PueBundleFactorEntity
import com.example.data.PueReferenceDao
import com.example.data.PueTempFactorEntity
import com.example.domain.ConductorMaterial
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.NetworkType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Модульные тесты для CalculationRepository:
 * проверяют работу с историей расчётов (CalculationResult) и встроенным справочником ПУЭ.
 */
class CalculationRepositoryTest {

    private class FakeCalculationDao : CalculationDao {
        private val items = MutableStateFlow<List<CalculationResult>>(emptyList())
        private var nextId = 1L

        override fun observeAll(): Flow<List<CalculationResult>> =
            items.map { list -> list.sortedByDescending { it.timestampMillis } }

        override fun search(query: String): Flow<List<CalculationResult>> =
            items.map { list ->
                val q = query.lowercase()
                list.filter {
                    it.label.lowercase().contains(q) ||
                        it.materialName.lowercase().contains(q) ||
                        it.networkTypeName.lowercase().contains(q)
                }.sortedByDescending { it.timestampMillis }
            }

        override suspend fun getById(id: Long): CalculationResult? =
            items.value.firstOrNull { it.id == id }

        override suspend fun insert(result: CalculationResult): Long {
            val assignedId = if (result.id == 0L) nextId++ else result.id
            val stored = result.copy(id = assignedId)
            items.value = items.value.filterNot { it.id == assignedId } + stored
            return assignedId
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }

    private class FakePueReferenceDao : PueReferenceDao {
        private val ampacity = MutableStateFlow<List<PueAmpacityEntity>>(emptyList())
        private val tempFactors = MutableStateFlow<List<PueTempFactorEntity>>(emptyList())
        private val bundleFactors = MutableStateFlow<List<PueBundleFactorEntity>>(emptyList())
        var ampacityInsertCalls = 0

        override fun observeAmpacity(materialName: String, loadedCores: Int): Flow<List<PueAmpacityEntity>> =
            ampacity.map { list ->
                list.filter { it.materialName == materialName && it.loadedCores == loadedCores }
                    .sortedBy { it.sectionMm2 }
            }

        override fun observeAllAmpacity(): Flow<List<PueAmpacityEntity>> =
            ampacity.map { list ->
                list.sortedWith(compareBy({ it.materialName }, { it.loadedCores }, { it.sectionMm2 }))
            }

        override suspend fun getAmpacitySync(materialName: String, loadedCores: Int): List<PueAmpacityEntity> =
            ampacity.value.filter { it.materialName == materialName && it.loadedCores == loadedCores }
                .sortedBy { it.sectionMm2 }

        override suspend fun getAmpacityCount(): Int = ampacity.value.size

        override suspend fun insertAmpacityAll(rows: List<PueAmpacityEntity>) {
            ampacityInsertCalls++
            ampacity.value = rows
        }

        override fun observeTempFactors(insulationTypeName: String): Flow<List<PueTempFactorEntity>> =
            tempFactors.map { list ->
                list.filter { it.insulationTypeName == insulationTypeName }.sortedBy { it.ambientTempC }
            }

        override fun observeAllTempFactors(): Flow<List<PueTempFactorEntity>> =
            tempFactors.map { list ->
                list.sortedWith(compareBy({ it.insulationTypeName }, { it.ambientTempC }))
            }

        override suspend fun getTempFactorSync(insulationTypeName: String, ambientTempC: Int): PueTempFactorEntity? =
            tempFactors.value.firstOrNull {
                it.insulationTypeName == insulationTypeName && it.ambientTempC == ambientTempC
            }

        override suspend fun getTempFactorCount(): Int = tempFactors.value.size

        override suspend fun insertTempFactorsAll(rows: List<PueTempFactorEntity>) {
            tempFactors.value = rows
        }

        override fun observeBundleFactors(): Flow<List<PueBundleFactorEntity>> =
            bundleFactors.map { list -> list.sortedBy { it.cableCount } }

        override suspend fun getBundleFactorSync(cableCount: Int): PueBundleFactorEntity? =
            bundleFactors.value.firstOrNull { it.cableCount == cableCount }

        override suspend fun getBundleFactorCount(): Int = bundleFactors.value.size

        override suspend fun insertBundleFactorsAll(rows: List<PueBundleFactorEntity>) {
            bundleFactors.value = rows
        }
    }

    private fun sampleCalculationResult(
        label: String,
        material: ConductorMaterial = ConductorMaterial.COPPER,
        timestampMillis: Long = 1_000L
    ): CalculationResult = CalculationResult(
        label = label,
        timestampMillis = timestampMillis,
        networkTypeName = NetworkType.AC_1P.name,
        voltageVolts = 220.0,
        loadInputModeName = "POWER",
        powerValue = 3.5,
        powerUnitName = "KW",
        cosPhi = 0.95,
        directCurrentAmps = null,
        lengthMeters = 12.0,
        maxVoltageDropPercent = 5.0,
        materialName = material.name,
        layingMethodName = LayingMethod.HIDDEN.name,
        ambientTempC = 25,
        cableCount = 1,
        insulationTypeName = InsulationType.PVC_RUBBER_70.name,
        resistivityTempModeName = "CONSERVATIVE",
        frequencyHz = 50.0,
        minSectionOverrideMm2 = null,
        recommendedSectionMm2 = 1.5,
        calculatedCurrentAmps = 16.75,
        allowableCurrentAmps = 18.0,
        ktFactor = 1.0,
        knFactor = 1.0,
        combinedFactor = 1.0,
        calculatedCoreTempC = 70.0,
        actualVoltageDropVolts = 5.36,
        actualVoltageDropPercent = 2.44,
        limitingCriterionName = "HEATING_PUE",
        recommendedBreakerAmps = 16,
        breakerMatchesCable = true
    )

    @Test
    fun saveSearchDeleteAndClearCalculationHistory() = runTest {
        val calcDao = FakeCalculationDao()
        val pueDao = FakePueReferenceDao()
        val repo = CalculationRepository(calcDao, pueDao, Dispatchers.Unconfined)

        val id1 = repo.save(sampleCalculationResult("Кухня розетки", ConductorMaterial.COPPER, 1_000L))
        val id2 = repo.save(sampleCalculationResult("Ввод в гараж", ConductorMaterial.ALUMINUM, 2_000L))

        val all = repo.historyFlow.first()
        assertEquals(2, all.size)
        assertEquals(id2, all.first().id) // сортировка по убыванию времени

        val fetched = repo.getCalculationById(id1)
        assertNotNull(fetched)
        assertEquals("Кухня розетки", fetched!!.label)

        val searchHits = repo.searchHistory("гараж").first()
        assertEquals(1, searchHits.size)
        assertEquals(id2, searchHits.first().id)

        repo.deleteById(id1)
        assertEquals(1, repo.historyFlow.first().size)
        assertNull(repo.getCalculationById(id1))

        repo.clearAll()
        assertTrue(repo.historyFlow.first().isEmpty())
    }

    @Test
    fun pueReferenceSeedingIsCompleteCalibratedAndIdempotent() = runTest {
        val calcDao = FakeCalculationDao()
        val pueDao = FakePueReferenceDao()
        val repo = CalculationRepository(calcDao, pueDao, Dispatchers.Unconfined)

        repo.ensurePueReferenceSeeded()
        repo.ensurePueReferenceSeeded() // повторный вызов не должен перевставлять данные
        assertEquals(1, pueDao.ampacityInsertCalls)

        // 18 (Cu 2ж) + 18 (Cu 3ж) + 14 (Al 2ж) + 14 (Al 3ж) = 64 строки
        assertEquals(64, repo.observeAllAmpacity().first().size)
        // 3 типа изоляции × 16 значений температуры = 48 строк
        assertEquals(48, repo.observeAllTempFactors().first().size)
        // 1..12 кабелей в пучке = 12 строк
        assertEquals(12, repo.observeBundleFactors().first().size)

        // Проверка эталонов TC-04, TC-05, TC-07
        val cu3Core = repo.observeAmpacityTable(ConductorMaterial.COPPER, 3).first()
        assertEquals(140, cu3Core.first { it.sectionMm2 == 50.0 }.hiddenAmps)
        assertEquals(355, cu3Core.first { it.sectionMm2 == 240.0 }.hiddenAmps)

        val al3Core = repo.observeAmpacityTable(ConductorMaterial.ALUMINUM, 3).first()
        assertEquals(205, al3Core.first { it.sectionMm2 == 120.0 }.groundAmps)
        assertEquals(240, al3Core.first { it.sectionMm2 == 150.0 }.groundAmps)

        // Проверка Kt (ПВХ 70°C: +25°C -> 1.00 в воздухе, +70°C -> null)
        val ktPvc = repo.observeTempFactors(InsulationType.PVC_RUBBER_70).first()
        assertEquals(1.00, ktPvc.first { it.ambientTempC == 25 }.ktAirConduit!!, 0.001)
        assertNull(ktPvc.first { it.ambientTempC == 70 }.ktAirConduit)

        // Проверка Kn (N=2: труба 0.80, земля 0.90)
        val knList = repo.observeBundleFactors().first()
        val kn2 = knList.first { it.cableCount == 2 }
        assertEquals(0.80, kn2.knConduitOrTray, 0.001)
        assertEquals(0.90, kn2.knGround, 0.001)

        // Проверка подбора минимального сечения по нагреву через репозиторий (TC-05: I_экв = 201.9 A, Al 3ж земля -> 120 мм²)
        val heatingRow = repo.findMinSectionByHeating(
            equivalentCurrentAmps = 201.9,
            material = ConductorMaterial.ALUMINUM,
            layingMethod = LayingMethod.GROUND,
            loadedCores = 3
        )
        assertNotNull(heatingRow)
        assertEquals(120.0, heatingRow!!.sectionMm2, 0.001)

        // Проверка прямых suspend-запросов Kt и Kn через репозиторий (TC-05: земля +20°C -> 0.94, N=2 -> 0.90)
        assertEquals(
            0.94,
            repo.getKtFactor(LayingMethod.GROUND, 20, InsulationType.PVC_RUBBER_70)!!,
            0.001
        )
        assertNull(repo.getKtFactor(LayingMethod.OPEN, 70, InsulationType.PVC_RUBBER_70))
        assertEquals(0.90, repo.getKnFactor(LayingMethod.GROUND, 2), 0.001)
        assertEquals(0.45, repo.getKnFactor(LayingMethod.HIDDEN, 15), 0.001)
    }
}

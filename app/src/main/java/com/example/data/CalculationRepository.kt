package com.example.data

import com.example.domain.ConductorMaterial
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.PueTableRow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Единый репозиторий слоя данных: абстрагирует доступ к Room для истории расчётов
 * (CalculationResult) и встроенного справочника ПУЭ (токи, Kt, Kn).
 */
class CalculationRepository(
    private val calculationDao: CalculationDao,
    private val pueReferenceDao: PueReferenceDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    // =========================================================================
    // ИСТОРИЯ РАСЧЁТОВ (CalculationResult)
    // =========================================================================

    val historyFlow: Flow<List<CalculationResult>> = calculationDao.observeAll()

    fun searchHistory(query: String): Flow<List<CalculationResult>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            calculationDao.observeAll()
        } else {
            calculationDao.search(trimmed)
        }
    }

    suspend fun getCalculationById(id: Long): CalculationResult? =
        calculationDao.getById(id)

    suspend fun save(result: CalculationResult): Long =
        calculationDao.insert(result)

    suspend fun deleteById(id: Long) =
        calculationDao.deleteById(id)

    suspend fun clearAll() =
        calculationDao.clearAll()

    // =========================================================================
    // ВСТРОЕННЫЙ СПРАВОЧНИК ПУЭ (Room)
    // =========================================================================

    /**
     * Гарантирует, что таблицы встроенного справочника ПУЭ заполнены.
     * Безопасна для повторных вызовов и выполняется вне главного потока.
     */
    suspend fun ensurePueReferenceSeeded() = withContext(ioDispatcher) {
        AppDatabase.seedPueTablesIfEmpty(pueReferenceDao)
    }

    fun observeAllAmpacity(): Flow<List<PueAmpacityEntity>> =
        pueReferenceDao.observeAllAmpacity()

    fun observeAmpacityTable(
        material: ConductorMaterial,
        loadedCores: Int
    ): Flow<List<PueTableRow>> {
        val normalizedCores = if (loadedCores >= 3) 3 else 2
        return pueReferenceDao.observeAmpacity(material.name, normalizedCores)
            .map { entities -> entities.map { it.toDomainRow() } }
    }

    suspend fun findMinSectionByHeating(
        equivalentCurrentAmps: Double,
        material: ConductorMaterial,
        layingMethod: LayingMethod,
        loadedCores: Int
    ): PueTableRow? = withContext(ioDispatcher) {
        ensurePueReferenceSeeded()
        val normalizedCores = if (loadedCores >= 3) 3 else 2
        pueReferenceDao.getAmpacitySync(material.name, normalizedCores)
            .map { it.toDomainRow() }
            .firstOrNull { row ->
                val amps = when (layingMethod) {
                    LayingMethod.OPEN -> row.openAmps
                    LayingMethod.HIDDEN -> row.hiddenAmps
                    LayingMethod.GROUND -> row.groundAmps
                }
                amps.toDouble() >= equivalentCurrentAmps - 1e-9
            }
    }

    fun observeAllTempFactors(): Flow<List<PueTempFactorEntity>> =
        pueReferenceDao.observeAllTempFactors()

    fun observeTempFactors(insulationType: InsulationType): Flow<List<PueTempFactorEntity>> =
        pueReferenceDao.observeTempFactors(insulationType.name)

    suspend fun getKtFactor(
        layingMethod: LayingMethod,
        ambientTempC: Int,
        insulationType: InsulationType
    ): Double? = withContext(ioDispatcher) {
        ensurePueReferenceSeeded()
        val row = pueReferenceDao.getTempFactorSync(insulationType.name, ambientTempC)
            ?: return@withContext null
        if (layingMethod == LayingMethod.GROUND) row.ktGround else row.ktAirConduit
    }

    fun observeBundleFactors(): Flow<List<PueBundleFactorEntity>> =
        pueReferenceDao.observeBundleFactors()

    suspend fun getKnFactor(
        layingMethod: LayingMethod,
        cableCount: Int
    ): Double = withContext(ioDispatcher) {
        if (cableCount <= 1) return@withContext 1.0
        ensurePueReferenceSeeded()
        val clamped = cableCount.coerceIn(1, 12)
        val row = pueReferenceDao.getBundleFactorSync(clamped) ?: return@withContext 1.0
        if (layingMethod == LayingMethod.GROUND) row.knGround else row.knConduitOrTray
    }
}

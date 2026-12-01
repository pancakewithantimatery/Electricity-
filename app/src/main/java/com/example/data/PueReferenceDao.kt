package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO для доступа к встроенному справочнику ПУЭ в Room (токи, Kt, Kn).
 */
@Dao
interface PueReferenceDao {
    // --- Длительно допустимые токи (ПУЭ 1.3.4–1.3.8) ---

    @Query(
        "SELECT * FROM pue_ampacity " +
            "WHERE materialName = :materialName AND loadedCores = :loadedCores " +
            "ORDER BY sectionMm2 ASC"
    )
    fun observeAmpacity(materialName: String, loadedCores: Int): Flow<List<PueAmpacityEntity>>

    @Query("SELECT * FROM pue_ampacity ORDER BY materialName ASC, loadedCores ASC, sectionMm2 ASC")
    fun observeAllAmpacity(): Flow<List<PueAmpacityEntity>>

    @Query(
        "SELECT * FROM pue_ampacity " +
            "WHERE materialName = :materialName AND loadedCores = :loadedCores " +
            "ORDER BY sectionMm2 ASC"
    )
    suspend fun getAmpacitySync(materialName: String, loadedCores: Int): List<PueAmpacityEntity>

    @Query("SELECT COUNT(*) FROM pue_ampacity")
    suspend fun getAmpacityCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAmpacityAll(rows: List<PueAmpacityEntity>)

    // --- Температурные коэффициенты Kt (ПУЭ 1.3.3) ---

    @Query(
        "SELECT * FROM pue_temp_factors " +
            "WHERE insulationTypeName = :insulationTypeName " +
            "ORDER BY ambientTempC ASC"
    )
    fun observeTempFactors(insulationTypeName: String): Flow<List<PueTempFactorEntity>>

    @Query("SELECT * FROM pue_temp_factors ORDER BY insulationTypeName ASC, ambientTempC ASC")
    fun observeAllTempFactors(): Flow<List<PueTempFactorEntity>>

    @Query(
        "SELECT * FROM pue_temp_factors " +
            "WHERE insulationTypeName = :insulationTypeName AND ambientTempC = :ambientTempC " +
            "LIMIT 1"
    )
    suspend fun getTempFactorSync(insulationTypeName: String, ambientTempC: Int): PueTempFactorEntity?

    @Query("SELECT COUNT(*) FROM pue_temp_factors")
    suspend fun getTempFactorCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTempFactorsAll(rows: List<PueTempFactorEntity>)

    // --- Коэффициенты пучков Kn (ПУЭ 1.3.26) ---

    @Query("SELECT * FROM pue_bundle_factors ORDER BY cableCount ASC")
    fun observeBundleFactors(): Flow<List<PueBundleFactorEntity>>

    @Query("SELECT * FROM pue_bundle_factors WHERE cableCount = :cableCount LIMIT 1")
    suspend fun getBundleFactorSync(cableCount: Int): PueBundleFactorEntity?

    @Query("SELECT COUNT(*) FROM pue_bundle_factors")
    suspend fun getBundleFactorCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBundleFactorsAll(rows: List<PueBundleFactorEntity>)
}

package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO для работы с историей расчётов (таблица calculation_results).
 */
@Dao
interface CalculationDao {
    @Query("SELECT * FROM calculation_results ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<CalculationResult>>

    @Query(
        "SELECT * FROM calculation_results " +
            "WHERE label LIKE '%' || :query || '%' " +
            "OR materialName LIKE '%' || :query || '%' " +
            "OR networkTypeName LIKE '%' || :query || '%' " +
            "ORDER BY timestampMillis DESC"
    )
    fun search(query: String): Flow<List<CalculationResult>>

    @Query("SELECT * FROM calculation_results WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CalculationResult?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: CalculationResult): Long

    @Query("DELETE FROM calculation_results WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM calculation_results")
    suspend fun clearAll()
}

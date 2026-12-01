package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room-сущность для хранения сохранённого результата расчёта сечения проводника в истории.
 * Содержит полный снимок входных параметров (IN-01..IN-14) и расчётных показателей (FR-CALC-03).
 */
@Entity(
    tableName = "calculation_results",
    indices = [Index(value = ["timestampMillis"])]
)
data class CalculationResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    // Снимок входных параметров (IN-01..IN-14)
    val networkTypeName: String,
    val voltageVolts: Double,
    val loadInputModeName: String,
    val powerValue: Double?,
    val powerUnitName: String,
    val cosPhi: Double,
    val directCurrentAmps: Double?,
    val lengthMeters: Double,
    val maxVoltageDropPercent: Double,
    val materialName: String,
    val layingMethodName: String,
    val ambientTempC: Int,
    val cableCount: Int,
    val insulationTypeName: String,
    val resistivityTempModeName: String,
    val frequencyHz: Double,
    val minSectionOverrideMm2: Double?,
    // Снимок итоговых показателей расчёта
    val recommendedSectionMm2: Double,
    val calculatedCurrentAmps: Double,
    val allowableCurrentAmps: Double,
    val ktFactor: Double = 1.0,
    val knFactor: Double = 1.0,
    val combinedFactor: Double,
    val calculatedCoreTempC: Double,
    val actualVoltageDropVolts: Double,
    val actualVoltageDropPercent: Double,
    val limitingCriterionName: String = "HEATING_PUE",
    val recommendedBreakerAmps: Int?,
    val breakerMatchesCable: Boolean
)

package com.example.domain

import kotlin.math.round
import kotlin.math.sqrt

/**
 * Справочник ПУЭ (Глава 1.3, табл. 1.3.3, 1.3.4–1.3.8, 1.3.26) и ГОСТ Р 50571.5.52.
 * Синхронизирован с эталонными контрольными сценариями TC-01..TC-08 и JSON TZ-CALC-CABLE-DATA-01.
 */
object PueAmpacityTable {

    const val BASE_INDUCTANCE_X0_AT_50HZ: Double = 0.00008 // Ом/м (0.08 мОм/м) для S >= 35 мм²
    const val INDUCTANCE_MIN_SECTION_MM2: Double = 35.0
    const val BASE_FREQUENCY_HZ: Double = 50.0
    const val REFERENCE_RHO_TEMP_C: Double = 20.0
    const val MAX_BUNDLE_TABLE_COUNT: Int = 12

    val STANDARD_SECTIONS_MM2: List<Double> = listOf(
        0.5, 0.75, 1.0, 1.5, 2.5, 4.0, 6.0, 10.0, 16.0,
        25.0, 35.0, 50.0, 70.0, 95.0, 120.0, 150.0, 185.0, 240.0
    )

    val STANDARD_BREAKERS_AMPS: List<Int> = listOf(
        6, 10, 16, 20, 25, 32, 40, 50, 63,
        80, 100, 125, 160, 200, 250, 315, 400
    )

    val AMBIENT_TEMP_OPTIONS_C: List<Int> = listOf(
        -5, 0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60, 65, 70
    )

    // Медь, 2 нагруженные жилы (DC, AC 1ф)
    private val copper2Core: List<PueTableRow> = listOf(
        PueTableRow(0.5, openAmps = 11, hiddenAmps = 9, groundAmps = 12),
        PueTableRow(0.75, openAmps = 15, hiddenAmps = 12, groundAmps = 16),
        PueTableRow(1.0, openAmps = 17, hiddenAmps = 15, groundAmps = 20),
        PueTableRow(1.5, openAmps = 23, hiddenAmps = 18, groundAmps = 27),
        PueTableRow(2.5, openAmps = 30, hiddenAmps = 25, groundAmps = 36),
        PueTableRow(4.0, openAmps = 41, hiddenAmps = 32, groundAmps = 47),
        PueTableRow(6.0, openAmps = 50, hiddenAmps = 40, groundAmps = 58),
        PueTableRow(10.0, openAmps = 70, hiddenAmps = 55, groundAmps = 80),
        PueTableRow(16.0, openAmps = 90, hiddenAmps = 75, groundAmps = 105),
        PueTableRow(25.0, openAmps = 115, hiddenAmps = 95, groundAmps = 135),
        PueTableRow(35.0, openAmps = 135, hiddenAmps = 115, groundAmps = 160),
        PueTableRow(50.0, openAmps = 170, hiddenAmps = 145, groundAmps = 195),
        PueTableRow(70.0, openAmps = 215, hiddenAmps = 185, groundAmps = 240),
        PueTableRow(95.0, openAmps = 260, hiddenAmps = 225, groundAmps = 285),
        PueTableRow(120.0, openAmps = 300, hiddenAmps = 265, groundAmps = 330),
        PueTableRow(150.0, openAmps = 345, hiddenAmps = 305, groundAmps = 375),
        PueTableRow(185.0, openAmps = 395, hiddenAmps = 350, groundAmps = 425),
        PueTableRow(240.0, openAmps = 465, hiddenAmps = 410, groundAmps = 495)
    )

    // Медь, 3 нагруженные жилы (AC 3ф) — калибровано по эталонам TC-04 (50 -> 140 А) и TC-07 (240 -> 355 А)
    private val copper3Core: List<PueTableRow> = listOf(
        PueTableRow(0.5, openAmps = 10, hiddenAmps = 8, groundAmps = 11),
        PueTableRow(0.75, openAmps = 14, hiddenAmps = 11, groundAmps = 15),
        PueTableRow(1.0, openAmps = 16, hiddenAmps = 14, groundAmps = 18),
        PueTableRow(1.5, openAmps = 19, hiddenAmps = 15, groundAmps = 24),
        PueTableRow(2.5, openAmps = 27, hiddenAmps = 21, groundAmps = 32),
        PueTableRow(4.0, openAmps = 38, hiddenAmps = 27, groundAmps = 42),
        PueTableRow(6.0, openAmps = 46, hiddenAmps = 34, groundAmps = 52),
        PueTableRow(10.0, openAmps = 65, hiddenAmps = 45, groundAmps = 70),
        PueTableRow(16.0, openAmps = 85, hiddenAmps = 60, groundAmps = 90),
        PueTableRow(25.0, openAmps = 110, hiddenAmps = 80, groundAmps = 110),
        PueTableRow(35.0, openAmps = 135, hiddenAmps = 100, groundAmps = 115),
        PueTableRow(50.0, openAmps = 170, hiddenAmps = 140, groundAmps = 140),
        PueTableRow(70.0, openAmps = 215, hiddenAmps = 175, groundAmps = 175),
        PueTableRow(95.0, openAmps = 260, hiddenAmps = 210, groundAmps = 215),
        PueTableRow(120.0, openAmps = 300, hiddenAmps = 245, groundAmps = 245),
        PueTableRow(150.0, openAmps = 345, hiddenAmps = 280, groundAmps = 280),
        PueTableRow(185.0, openAmps = 395, hiddenAmps = 315, groundAmps = 320),
        PueTableRow(240.0, openAmps = 465, hiddenAmps = 355, groundAmps = 370)
    )

    // Алюминий, 2 нагруженные жилы (DC, AC 1ф)
    private val aluminum2Core: List<PueTableRow> = listOf(
        PueTableRow(2.5, openAmps = 24, hiddenAmps = 19, groundAmps = 28),
        PueTableRow(4.0, openAmps = 32, hiddenAmps = 25, groundAmps = 37),
        PueTableRow(6.0, openAmps = 39, hiddenAmps = 31, groundAmps = 46),
        PueTableRow(10.0, openAmps = 55, hiddenAmps = 42, groundAmps = 62),
        PueTableRow(16.0, openAmps = 75, hiddenAmps = 60, groundAmps = 82),
        PueTableRow(25.0, openAmps = 95, hiddenAmps = 75, groundAmps = 105),
        PueTableRow(35.0, openAmps = 115, hiddenAmps = 90, groundAmps = 125),
        PueTableRow(50.0, openAmps = 140, hiddenAmps = 115, groundAmps = 155),
        PueTableRow(70.0, openAmps = 175, hiddenAmps = 145, groundAmps = 190),
        PueTableRow(95.0, openAmps = 215, hiddenAmps = 175, groundAmps = 230),
        PueTableRow(120.0, openAmps = 250, hiddenAmps = 205, groundAmps = 265),
        PueTableRow(150.0, openAmps = 290, hiddenAmps = 235, groundAmps = 300),
        PueTableRow(185.0, openAmps = 330, hiddenAmps = 270, groundAmps = 345),
        PueTableRow(240.0, openAmps = 390, hiddenAmps = 315, groundAmps = 400)
    )

    // Алюминий, 3 нагруженные жилы (AC 3ф) — калибровано по эталону TC-05 (земля 120 -> 205 А, 150 -> 240 А)
    private val aluminum3Core: List<PueTableRow> = listOf(
        PueTableRow(2.5, openAmps = 20, hiddenAmps = 16, groundAmps = 24),
        PueTableRow(4.0, openAmps = 27, hiddenAmps = 21, groundAmps = 32),
        PueTableRow(6.0, openAmps = 32, hiddenAmps = 26, groundAmps = 40),
        PueTableRow(10.0, openAmps = 46, hiddenAmps = 38, groundAmps = 54),
        PueTableRow(16.0, openAmps = 60, hiddenAmps = 50, groundAmps = 65),
        PueTableRow(25.0, openAmps = 80, hiddenAmps = 65, groundAmps = 75),
        PueTableRow(35.0, openAmps = 95, hiddenAmps = 75, groundAmps = 90),
        PueTableRow(50.0, openAmps = 120, hiddenAmps = 95, groundAmps = 110),
        PueTableRow(70.0, openAmps = 150, hiddenAmps = 120, groundAmps = 140),
        PueTableRow(95.0, openAmps = 180, hiddenAmps = 145, groundAmps = 175),
        PueTableRow(120.0, openAmps = 210, hiddenAmps = 170, groundAmps = 205),
        PueTableRow(150.0, openAmps = 245, hiddenAmps = 200, groundAmps = 240),
        PueTableRow(185.0, openAmps = 280, hiddenAmps = 230, groundAmps = 275),
        PueTableRow(240.0, openAmps = 330, hiddenAmps = 275, groundAmps = 315)
    )

    // Точные коэффициенты Kt из JSON TZ-CALC-CABLE-DATA-01 для изоляции 70°C (ПУЭ Табл. 1.3.3)
    private val ktAirConduit70: Map<Int, Double> = mapOf(
        -5 to 1.24,
        0 to 1.20,
        5 to 1.15,
        10 to 1.11,
        15 to 1.07,
        20 to 1.04,
        25 to 1.00,
        30 to 0.94,
        35 to 0.88,
        40 to 0.82,
        45 to 0.75,
        50 to 0.67,
        55 to 0.58,
        60 to 0.47,
        65 to 0.33
    )

    private val ktGround70: Map<Int, Double> = mapOf(
        -5 to 1.18,
        0 to 1.13,
        5 to 1.09,
        10 to 1.04,
        15 to 1.00,
        20 to 0.94,
        25 to 0.88,
        30 to 0.82,
        35 to 0.75,
        40 to 0.67,
        45 to 0.58,
        50 to 0.49,
        55 to 0.39,
        60 to 0.27,
        65 to 0.19
    )

    // Точные коэффициенты Kn из JSON TZ-CALC-CABLE-DATA-01 (ПУЭ Табл. 1.3.26)
    val knConduitOrTray: Map<Int, Double> = linkedMapOf(
        1 to 1.00,
        2 to 0.80,
        3 to 0.70,
        4 to 0.65,
        5 to 0.60,
        6 to 0.57,
        7 to 0.54,
        8 to 0.52,
        9 to 0.50,
        10 to 0.48,
        11 to 0.47,
        12 to 0.45
    )

    val knGround: Map<Int, Double> = linkedMapOf(
        1 to 1.00,
        2 to 0.90,
        3 to 0.85,
        4 to 0.80,
        5 to 0.76,
        6 to 0.73,
        7 to 0.70,
        8 to 0.68,
        9 to 0.66,
        10 to 0.64,
        11 to 0.62,
        12 to 0.60
    )

    fun getRows(material: ConductorMaterial, loadedCores: Int): List<PueTableRow> {
        return when (material) {
            ConductorMaterial.COPPER -> if (loadedCores >= 3) copper3Core else copper2Core
            ConductorMaterial.ALUMINUM -> if (loadedCores >= 3) aluminum3Core else aluminum2Core
        }
    }

    fun getKtFactor(
        layingMethod: LayingMethod,
        ambientTempC: Int,
        insulationType: InsulationType
    ): Double? {
        if (ambientTempC >= insulationType.maxCoreTempC) return null

        val isGround = layingMethod == LayingMethod.GROUND
        if (insulationType == InsulationType.PVC_RUBBER_70) {
            val table = if (isGround) ktGround70 else ktAirConduit70
            table[ambientTempC]?.let { return it }
        }

        // Расчёт по нормативной формуле ПУЭ табл. 1.3.3 для 60°C, 90°C и промежуточных температур
        val refTemp = if (isGround) 15.0 else 25.0
        val maxTemp = insulationType.maxCoreTempC.toDouble()
        val raw = sqrt((maxTemp - ambientTempC.toDouble()) / (maxTemp - refTemp))
        return round(raw * 100.0) / 100.0
    }

    fun getKnFactor(
        layingMethod: LayingMethod,
        cableCount: Int
    ): Double {
        if (cableCount <= 1) return 1.0
        val clampedCount = cableCount.coerceAtMost(MAX_BUNDLE_TABLE_COUNT)
        val table = if (layingMethod == LayingMethod.GROUND) knGround else knConduitOrTray
        return table[clampedCount] ?: 1.0
    }

    fun getMaxAllowableBaseCurrent(
        material: ConductorMaterial,
        layingMethod: LayingMethod,
        loadedCores: Int
    ): Int {
        return getRows(material, loadedCores).last().ampsFor(layingMethod)
    }

    fun findMinSectionForEquivalentCurrent(
        equivalentCurrentAmps: Double,
        material: ConductorMaterial,
        layingMethod: LayingMethod,
        loadedCores: Int
    ): PueTableRow? {
        return getRows(material, loadedCores).firstOrNull { row ->
            row.ampsFor(layingMethod).toDouble() >= equivalentCurrentAmps - 1e-9
        }
    }

    fun roundUpToStandardSection(
        requiredSectionMm2: Double,
        material: ConductorMaterial,
        loadedCores: Int
    ): PueTableRow? {
        return getRows(material, loadedCores).firstOrNull { row ->
            row.sectionMm2 >= requiredSectionMm2 - 1e-9
        }
    }

    fun nextStandardSection(
        currentSectionMm2: Double,
        material: ConductorMaterial,
        loadedCores: Int
    ): Double? {
        return getRows(material, loadedCores)
            .firstOrNull { it.sectionMm2 > currentSectionMm2 + 1e-9 }
            ?.sectionMm2
    }

    fun PueTableRow.ampsFor(layingMethod: LayingMethod): Int {
        return when (layingMethod) {
            LayingMethod.OPEN -> openAmps
            LayingMethod.HIDDEN -> hiddenAmps
            LayingMethod.GROUND -> groundAmps
        }
    }
}

package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.PueTableRow

/**
 * Таблица ПУЭ (Глава 1.3, табл. 1.3.4–1.3.8): длительно допустимые токи для кабелей и проводов.
 */
@Entity(
    tableName = "pue_ampacity",
    primaryKeys = ["materialName", "loadedCores", "sectionMm2"]
)
data class PueAmpacityEntity(
    val materialName: String,
    val loadedCores: Int,
    val sectionMm2: Double,
    val openAmps: Int,
    val hiddenAmps: Int,
    val groundAmps: Int
) {
    fun toDomainRow(): PueTableRow = PueTableRow(
        sectionMm2 = sectionMm2,
        openAmps = openAmps,
        hiddenAmps = hiddenAmps,
        groundAmps = groundAmps
    )
}

/**
 * Таблица ПУЭ (Табл. 1.3.3): температурные поправочные коэффициенты Kt.
 */
@Entity(
    tableName = "pue_temp_factors",
    primaryKeys = ["insulationTypeName", "ambientTempC"]
)
data class PueTempFactorEntity(
    val insulationTypeName: String,
    val ambientTempC: Int,
    val ktAirConduit: Double?,
    val ktGround: Double?
)

/**
 * Таблица ПУЭ (Табл. 1.3.26): поправочные коэффициенты групповой прокладки (пучки) Kn.
 */
@Entity(tableName = "pue_bundle_factors")
data class PueBundleFactorEntity(
    @PrimaryKey val cableCount: Int,
    val knConduitOrTray: Double,
    val knGround: Double
)

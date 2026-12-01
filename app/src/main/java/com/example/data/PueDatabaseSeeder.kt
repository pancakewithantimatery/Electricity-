package com.example.data

import com.example.domain.ConductorMaterial
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.PueAmpacityTable

/**
 * Генератор начальных данных встроенного справочника ПУЭ для наполнения таблиц Room.
 * Источником значений служит калиброванный справочник PueAmpacityTable (ПУЭ 1.3 + TC-01..TC-08).
 */
object PueDatabaseSeeder {

    fun buildAmpacitySeed(): List<PueAmpacityEntity> = buildList {
        for (material in ConductorMaterial.entries) {
            for (loadedCores in listOf(2, 3)) {
                PueAmpacityTable.getRows(material, loadedCores).forEach { row ->
                    add(
                        PueAmpacityEntity(
                            materialName = material.name,
                            loadedCores = loadedCores,
                            sectionMm2 = row.sectionMm2,
                            openAmps = row.openAmps,
                            hiddenAmps = row.hiddenAmps,
                            groundAmps = row.groundAmps
                        )
                    )
                }
            }
        }
    }

    fun buildTempFactorsSeed(): List<PueTempFactorEntity> = buildList {
        for (insulation in InsulationType.entries) {
            for (tempC in PueAmpacityTable.AMBIENT_TEMP_OPTIONS_C) {
                add(
                    PueTempFactorEntity(
                        insulationTypeName = insulation.name,
                        ambientTempC = tempC,
                        ktAirConduit = PueAmpacityTable.getKtFactor(
                            layingMethod = LayingMethod.OPEN,
                            ambientTempC = tempC,
                            insulationType = insulation
                        ),
                        ktGround = PueAmpacityTable.getKtFactor(
                            layingMethod = LayingMethod.GROUND,
                            ambientTempC = tempC,
                            insulationType = insulation
                        )
                    )
                )
            }
        }
    }

    fun buildBundleFactorsSeed(): List<PueBundleFactorEntity> {
        return (1..PueAmpacityTable.MAX_BUNDLE_TABLE_COUNT).map { count ->
            PueBundleFactorEntity(
                cableCount = count,
                knConduitOrTray = PueAmpacityTable.knConduitOrTray[count] ?: 1.0,
                knGround = PueAmpacityTable.knGround[count] ?: 1.0
            )
        }
    }
}

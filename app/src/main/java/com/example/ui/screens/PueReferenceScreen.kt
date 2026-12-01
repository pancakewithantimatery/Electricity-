package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PueAmpacityEntity
import com.example.data.PueBundleFactorEntity
import com.example.data.PueTempFactorEntity
import com.example.domain.ConductorMaterial
import com.example.domain.FormatUtils
import com.example.domain.InsulationType
import com.example.ui.theme.MonoTypography

private enum class PueTab {
    CURRENTS,
    KT_TEMP,
    KN_BUNDLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PueReferenceScreen(
    ampacityEntities: List<PueAmpacityEntity>,
    tempFactors: List<PueTempFactorEntity>,
    bundleFactors: List<PueBundleFactorEntity>,
    highlightedMaterial: ConductorMaterial,
    highlightedCores: Int,
    highlightedSectionMm2: Double?,
    highlightedAmbientTempC: Int,
    highlightedCableCount: Int,
    highlightedInsulation: InsulationType,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(PueTab.CURRENTS) }
    var selectedMaterial by remember(highlightedMaterial) { mutableStateOf(highlightedMaterial) }
    var selectedCores by remember(highlightedCores) { mutableIntStateOf(highlightedCores) }
    var selectedInsulation by remember(highlightedInsulation) { mutableStateOf(highlightedInsulation) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.pue_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (activeTab) {
                    PueTab.CURRENTS -> stringResource(R.string.pue_subtitle_currents)
                    PueTab.KT_TEMP -> stringResource(R.string.pue_subtitle_kt)
                    PueTab.KN_BUNDLE -> stringResource(R.string.pue_subtitle_kn)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Переключатель 3 разделов справочника: Токи / Kt / Kn
            val tabOptions = listOf(
                PueTab.CURRENTS to stringResource(R.string.pue_tab_currents),
                PueTab.KT_TEMP to stringResource(R.string.pue_tab_kt),
                PueTab.KN_BUNDLE to stringResource(R.string.pue_tab_kn)
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pue_tab_selector")
            ) {
                tabOptions.forEachIndexed { index, (tab, label) ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabOptions.size),
                        modifier = Modifier.testTag("pue_tab_${tab.name.lowercase()}")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (activeTab) {
                PueTab.CURRENTS -> {
                    CurrentsTabContent(
                        ampacityEntities = ampacityEntities,
                        selectedMaterial = selectedMaterial,
                        onMaterialChange = { selectedMaterial = it },
                        selectedCores = selectedCores,
                        onCoresChange = { selectedCores = it },
                        highlightedSectionMm2 = if (
                            selectedMaterial == highlightedMaterial &&
                            selectedCores == highlightedCores
                        ) highlightedSectionMm2 else null,
                        modifier = Modifier.weight(1f)
                    )
                }

                PueTab.KT_TEMP -> {
                    KtTemperatureTabContent(
                        tempFactors = tempFactors,
                        selectedInsulation = selectedInsulation,
                        onInsulationChange = { selectedInsulation = it },
                        highlightedAmbientTempC = highlightedAmbientTempC,
                        modifier = Modifier.weight(1f)
                    )
                }

                PueTab.KN_BUNDLE -> {
                    KnBundleTabContent(
                        bundleFactors = bundleFactors,
                        highlightedCableCount = highlightedCableCount,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Инженерная памятка по физическим константам
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.pue_note_constants),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrentsTabContent(
    ampacityEntities: List<PueAmpacityEntity>,
    selectedMaterial: ConductorMaterial,
    onMaterialChange: (ConductorMaterial) -> Unit,
    selectedCores: Int,
    onCoresChange: (Int) -> Unit,
    highlightedSectionMm2: Double?,
    modifier: Modifier = Modifier
) {
    val rows = remember(ampacityEntities, selectedMaterial, selectedCores) {
        val normalizedCores = if (selectedCores >= 3) 3 else 2
        ampacityEntities
            .filter { it.materialName == selectedMaterial.name && it.loadedCores == normalizedCores }
            .sortedBy { it.sectionMm2 }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val materials = listOf(
            ConductorMaterial.COPPER to stringResource(R.string.material_copper),
            ConductorMaterial.ALUMINUM to stringResource(R.string.material_aluminum)
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pue_material_filter")
        ) {
            materials.forEachIndexed { index, (mat, label) ->
                SegmentedButton(
                    selected = selectedMaterial == mat,
                    onClick = { onMaterialChange(mat) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = materials.size),
                    modifier = Modifier.testTag("pue_filter_${mat.name.lowercase()}")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val coreOptions = listOf(
            2 to stringResource(R.string.pue_cores_2),
            3 to stringResource(R.string.pue_cores_3)
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pue_cores_filter")
        ) {
            coreOptions.forEachIndexed { index, (cores, label) ->
                SegmentedButton(
                    selected = selectedCores == cores,
                    onClick = { onCoresChange(cores) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = coreOptions.size),
                    modifier = Modifier.testTag("pue_filter_cores_$cores")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("pue_table_container"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.pue_col_section),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.05f)
                    )
                    Text(
                        text = stringResource(R.string.pue_col_open),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                    Text(
                        text = stringResource(R.string.pue_col_hidden),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                    Text(
                        text = stringResource(R.string.pue_col_ground),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 10.dp)
                ) {
                    itemsIndexed(rows) { index, row ->
                        val isHighlighted = highlightedSectionMm2 != null && row.sectionMm2 == highlightedSectionMm2
                        val rowBg = when {
                            isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            index % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                            else -> MaterialTheme.colorScheme.surface
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${FormatUtils.formatSection(row.sectionMm2)} мм²",
                                style = MonoTypography.tableCell.copy(
                                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isHighlighted) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.weight(1.05f)
                            )
                            Text(
                                text = "${row.openAmps} А",
                                style = MonoTypography.tableCell,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = "${row.hiddenAmps} А",
                                style = MonoTypography.tableCell,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = "${row.groundAmps} А",
                                style = MonoTypography.tableCell,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KtTemperatureTabContent(
    tempFactors: List<PueTempFactorEntity>,
    selectedInsulation: InsulationType,
    onInsulationChange: (InsulationType) -> Unit,
    highlightedAmbientTempC: Int,
    modifier: Modifier = Modifier
) {
    val rows = remember(tempFactors, selectedInsulation) {
        tempFactors
            .filter { it.insulationTypeName == selectedInsulation.name }
            .sortedBy { it.ambientTempC }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val options = listOf(
            InsulationType.PAPER_60 to "Бумаж. 60°C",
            InsulationType.PVC_RUBBER_70 to "ПВХ 70°C",
            InsulationType.XLPE_90 to "СПЭ 90°C"
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pue_kt_insulation_filter")
        ) {
            options.forEachIndexed { index, (ins, label) ->
                SegmentedButton(
                    selected = selectedInsulation == ins,
                    onClick = { onInsulationChange(ins) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    modifier = Modifier.testTag("pue_kt_${ins.name.lowercase()}")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("pue_kt_table_container"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Tокр, °C",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Воздух / Труба (+25°C)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.25f)
                    )
                    Text(
                        text = "Земля (+15°C)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.05f)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 10.dp)
                ) {
                    itemsIndexed(rows) { index, row ->
                        val temp = row.ambientTempC
                        val ktAir = row.ktAirConduit
                        val ktGround = row.ktGround
                        val isHighlighted = temp == highlightedAmbientTempC
                        val rowBg = when {
                            isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            index % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                            else -> MaterialTheme.colorScheme.surface
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = FormatUtils.formatSignedTemp(temp),
                                style = MonoTypography.tableCell.copy(
                                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (ktAir == null) {
                                    MaterialTheme.colorScheme.error
                                } else if (isHighlighted) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = ktAir?.let { FormatUtils.formatTwoDecimals(it) } ?: "ERR-02",
                                style = MonoTypography.tableCell,
                                color = if (ktAir == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.25f)
                            )
                            Text(
                                text = ktGround?.let { FormatUtils.formatTwoDecimals(it) } ?: "ERR-02",
                                style = MonoTypography.tableCell,
                                color = if (ktGround == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.05f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}

@Composable
private fun KnBundleTabContent(
    bundleFactors: List<PueBundleFactorEntity>,
    highlightedCableCount: Int,
    modifier: Modifier = Modifier
) {
    val rows = remember(bundleFactors) { bundleFactors.sortedBy { it.cableCount } }
    val clampedHighlight = highlightedCableCount.coerceIn(1, 12)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pue_kn_table_container"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Nкаб, шт.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = "Труба / Лоток / Воздух",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.25f)
                )
                Text(
                    text = "В земле",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.0f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 10.dp)
            ) {
                itemsIndexed(rows) { index, row ->
                    val count = row.cableCount
                    val isHighlighted = count == clampedHighlight
                    val rowBg = when {
                        isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        index % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                        else -> MaterialTheme.colorScheme.surface
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (count == 12 && highlightedCableCount > 12) "12+" else "$count шт.",
                            style = MonoTypography.tableCell.copy(
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (isHighlighted) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.weight(0.9f)
                        )
                        Text(
                            text = FormatUtils.formatTwoDecimals(row.knConduitOrTray),
                            style = MonoTypography.tableCell,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.25f)
                        )
                        Text(
                            text = FormatUtils.formatTwoDecimals(row.knGround),
                            style = MonoTypography.tableCell,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.0f)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

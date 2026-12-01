package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PueBundleFactorEntity
import com.example.data.PueTempFactorEntity
import com.example.domain.FormatUtils
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.NetworkType
import com.example.domain.PueAmpacityTable
import com.example.domain.ResistivityTempMode
import com.example.ui.CalculatorUiState
import com.example.ui.FieldValidationError
import com.example.ui.InputFieldKey
import com.example.ui.theme.MonoTypography

/**
 * Скрываемый блок дополнительных условий прокладки (IN-10..IN-14).
 * Свёрнут по умолчанию; показывает сводку активных параметров, индикатор изменений и живые Kt/Kn.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvancedConditionsCard(
    state: CalculatorUiState,
    onToggleExpanded: () -> Unit,
    onAmbientTempChanged: (Int) -> Unit,
    onCableCountChanged: (String) -> Unit,
    onCableCountDelta: (Int) -> Unit,
    onInsulationTypeChanged: (InsulationType) -> Unit,
    onResistivityTempModeChanged: (ResistivityTempMode) -> Unit,
    onFrequencyChanged: (String) -> Unit,
    tempFactors: List<PueTempFactorEntity> = emptyList(),
    bundleFactors: List<PueBundleFactorEntity> = emptyList(),
    modifier: Modifier = Modifier
) {
    val roomKtRow = remember(tempFactors, state.insulationType, state.ambientTempC) {
        tempFactors.firstOrNull {
            it.insulationTypeName == state.insulationType.name && it.ambientTempC == state.ambientTempC
        }
    }
    val liveKt = if (roomKtRow != null) {
        if (state.layingMethod == LayingMethod.GROUND) roomKtRow.ktGround else roomKtRow.ktAirConduit
    } else {
        PueAmpacityTable.getKtFactor(
            layingMethod = state.layingMethod,
            ambientTempC = state.ambientTempC,
            insulationType = state.insulationType
        )
    }

    val parsedCableCount = state.cableCountInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val clampedCount = parsedCableCount.coerceIn(1, PueAmpacityTable.MAX_BUNDLE_TABLE_COUNT)
    val roomKnRow = remember(bundleFactors, clampedCount) {
        bundleFactors.firstOrNull { it.cableCount == clampedCount }
    }
    val liveKn = if (roomKnRow != null) {
        if (state.layingMethod == LayingMethod.GROUND) roomKnRow.knGround else roomKnRow.knConduitOrTray
    } else {
        PueAmpacityTable.getKnFactor(
            layingMethod = state.layingMethod,
            cableCount = parsedCableCount
        )
    }

    val availableTemps = remember(tempFactors, state.insulationType) {
        val fromRoom = tempFactors
            .filter { it.insulationTypeName == state.insulationType.name }
            .map { it.ambientTempC }
            .sorted()
        fromRoom.ifEmpty { PueAmpacityTable.AMBIENT_TEMP_OPTIONS_C }
    }

    val summaryText = buildString {
        append(FormatUtils.formatSignedTemp(state.ambientTempC))
        append(" · N=")
        append(state.cableCountInput.ifBlank { "1" })
        append(" · ${state.insulationType.maxCoreTempC} °C")
        if (state.networkType != NetworkType.DC) {
            append(" · ${state.frequencyInput.ifBlank { "50" }} Гц")
        }
    }

    val isOverheated = state.ambientTempC >= state.insulationType.maxCoreTempC
    val borderColor = when {
        isOverheated -> MaterialTheme.colorScheme.error
        state.hasCustomAdvancedConditions -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Заголовок аккордеона (свёрнут по умолчанию по ТЗ)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("advanced_conditions_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = if (isOverheated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.section_advanced).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isOverheated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = "IN-10..14",
                                    style = MonoTypography.badge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            if (state.hasCustomAdvancedConditions) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (isOverheated) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                ) {
                                    Text(
                                        text = if (isOverheated) "ERR-02" else stringResource(R.string.badge_modified),
                                        style = MonoTypography.badge,
                                        color = if (isOverheated) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Icon(
                    imageVector = if (state.advancedSectionExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (state.advancedSectionExpanded) "Свернуть дополнительные условия" else "Развернуть дополнительные условия",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = state.advancedSectionExpanded,
                enter = expandVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // IN-10: Температура окружающей среды (шаг 5 °C) + живой бейдж Kt
                    FieldCodeHeader(
                        fieldCode = "IN-10",
                        label = stringResource(R.string.label_ambient_temp),
                        trailingBadge = liveKt?.let { "Kt = ${FormatUtils.formatTwoDecimals(it)}" } ?: "ERR-02",
                        isErrorBadge = liveKt == null
                    )

                    var tempExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = tempExpanded,
                        onExpandedChange = { tempExpanded = !tempExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = FormatUtils.formatSignedTemp(state.ambientTempC),
                            onValueChange = {},
                            readOnly = true,
                            isError = isOverheated,
                            supportingText = if (isOverheated) {
                                { Text(stringResource(R.string.err02_overheat_message)) }
                            } else {
                                null
                            },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tempExpanded) },
                            textStyle = MonoTypography.metricValue,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("ambient_temp_dropdown")
                        )

                        ExposedDropdownMenu(
                            expanded = tempExpanded,
                            onDismissRequest = { tempExpanded = false }
                        ) {
                            availableTemps.forEach { tempOption ->
                                val isNorm = tempOption == state.layingMethod.defaultAmbientTempC
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isNorm) {
                                                "${FormatUtils.formatSignedTemp(tempOption)} (норма)"
                                            } else {
                                                FormatUtils.formatSignedTemp(tempOption)
                                            },
                                            style = MonoTypography.tableCell
                                        )
                                    },
                                    onClick = {
                                        onAmbientTempChanged(tempOption)
                                        tempExpanded = false
                                    },
                                    modifier = Modifier.testTag("ambient_temp_option_$tempOption")
                                )
                            }
                        }
                    }

                    // Быстрые пресеты температур
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(15, 25, 35, 45).forEach { tempPreset ->
                            FilterChip(
                                selected = state.ambientTempC == tempPreset,
                                onClick = { onAmbientTempChanged(tempPreset) },
                                label = {
                                    Text(
                                        text = FormatUtils.formatSignedTemp(tempPreset),
                                        style = MonoTypography.badge
                                    )
                                },
                                modifier = Modifier.testTag("ambient_temp_chip_$tempPreset")
                            )
                        }
                    }

                    // IN-11: Количество кабелей в пучке / трубе + живой бейдж Kn
                    FieldCodeHeader(
                        fieldCode = "IN-11",
                        label = stringResource(R.string.label_cable_count),
                        trailingBadge = "Kn = ${FormatUtils.formatTwoDecimals(liveKn)}",
                        isErrorBadge = parsedCableCount > PueAmpacityTable.MAX_BUNDLE_TABLE_COUNT
                    )

                    val cableCountError = when (state.fieldErrors[InputFieldKey.CABLE_COUNT]) {
                        FieldValidationError.CABLE_COUNT_MIN -> stringResource(R.string.error_cable_count_min)
                        else -> null
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = state.cableCountInput,
                            onValueChange = onCableCountChanged,
                            isError = cableCountError != null,
                            supportingText = cableCountError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            textStyle = MonoTypography.metricValue,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cable_count_input")
                        )

                        FilledTonalIconButton(
                            onClick = { onCableCountDelta(-1) },
                            enabled = parsedCableCount > 1,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cable_count_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Уменьшить количество кабелей"
                            )
                        }

                        FilledTonalIconButton(
                            onClick = { onCableCountDelta(1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cable_count_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Увеличить количество кабелей"
                            )
                        }
                    }

                    // IN-12: Тип изоляции проводника
                    FieldCodeHeader(
                        fieldCode = "IN-12",
                        label = stringResource(R.string.label_insulation),
                        trailingBadge = "Tмакс = ${state.insulationType.maxCoreTempC} °C"
                    )

                    var insExpanded by remember { mutableStateOf(false) }
                    val insLabel = when (state.insulationType) {
                        InsulationType.PAPER_60 -> stringResource(R.string.insulation_paper_60)
                        InsulationType.PVC_RUBBER_70 -> stringResource(R.string.insulation_pvc_70)
                        InsulationType.XLPE_90 -> stringResource(R.string.insulation_xlpe_90)
                    }
                    ExposedDropdownMenuBox(
                        expanded = insExpanded,
                        onExpandedChange = { insExpanded = !insExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = insLabel,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = insExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("insulation_dropdown")
                        )

                        ExposedDropdownMenu(
                            expanded = insExpanded,
                            onDismissRequest = { insExpanded = false }
                        ) {
                            listOf(
                                InsulationType.PAPER_60 to R.string.insulation_paper_60,
                                InsulationType.PVC_RUBBER_70 to R.string.insulation_pvc_70,
                                InsulationType.XLPE_90 to R.string.insulation_xlpe_90
                            ).forEach { (type, resId) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(resId)) },
                                    onClick = {
                                        onInsulationTypeChanged(type)
                                        insExpanded = false
                                    },
                                    modifier = Modifier.testTag("insulation_option_${type.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // IN-13: Режим температурной коррекции ρ
                    FieldCodeHeader(
                        fieldCode = "IN-13",
                        label = stringResource(R.string.label_temp_corr_mode)
                    )
                    val tempModes = listOf(
                        ResistivityTempMode.COLD_20 to stringResource(R.string.temp_mode_cold),
                        ResistivityTempMode.CONSERVATIVE to stringResource(R.string.temp_mode_conservative),
                        ResistivityTempMode.REFINED to stringResource(R.string.temp_mode_refined)
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("temp_corr_mode_selector")
                    ) {
                        tempModes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = state.resistivityTempMode == mode,
                                onClick = { onResistivityTempModeChanged(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = tempModes.size),
                                modifier = Modifier.testTag("temp_mode_${mode.name.lowercase()}")
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    val modeDesc = when (state.resistivityTempMode) {
                        ResistivityTempMode.COLD_20 -> stringResource(R.string.temp_mode_desc_cold)
                        ResistivityTempMode.CONSERVATIVE -> stringResource(R.string.temp_mode_desc_conservative)
                        ResistivityTempMode.REFINED -> stringResource(R.string.temp_mode_desc_refined)
                    }
                    Text(
                        text = modeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // IN-14: Частота сети f (Гц) — скрывается для DC
                    AnimatedVisibility(visible = state.networkType != NetworkType.DC) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FieldCodeHeader(
                                fieldCode = "IN-14",
                                label = stringResource(R.string.label_frequency),
                                trailingBadge = "X0(50) = 0,08 мОм/м"
                            )

                            val freqError = when (state.fieldErrors[InputFieldKey.FREQUENCY]) {
                                FieldValidationError.REQUIRED -> stringResource(R.string.error_required)
                                FieldValidationError.INVALID_NUMBER -> stringResource(R.string.error_invalid_number)
                                FieldValidationError.MUST_BE_POSITIVE -> stringResource(R.string.error_must_be_positive)
                                else -> null
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                OutlinedTextField(
                                    value = state.frequencyInput,
                                    onValueChange = onFrequencyChanged,
                                    suffix = { Text("Гц", style = MonoTypography.tableCell) },
                                    isError = freqError != null,
                                    supportingText = freqError?.let { msg -> { Text(msg) } },
                                    singleLine = true,
                                    textStyle = MonoTypography.metricValue,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Done
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("frequency_input")
                                )

                                Row(
                                    modifier = Modifier.padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(50, 60).forEach { hz ->
                                        FilterChip(
                                            selected = state.frequencyInput.trim() == hz.toString(),
                                            onClick = { onFrequencyChanged(hz.toString()) },
                                            label = { Text("$hz Гц", style = MonoTypography.badge) },
                                            modifier = Modifier.testTag("frequency_preset_$hz")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FieldCodeHeader(
    fieldCode: String,
    label: String,
    trailingBadge: String? = null,
    isErrorBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val helpSpec = remember(fieldCode) { ParameterHelpCatalog.forCode(fieldCode) }
    var showHelpDialog by remember(fieldCode) { mutableStateOf(false) }

    if (showHelpDialog && helpSpec != null) {
        ParameterHelpDialog(
            spec = helpSpec,
            onDismiss = { showHelpDialog = false }
        )
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = fieldCode,
                    style = MonoTypography.badge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (helpSpec != null) {
                IconButton(
                    onClick = { showHelpDialog = true },
                    modifier = Modifier.testTag("help_button_${fieldCode.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = stringResource(R.string.cd_parameter_help, fieldCode),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (trailingBadge != null) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (isErrorBadge) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
            ) {
                Text(
                    text = trailingBadge,
                    style = MonoTypography.badge,
                    color = if (isErrorBadge) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PueBundleFactorEntity
import com.example.data.PueTempFactorEntity
import com.example.domain.CableCalculationEngine
import com.example.domain.CableInput
import com.example.domain.ConductorMaterial
import com.example.domain.InsulationType
import com.example.domain.LayingMethod
import com.example.domain.LoadInputMode
import com.example.domain.NetworkType
import com.example.domain.PowerUnit
import com.example.domain.ResistivityTempMode
import com.example.domain.ThemeMode
import com.example.ui.CalculatorUiState
import com.example.ui.FieldValidationError
import com.example.ui.InputFieldKey
import com.example.ui.components.AdvancedConditionsCard
import com.example.ui.components.FieldCodeHeader
import com.example.ui.components.ResultInstrumentCard
import com.example.ui.theme.MonoTypography
import com.example.ui.theme.SecheniePueTheme

@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    onNetworkTypeChanged: (NetworkType) -> Unit,
    onVoltageChanged: (String) -> Unit,
    onVoltagePresetSelected: (Int) -> Unit,
    onLoadInputModeChanged: (LoadInputMode) -> Unit,
    onPowerChanged: (String) -> Unit,
    onPowerUnitChanged: (PowerUnit) -> Unit,
    onCosPhiChanged: (String) -> Unit,
    onCurrentChanged: (String) -> Unit,
    onLengthChanged: (String) -> Unit,
    onMaxVoltageDropChanged: (String) -> Unit,
    onVoltageDropPresetSelected: (Int) -> Unit,
    onMaterialChanged: (ConductorMaterial) -> Unit,
    onLayingMethodChanged: (LayingMethod) -> Unit,
    onToggleAdvancedSection: () -> Unit,
    onAmbientTempChanged: (Int) -> Unit,
    onCableCountChanged: (String) -> Unit,
    onCableCountDelta: (Int) -> Unit,
    onInsulationTypeChanged: (InsulationType) -> Unit,
    onResistivityTempModeChanged: (ResistivityTempMode) -> Unit,
    onFrequencyChanged: (String) -> Unit,
    onStepUpSection: (Double) -> Unit,
    onClearOverride: () -> Unit,
    onApplyExample: (Int) -> Unit,
    onSaveCalculation: (String) -> Unit,
    tempFactors: List<PueTempFactorEntity> = emptyList(),
    bundleFactors: List<PueBundleFactorEntity> = emptyList(),
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    if (showSaveDialog) {
        SaveCalculationDialog(
            onDismiss = { showSaveDialog = false },
            onConfirm = { label ->
                onSaveCalculation(label)
                showSaveDialog = false
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isWideLayout = maxWidth >= 780.dp

        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.12f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InputFormSections(
                        state = state,
                        onNetworkTypeChanged = onNetworkTypeChanged,
                        onVoltageChanged = onVoltageChanged,
                        onVoltagePresetSelected = onVoltagePresetSelected,
                        onLoadInputModeChanged = onLoadInputModeChanged,
                        onPowerChanged = onPowerChanged,
                        onPowerUnitChanged = onPowerUnitChanged,
                        onCosPhiChanged = onCosPhiChanged,
                        onCurrentChanged = onCurrentChanged,
                        onLengthChanged = onLengthChanged,
                        onMaxVoltageDropChanged = onMaxVoltageDropChanged,
                        onVoltageDropPresetSelected = onVoltageDropPresetSelected,
                        onMaterialChanged = onMaterialChanged,
                        onLayingMethodChanged = onLayingMethodChanged,
                        onToggleAdvancedSection = onToggleAdvancedSection,
                        onAmbientTempChanged = onAmbientTempChanged,
                        onCableCountChanged = onCableCountChanged,
                        onCableCountDelta = onCableCountDelta,
                        onInsulationTypeChanged = onInsulationTypeChanged,
                        onResistivityTempModeChanged = onResistivityTempModeChanged,
                        onFrequencyChanged = onFrequencyChanged,
                        tempFactors = tempFactors,
                        bundleFactors = bundleFactors
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(0.88f)
                        .verticalScroll(rememberScrollState())
                ) {
                    ResultInstrumentCard(
                        outcome = state.outcome,
                        material = state.material,
                        networkType = state.networkType,
                        onStepUpSection = onStepUpSection,
                        onClearOverride = onClearOverride,
                        onSaveClick = { showSaveDialog = true },
                        onApplyExample = onApplyExample
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 620.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ResultInstrumentCard(
                        outcome = state.outcome,
                        material = state.material,
                        networkType = state.networkType,
                        onStepUpSection = onStepUpSection,
                        onClearOverride = onClearOverride,
                        onSaveClick = { showSaveDialog = true },
                        onApplyExample = onApplyExample
                    )

                    InputFormSections(
                        state = state,
                        onNetworkTypeChanged = onNetworkTypeChanged,
                        onVoltageChanged = onVoltageChanged,
                        onVoltagePresetSelected = onVoltagePresetSelected,
                        onLoadInputModeChanged = onLoadInputModeChanged,
                        onPowerChanged = onPowerChanged,
                        onPowerUnitChanged = onPowerUnitChanged,
                        onCosPhiChanged = onCosPhiChanged,
                        onCurrentChanged = onCurrentChanged,
                        onLengthChanged = onLengthChanged,
                        onMaxVoltageDropChanged = onMaxVoltageDropChanged,
                        onVoltageDropPresetSelected = onVoltageDropPresetSelected,
                        onMaterialChanged = onMaterialChanged,
                        onLayingMethodChanged = onLayingMethodChanged,
                        onToggleAdvancedSection = onToggleAdvancedSection,
                        onAmbientTempChanged = onAmbientTempChanged,
                        onCableCountChanged = onCableCountChanged,
                        onCableCountDelta = onCableCountDelta,
                        onInsulationTypeChanged = onInsulationTypeChanged,
                        onResistivityTempModeChanged = onResistivityTempModeChanged,
                        onFrequencyChanged = onFrequencyChanged,
                        tempFactors = tempFactors,
                        bundleFactors = bundleFactors
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InputFormSections(
    state: CalculatorUiState,
    onNetworkTypeChanged: (NetworkType) -> Unit,
    onVoltageChanged: (String) -> Unit,
    onVoltagePresetSelected: (Int) -> Unit,
    onLoadInputModeChanged: (LoadInputMode) -> Unit,
    onPowerChanged: (String) -> Unit,
    onPowerUnitChanged: (PowerUnit) -> Unit,
    onCosPhiChanged: (String) -> Unit,
    onCurrentChanged: (String) -> Unit,
    onLengthChanged: (String) -> Unit,
    onMaxVoltageDropChanged: (String) -> Unit,
    onVoltageDropPresetSelected: (Int) -> Unit,
    onMaterialChanged: (ConductorMaterial) -> Unit,
    onLayingMethodChanged: (LayingMethod) -> Unit,
    onToggleAdvancedSection: () -> Unit,
    onAmbientTempChanged: (Int) -> Unit,
    onCableCountChanged: (String) -> Unit,
    onCableCountDelta: (Int) -> Unit,
    onInsulationTypeChanged: (InsulationType) -> Unit,
    onResistivityTempModeChanged: (ResistivityTempMode) -> Unit,
    onFrequencyChanged: (String) -> Unit,
    tempFactors: List<PueTempFactorEntity>,
    bundleFactors: List<PueBundleFactorEntity>
) {
    // Заголовок основного блока обязательных параметров (FR-CALC-01: IN-01..IN-09)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .testTag("main_input_block_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.section_main_parameters).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = "IN-01..IN-09",
                style = MonoTypography.badge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }

    // 1. Основной блок: Сеть и напряжение (IN-01, IN-02)
    EngineeringSectionCard(
        title = stringResource(R.string.section_network),
        icon = Icons.Filled.Bolt
    ) {
        FieldCodeHeader(
            fieldCode = "IN-01",
            label = stringResource(R.string.label_network_type),
            trailingBadge = "${state.networkType.loadedCores} нагр. жилы"
        )

        val networkOptions = listOf(
            NetworkType.DC to stringResource(R.string.network_dc),
            NetworkType.AC_1P to stringResource(R.string.network_ac_1p),
            NetworkType.AC_3P to stringResource(R.string.network_ac_3p)
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("network_type_selector")
        ) {
            networkOptions.forEachIndexed { index, (type, label) ->
                SegmentedButton(
                    selected = state.networkType == type,
                    onClick = { onNetworkTypeChanged(type) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = networkOptions.size),
                    modifier = Modifier.testTag("network_option_${type.name.lowercase()}")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        FieldCodeHeader(
            fieldCode = "IN-02",
            label = stringResource(R.string.label_voltage)
        )

        val voltageError = errorTextFor(state.fieldErrors[InputFieldKey.VOLTAGE])
        OutlinedTextField(
            value = state.voltageInput,
            onValueChange = onVoltageChanged,
            suffix = { Text("В", style = MonoTypography.tableCell) },
            isError = voltageError != null,
            supportingText = voltageError?.let { msg -> { Text(msg) } },
            singleLine = true,
            textStyle = MonoTypography.metricValue,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voltage_input")
        )

        val presets = when (state.networkType) {
            NetworkType.DC -> listOf(12, 24, 48, 110)
            NetworkType.AC_1P -> listOf(110, 220, 230)
            NetworkType.AC_3P -> listOf(380, 400, 660)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            presets.forEach { presetV ->
                FilterChip(
                    selected = state.voltageInput.trim() == presetV.toString(),
                    onClick = { onVoltagePresetSelected(presetV) },
                    label = { Text("$presetV В", style = MonoTypography.badge) },
                    modifier = Modifier.testTag("voltage_preset_$presetV")
                )
            }
        }
    }

    // 2. Основной блок: Параметры нагрузки (IN-03, IN-04a, IN-04b, IN-05)
    EngineeringSectionCard(
        title = stringResource(R.string.section_load),
        icon = Icons.Filled.ElectricalServices
    ) {
        FieldCodeHeader(
            fieldCode = "IN-03",
            label = stringResource(R.string.label_load_mode)
        )

        val loadModes = listOf(
            LoadInputMode.POWER to stringResource(R.string.mode_power),
            LoadInputMode.CURRENT to stringResource(R.string.mode_current)
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("load_mode_selector")
        ) {
            loadModes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = state.loadInputMode == mode,
                    onClick = { onLoadInputModeChanged(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = loadModes.size),
                    modifier = Modifier.testTag("load_mode_${mode.name.lowercase()}")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        AnimatedContent(
            targetState = state.loadInputMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "load_mode_switch"
        ) { mode ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mode == LoadInputMode.POWER) {
                    FieldCodeHeader(
                        fieldCode = "IN-04a",
                        label = stringResource(R.string.label_power)
                    )
                    val powerError = errorTextFor(state.fieldErrors[InputFieldKey.POWER])
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = state.powerInput,
                            onValueChange = onPowerChanged,
                            placeholder = { Text(if (state.powerUnit == PowerUnit.KW) "3,5" else "3500") },
                            isError = powerError != null,
                            supportingText = powerError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            textStyle = MonoTypography.metricValue,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("power_input")
                        )

                        val unitOptions = listOf(
                            PowerUnit.W to stringResource(R.string.unit_watt),
                            PowerUnit.KW to stringResource(R.string.unit_kilowatt)
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .width(126.dp)
                                .testTag("power_unit_selector")
                        ) {
                            unitOptions.forEachIndexed { index, (unit, symbol) ->
                                SegmentedButton(
                                    selected = state.powerUnit == unit,
                                    onClick = { onPowerUnitChanged(unit) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = unitOptions.size),
                                    modifier = Modifier.testTag("power_unit_${unit.name.lowercase()}")
                                ) {
                                    Text(symbol, style = MonoTypography.badge)
                                }
                            }
                        }
                    }
                } else {
                    FieldCodeHeader(
                        fieldCode = "IN-05",
                        label = stringResource(R.string.label_current)
                    )
                    val currentError = errorTextFor(state.fieldErrors[InputFieldKey.CURRENT])
                    OutlinedTextField(
                        value = state.currentInput,
                        onValueChange = onCurrentChanged,
                        placeholder = { Text("20") },
                        suffix = { Text("А", style = MonoTypography.tableCell) },
                        isError = currentError != null,
                        supportingText = currentError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        textStyle = MonoTypography.metricValue,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("current_input")
                    )
                }

                // IN-04b: Коэффициент мощности cos φ (заблокирован на 1,0 для DC)
                val showCosPhi = mode == LoadInputMode.POWER || state.networkType != NetworkType.DC
                if (showCosPhi) {
                    val isDc = state.networkType == NetworkType.DC
                    FieldCodeHeader(
                        fieldCode = "IN-04b",
                        label = stringResource(R.string.label_cos_phi),
                        trailingBadge = if (isDc) "DC = 1,0" else null
                    )
                    val cosPhiError = errorTextFor(state.fieldErrors[InputFieldKey.COS_PHI])
                    OutlinedTextField(
                        value = if (isDc) "1,0" else state.cosPhiInput,
                        onValueChange = onCosPhiChanged,
                        enabled = !isDc,
                        trailingIcon = if (isDc) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = stringResource(R.string.hint_dc_cos_phi_locked),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        isError = !isDc && cosPhiError != null,
                        supportingText = {
                            when {
                                isDc -> Text(stringResource(R.string.hint_dc_cos_phi_locked))
                                cosPhiError != null -> Text(cosPhiError)
                                mode == LoadInputMode.CURRENT -> Text("Используется для расчёта ΔU и sin φ (по умолч. 0,95)")
                            }
                        },
                        singleLine = true,
                        textStyle = MonoTypography.metricValue,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cos_phi_input")
                    )
                }
            }
        }
    }

    // 3. Основной блок: Трасса и потери (IN-06, IN-07)
    EngineeringSectionCard(
        title = stringResource(R.string.section_line),
        icon = Icons.Filled.Straighten
    ) {
        FieldCodeHeader(
            fieldCode = "IN-06",
            label = stringResource(R.string.label_length)
        )
        val lengthError = errorTextFor(state.fieldErrors[InputFieldKey.LENGTH])
        OutlinedTextField(
            value = state.lengthInput,
            onValueChange = onLengthChanged,
            placeholder = { Text("25") },
            suffix = { Text("м", style = MonoTypography.tableCell) },
            isError = lengthError != null,
            supportingText = lengthError?.let { msg -> { Text(msg) } },
            singleLine = true,
            textStyle = MonoTypography.metricValue,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("length_input")
        )

        FieldCodeHeader(
            fieldCode = "IN-07",
            label = stringResource(R.string.label_voltage_drop)
        )
        val dropError = errorTextFor(state.fieldErrors[InputFieldKey.VOLTAGE_DROP])
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = state.maxVoltageDropInput,
                onValueChange = onMaxVoltageDropChanged,
                suffix = { Text("%", style = MonoTypography.tableCell) },
                isError = dropError != null,
                supportingText = dropError?.let { msg -> { Text(msg) } },
                singleLine = true,
                textStyle = MonoTypography.metricValue,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("voltage_drop_input")
            )

            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(3, 5).forEach { pct ->
                    FilterChip(
                        selected = state.maxVoltageDropInput.trim() == pct.toString(),
                        onClick = { onVoltageDropPresetSelected(pct) },
                        label = { Text("$pct%", style = MonoTypography.badge) },
                        modifier = Modifier.testTag("voltage_drop_preset_$pct")
                    )
                }
            }
        }
    }

    // 4. Основной блок: Проводник и способ прокладки (IN-08, IN-09)
    EngineeringSectionCard(
        title = stringResource(R.string.section_conductor),
        icon = Icons.Filled.Cable
    ) {
        FieldCodeHeader(
            fieldCode = "IN-08",
            label = stringResource(R.string.label_material),
            trailingBadge = if (state.material == ConductorMaterial.COPPER) "ρ20=0,0175" else "ρ20=0,028"
        )

        val materialOptions = listOf(
            ConductorMaterial.COPPER to stringResource(R.string.material_copper),
            ConductorMaterial.ALUMINUM to stringResource(R.string.material_aluminum)
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("material_selector")
        ) {
            materialOptions.forEachIndexed { index, (mat, label) ->
                SegmentedButton(
                    selected = state.material == mat,
                    onClick = { onMaterialChanged(mat) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = materialOptions.size),
                    modifier = Modifier.testTag("material_${mat.name.lowercase()}")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        FieldCodeHeader(
            fieldCode = "IN-09",
            label = stringResource(R.string.label_laying_method),
            trailingBadge = "Норма +${state.layingMethod.defaultAmbientTempC} °C"
        )

        var layingExpanded by remember { mutableStateOf(false) }
        val layingText = when (state.layingMethod) {
            LayingMethod.OPEN -> stringResource(R.string.laying_open)
            LayingMethod.HIDDEN -> stringResource(R.string.laying_hidden)
            LayingMethod.GROUND -> stringResource(R.string.laying_ground)
        }

        ExposedDropdownMenuBox(
            expanded = layingExpanded,
            onExpandedChange = { layingExpanded = !layingExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = layingText,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = layingExpanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("laying_method_dropdown")
            )

            ExposedDropdownMenu(
                expanded = layingExpanded,
                onDismissRequest = { layingExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.laying_open)) },
                    onClick = {
                        onLayingMethodChanged(LayingMethod.OPEN)
                        layingExpanded = false
                    },
                    modifier = Modifier.testTag("laying_option_open")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.laying_hidden)) },
                    onClick = {
                        onLayingMethodChanged(LayingMethod.HIDDEN)
                        layingExpanded = false
                    },
                    modifier = Modifier.testTag("laying_option_hidden")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.laying_ground)) },
                    onClick = {
                        onLayingMethodChanged(LayingMethod.GROUND)
                        layingExpanded = false
                    },
                    modifier = Modifier.testTag("laying_option_ground")
                )
            }
        }
    }

    // 5. Скрываемый блок: Дополнительные условия прокладки (IN-10..IN-14)
    AdvancedConditionsCard(
        state = state,
        onToggleExpanded = onToggleAdvancedSection,
        onAmbientTempChanged = onAmbientTempChanged,
        onCableCountChanged = onCableCountChanged,
        onCableCountDelta = onCableCountDelta,
        onInsulationTypeChanged = onInsulationTypeChanged,
        onResistivityTempModeChanged = onResistivityTempModeChanged,
        onFrequencyChanged = onFrequencyChanged,
        tempFactors = tempFactors,
        bundleFactors = bundleFactors
    )
}

@Composable
private fun EngineeringSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}

@Composable
private fun SaveCalculationDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var label by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_save_title)) },
        text = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(60) },
                label = { Text(stringResource(R.string.dialog_save_label_hint)) },
                placeholder = { Text(stringResource(R.string.dialog_save_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_label_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(label) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("confirm_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun errorTextFor(error: FieldValidationError?): String? {
    return when (error) {
        null -> null
        FieldValidationError.REQUIRED -> stringResource(R.string.error_required)
        FieldValidationError.INVALID_NUMBER -> stringResource(R.string.error_invalid_number)
        FieldValidationError.MUST_BE_POSITIVE -> stringResource(R.string.error_must_be_positive)
        FieldValidationError.COS_PHI_RANGE -> stringResource(R.string.error_cos_phi_range)
        FieldValidationError.VOLTAGE_DROP_RANGE -> stringResource(R.string.error_voltage_drop_range)
        FieldValidationError.CABLE_COUNT_MIN -> stringResource(R.string.error_cable_count_min)
    }
}

private fun samplePreviewState(advancedExpanded: Boolean): CalculatorUiState {
    val outcome = CableCalculationEngine.calculate(
        CableInput(
            networkType = NetworkType.AC_3P,
            voltageVolts = 380.0,
            loadInputMode = LoadInputMode.POWER,
            powerValue = 75.0,
            powerUnit = PowerUnit.KW,
            cosPhi = 0.85,
            directCurrentAmps = null,
            lengthMeters = 140.0,
            maxVoltageDropPercent = 5.0,
            material = ConductorMaterial.COPPER,
            layingMethod = LayingMethod.HIDDEN,
            ambientTempC = 25,
            cableCount = 1,
            insulationType = InsulationType.PVC_RUBBER_70,
            resistivityTempMode = ResistivityTempMode.CONSERVATIVE,
            frequencyHz = 50.0
        )
    )
    return CalculatorUiState(
        networkType = NetworkType.AC_3P,
        voltageInput = "380",
        loadInputMode = LoadInputMode.POWER,
        powerInput = "75",
        powerUnit = PowerUnit.KW,
        cosPhiInput = "0,85",
        lengthInput = "140",
        maxVoltageDropInput = "5",
        material = ConductorMaterial.COPPER,
        layingMethod = LayingMethod.HIDDEN,
        advancedSectionExpanded = advancedExpanded,
        outcome = outcome
    )
}

@Preview(name = "Calculator — Light Theme", showBackground = true, heightDp = 1200)
@Composable
private fun CalculatorScreenLightPreview() {
    SecheniePueTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CalculatorScreen(
                state = samplePreviewState(advancedExpanded = false),
                onNetworkTypeChanged = {},
                onVoltageChanged = {},
                onVoltagePresetSelected = {},
                onLoadInputModeChanged = {},
                onPowerChanged = {},
                onPowerUnitChanged = {},
                onCosPhiChanged = {},
                onCurrentChanged = {},
                onLengthChanged = {},
                onMaxVoltageDropChanged = {},
                onVoltageDropPresetSelected = {},
                onMaterialChanged = {},
                onLayingMethodChanged = {},
                onToggleAdvancedSection = {},
                onAmbientTempChanged = {},
                onCableCountChanged = {},
                onCableCountDelta = {},
                onInsulationTypeChanged = {},
                onResistivityTempModeChanged = {},
                onFrequencyChanged = {},
                onStepUpSection = {},
                onClearOverride = {},
                onApplyExample = {},
                onSaveCalculation = {}
            )
        }
    }
}

@Preview(
    name = "Calculator — Dark Theme (Expanded IN-10..IN-14)",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    heightDp = 1600
)
@Composable
private fun CalculatorScreenDarkPreview() {
    SecheniePueTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CalculatorScreen(
                state = samplePreviewState(advancedExpanded = true),
                onNetworkTypeChanged = {},
                onVoltageChanged = {},
                onVoltagePresetSelected = {},
                onLoadInputModeChanged = {},
                onPowerChanged = {},
                onPowerUnitChanged = {},
                onCosPhiChanged = {},
                onCurrentChanged = {},
                onLengthChanged = {},
                onMaxVoltageDropChanged = {},
                onVoltageDropPresetSelected = {},
                onMaterialChanged = {},
                onLayingMethodChanged = {},
                onToggleAdvancedSection = {},
                onAmbientTempChanged = {},
                onCableCountChanged = {},
                onCableCountDelta = {},
                onInsulationTypeChanged = {},
                onResistivityTempModeChanged = {},
                onFrequencyChanged = {},
                onStepUpSection = {},
                onClearOverride = {},
                onApplyExample = {},
                onSaveCalculation = {}
            )
        }
    }
}

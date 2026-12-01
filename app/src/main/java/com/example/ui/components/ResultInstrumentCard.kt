package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.FormatUtils
import com.example.domain.LimitingCriterion
import com.example.domain.NetworkType
import com.example.ui.theme.LocalEngineeringColors
import com.example.ui.theme.MonoTypography

@Composable
fun ResultInstrumentCard(
    outcome: CalculationOutcome,
    material: ConductorMaterial,
    networkType: NetworkType,
    onStepUpSection: (Double) -> Unit,
    onClearOverride: () -> Unit,
    onSaveClick: () -> Unit,
    onApplyExample: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val engColors = LocalEngineeringColors.current
    val panelBg = engColors.instrumentPanelBg
    val panelAccent = engColors.instrumentPanelAccent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("result_instrument_card"),
        shape = MaterialTheme.shapes.large,
        color = panelBg,
        contentColor = Color(0xFFF0F4F8),
        border = BorderStroke(1.dp, Color(0xFF2D3B4B)),
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val step = 24.dp.toPx()
                    val gridColor = Color(0x1282B8E8)
                    var x = step
                    while (x < size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(panelAccent, Color(0xFF4A88C7))
                        ),
                        size = Size(size.width, 3.dp.toPx())
                    )
                }
                .padding(18.dp)
        ) {
            AnimatedContent(
                targetState = outcome,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "result_card_content"
            ) { currentOutcome ->
                when (currentOutcome) {
                    is CalculationOutcome.AwaitingInput -> {
                        AwaitingInputContent(
                            material = material,
                            networkType = networkType,
                            onApplyExample = onApplyExample
                        )
                    }

                    is CalculationOutcome.ValidationError -> {
                        ValidationErrorContent()
                    }

                    is CalculationOutcome.AmbientOverheatError -> {
                        AmbientOverheatContent(outcome = currentOutcome)
                    }

                    is CalculationOutcome.ExceedsMaxSection -> {
                        ExceedsMaxSectionContent(outcome = currentOutcome)
                    }

                    is CalculationOutcome.InductiveLimitExceeded -> {
                        InductiveLimitContent(outcome = currentOutcome)
                    }

                    is CalculationOutcome.Success -> {
                        SuccessResultContent(
                            result = currentOutcome,
                            material = material,
                            networkType = networkType,
                            accentColor = panelAccent,
                            onStepUpSection = onStepUpSection,
                            onClearOverride = onClearOverride,
                            onSaveClick = onSaveClick
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AwaitingInputContent(
    material: ConductorMaterial,
    networkType: NetworkType,
    onApplyExample: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CableCrossSectionDiagram(
                sectionMm2 = null,
                material = material,
                loadedCores = networkType.loadedCores,
                contentDesc = stringResource(R.string.cd_cable_diagram),
                modifier = Modifier.size(74.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.result_awaiting_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFFF0F4F8)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.result_awaiting_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFA7B7C8)
                )
            }
        }

        HorizontalDivider(color = Color(0xFF283645))

        Text(
            text = "Быстрые типовые расчёты:",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF8FA4B8)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickScenarioChip(
                text = "Розетки 3,5 кВт · 12 м",
                testTag = "quick_preset_sockets",
                onClick = { onApplyExample(0) }
            )
            QuickScenarioChip(
                text = "Цех 3ф 75 кВт · 140 м",
                testTag = "quick_preset_3p_75kw",
                onClick = { onApplyExample(1) }
            )
            QuickScenarioChip(
                text = "Ввод Al земля 90 кВт · 220 м",
                testTag = "quick_preset_al_ground",
                onClick = { onApplyExample(2) }
            )
        }
    }
}

@Composable
private fun QuickScenarioChip(
    text: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF202E3D),
        border = BorderStroke(1.dp, Color(0xFF36495E)),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = text,
            style = MonoTypography.badge,
            color = Color(0xFFDCE6F0),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun ValidationErrorContent() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = Color(0xFFF87171),
            modifier = Modifier.size(36.dp)
        )
        Column {
            Text(
                text = stringResource(R.string.result_validation_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFFECACA)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.result_validation_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA7B7C8)
            )
        }
    }
}

@Composable
private fun AmbientOverheatContent(outcome: CalculationOutcome.AmbientOverheatError) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("err02_overheat_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Thermostat,
                contentDescription = null,
                tint = Color(0xFFF87171),
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = stringResource(R.string.err02_overheat_title),
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFFECACA)
            )
        }
        Text(
            text = stringResource(R.string.err02_overheat_message),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFE5EDF5)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF33181C))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricMiniBlock(
                label = "Среда Tокр",
                value = FormatUtils.formatSignedTemp(outcome.ambientTempC),
                valueColor = Color(0xFFF87171)
            )
            MetricMiniBlock(
                label = "Предел изоляции Tмакс",
                value = "+${outcome.maxInsulationTempC} °C",
                valueColor = Color(0xFFFDE68A)
            )
        }
    }
}

@Composable
private fun ExceedsMaxSectionContent(outcome: CalculationOutcome.ExceedsMaxSection) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("warn01_exceeds_max_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = stringResource(R.string.warn01_exceeds_max_title),
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFFDE68A)
            )
        }

        Text(
            text = stringResource(R.string.warn01_exceeds_max_message),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFE5EDF5)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202B38))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricMiniBlock(
                label = "Ток I / Iэкв",
                value = "${FormatUtils.formatTwoDecimals(outcome.calculatedCurrentAmps)} / ${FormatUtils.formatTwoDecimals(outcome.equivalentCurrentAmps)} А",
                valueColor = Color(0xFFFDE68A)
            )
            MetricMiniBlock(
                label = "Iтабл (240 мм²)",
                value = "${outcome.maxPueAmpsFor240} А",
                valueColor = Color(0xFFA7B7C8)
            )
        }
    }
}

@Composable
private fun InductiveLimitContent(outcome: CalculationOutcome.InductiveLimitExceeded) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("warn02_inductive_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = stringResource(R.string.warn02_inductive_title),
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFFDE68A)
            )
        }

        Text(
            text = stringResource(R.string.warn02_inductive_message),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFE5EDF5)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202B38))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricMiniBlock(
                label = "ΔU при 240 мм²",
                value = "${FormatUtils.formatTwoDecimals(outcome.dropAt240Volts)} В (${FormatUtils.formatTwoDecimals(outcome.dropAt240Percent)}%)",
                valueColor = Color(0xFFF87171)
            )
            MetricMiniBlock(
                label = "Вклад X0",
                value = "${FormatUtils.formatTwoDecimals(outcome.reactiveDropVolts)} В",
                valueColor = Color(0xFFFDE68A)
            )
            MetricMiniBlock(
                label = "Лимит ΔUдоп",
                value = "${FormatUtils.formatTwoDecimals(outcome.allowedDropVolts)} В",
                valueColor = Color(0xFFA7B7C8)
            )
        }
    }
}

@Composable
private fun SuccessResultContent(
    result: CalculationOutcome.Success,
    material: ConductorMaterial,
    networkType: NetworkType,
    accentColor: Color,
    onStepUpSection: (Double) -> Unit,
    onClearOverride: () -> Unit,
    onSaveClick: () -> Unit
) {
    val criterionLabel = when (result.limitingCriterion) {
        LimitingCriterion.HEATING_PUE -> stringResource(R.string.result_criterion_heating)
        LimitingCriterion.VOLTAGE_DROP -> stringResource(R.string.result_criterion_voltage_drop)
        LimitingCriterion.MANUAL_STEP_UP -> stringResource(R.string.result_criterion_manual)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Верхний акцентный блок: Схема кабеля + Итоговое сечение
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CableCrossSectionDiagram(
                sectionMm2 = result.recommendedSectionMm2,
                material = material,
                loadedCores = networkType.loadedCores,
                contentDesc = stringResource(R.string.cd_cable_diagram),
                modifier = Modifier.size(84.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.result_title_recommended).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF93A8BE)
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = FormatUtils.formatSection(result.recommendedSectionMm2),
                        style = MonoTypography.heroValue,
                        color = accentColor,
                        modifier = Modifier.testTag("result_section_value")
                    )
                    Text(
                        text = stringResource(R.string.result_unit_mm2),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFD5E1ED),
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF233244),
                        border = BorderStroke(1.dp, Color(0xFF394E66))
                    ) {
                        Text(
                            text = criterionLabel,
                            style = MonoTypography.badge,
                            color = Color(0xFFBBD7F2),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF2A2420),
                        border = BorderStroke(1.dp, Color(0xFF5D3A24))
                    ) {
                        Text(
                            text = "${networkType.loadedCores}×${FormatUtils.formatSection(result.recommendedSectionMm2)} ${material.symbol}",
                            style = MonoTypography.badge,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (result.isManuallySteppedUp) {
            Surface(
                onClick = onClearOverride,
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF1F2D3D),
                border = BorderStroke(1.dp, Color(0xFF3C5570)),
                modifier = Modifier.testTag("reset_override_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = Color(0xFF82B8E8),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.result_reset_override),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF82B8E8)
                    )
                }
            }
        }

        HorizontalDivider(color = Color(0xFF283645))

        // Строка 1: Расчётный ток + Фактический допустимый ток с расшифровкой Kt × Kn
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryTile(
                label = stringResource(R.string.result_calc_current),
                value = "${FormatUtils.formatTwoDecimals(result.calculatedCurrentAmps)} А",
                subLabel = "SΔU=${FormatUtils.formatTwoDecimals(result.sectionByVoltageDropMm2)} · SI=${FormatUtils.formatSection(result.sectionByHeatingMm2)} мм²",
                valueColor = Color(0xFFF0F4F8),
                modifier = Modifier
                    .weight(1f)
                    .testTag("result_current_tile")
            )

            val factorBreakdown = "Баз. ${result.basePueCurrentAmps} А × Kt(${FormatUtils.formatTwoDecimals(result.ktFactor)}) × Kn(${FormatUtils.formatTwoDecimals(result.knFactor)})"
            TelemetryTile(
                label = stringResource(R.string.result_allowable_current),
                value = "${FormatUtils.formatTwoDecimals(result.allowableCurrentAmps)} А",
                subLabel = factorBreakdown,
                valueColor = Color(0xFF7DD3FC),
                modifier = Modifier
                    .weight(1f)
                    .testTag("result_allowable_current_tile")
            )
        }

        // Строка 2: Фактические потери ΔU (с вкладом X0 при S >= 35) + Защитный автомат
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val dropColor = if (result.isWithinVoltageDropLimit) Color(0xFF4ADE80) else Color(0xFFF87171)
            val dropSub = buildString {
                if (result.isWithinVoltageDropLimit) {
                    append("✓ Норма ≤ ${FormatUtils.formatSection(result.maxAllowedVoltageDropPercent)}%")
                } else {
                    append("✕ Выше ${FormatUtils.formatSection(result.maxAllowedVoltageDropPercent)}%")
                }
                if (result.inductanceApplied) {
                    append("\nX0: ${FormatUtils.formatTwoDecimals(result.reactiveDropVolts)} В (${FormatUtils.formatOneDecimal(result.reactiveDropSharePercent)}%)")
                }
            }
            TelemetryTile(
                label = stringResource(R.string.result_actual_drop),
                value = "${FormatUtils.formatTwoDecimals(result.actualVoltageDropVolts)} В (${FormatUtils.formatTwoDecimals(result.actualVoltageDropPercent)}%)",
                subLabel = dropSub,
                valueColor = dropColor,
                subLabelColor = if (result.inductanceApplied) Color(0xFFBBD7F2) else dropColor,
                modifier = Modifier
                    .weight(1f)
                    .testTag("result_voltage_drop_tile")
            )

            val breakerText = result.recommendedBreakerAmps?.let { "$it А" }
                ?: stringResource(R.string.result_breaker_nonstandard)
            val breakerColor = if (result.breakerMatchesCable) Color(0xFF4ADE80) else Color(0xFFFBBF24)
            val breakerSub = when {
                result.breakerMatchesCable && result.recommendedBreakerAmps != null -> {
                    "I ≤ ${result.recommendedBreakerAmps} А ≤ ${FormatUtils.formatOneDecimal(result.allowableCurrentAmps)} А"
                }
                result.recommendedBreakerAmps != null && result.suggestedNextSectionMm2 != null -> {
                    "Нужно ${FormatUtils.formatSection(result.suggestedNextSectionMm2)} мм² для ${result.recommendedBreakerAmps} А"
                }
                else -> "Требуется спец. защита"
            }
            TelemetryTile(
                label = stringResource(R.string.result_breaker),
                value = breakerText,
                subLabel = breakerSub,
                valueColor = breakerColor,
                subLabelColor = if (result.breakerMatchesCable) Color(0xFF93A8BE) else Color(0xFFFBBF24),
                modifier = Modifier
                    .weight(1f)
                    .testTag("result_breaker_tile")
            )
        }

        // Информационная полоса теплового расчёта (FR-CALC-03: T_расч и ρ_T)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1A2531))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Thermostat,
                    contentDescription = null,
                    tint = Color(0xFFF28B4E),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Tжилы = ${FormatUtils.formatOneDecimal(result.calculatedCoreTempC)} °C",
                    style = MonoTypography.badge,
                    color = Color(0xFFDCE6F0),
                    modifier = Modifier.testTag("result_core_temp_text")
                )
            }
            Text(
                text = "ρT = ${FormatUtils.formatResistivity(result.effectiveResistivity)} Ом·мм²/м",
                style = MonoTypography.badge,
                color = Color(0xFF9FB4C9),
                modifier = Modifier.testTag("result_resistivity_text")
            )
        }

        // График зависимости падения напряжения ΔU от длины кабеля L и оценка запаса по длине
        VoltageDropLengthChart(
            result = result,
            material = material,
            accentColor = accentColor
        )

        // Баннер согласования автомата (если I <= I_н <= I_доп.факт не выполнилось)
        if (!result.breakerMatchesCable) {
            val msg = if (result.recommendedBreakerAmps != null) {
                stringResource(
                    R.string.result_breaker_step_up_msg,
                    result.recommendedBreakerAmps,
                    FormatUtils.formatTwoDecimals(result.allowableCurrentAmps)
                )
            } else {
                stringResource(R.string.result_breaker_over_400_msg)
            }
            WarningActionBanner(
                icon = Icons.Filled.WarningAmber,
                title = stringResource(R.string.result_breaker_step_up_title),
                message = msg,
                accentColor = Color(0xFFFBBF24),
                bgColor = Color(0xFF33260F),
                actionText = result.suggestedNextSectionMm2?.let { nextS ->
                    stringResource(R.string.result_action_step_up, FormatUtils.formatSection(nextS))
                },
                onAction = result.suggestedNextSectionMm2?.let { nextS -> { onStepUpSection(nextS) } },
                testTag = "breaker_step_up_banner"
            )
        }

        // WARN-03: N_каб > 12
        if (result.bundleCountExceeds12Warning) {
            WarningActionBanner(
                icon = Icons.Filled.WarningAmber,
                title = stringResource(R.string.warn03_bundle_title),
                message = stringResource(R.string.warn03_bundle_message),
                accentColor = Color(0xFFFBBF24),
                bgColor = Color(0xFF2E2310),
                actionText = null,
                onAction = null,
                testTag = "warn03_bundle_banner"
            )
        }

        // WARN-04: Механическая прочность при скрытой прокладке
        if (result.mechanicalStrengthMinSectionMm2 != null) {
            val mechMessage = if (material == ConductorMaterial.COPPER) {
                stringResource(R.string.warn04_mech_strength_message_cu)
            } else {
                stringResource(R.string.warn04_mech_strength_message_al)
            }
            WarningActionBanner(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.warn04_mech_strength_title),
                message = mechMessage,
                accentColor = Color(0xFF7DD3FC),
                bgColor = Color(0xFF15293B),
                actionText = stringResource(
                    R.string.result_action_step_up,
                    FormatUtils.formatSection(result.mechanicalStrengthMinSectionMm2)
                ),
                onAction = { onStepUpSection(result.mechanicalStrengthMinSectionMm2) },
                testTag = "warn04_mech_strength_banner"
            )
        }

        // Кнопка сохранения расчёта в историю
        FilledTonalButton(
            onClick = onSaveClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_calculation_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Color(0xFF253547),
                contentColor = Color(0xFFF0F4F8)
            )
        ) {
            Icon(
                imageVector = Icons.Filled.BookmarkAdd,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_save_history),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    subLabel: String,
    valueColor: Color,
    subLabelColor: Color = Color(0xFF93A8BE),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E2936))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF8FA4B8)
        )
        Text(
            text = value,
            style = MonoTypography.metricValue,
            color = valueColor
        )
        Text(
            text = subLabel,
            style = MaterialTheme.typography.bodySmall,
            color = subLabelColor
        )
    }
}

@Composable
private fun MetricMiniBlock(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF8FA4B8)
        )
        Text(
            text = value,
            style = MonoTypography.metricValue,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WarningActionBanner(
    icon: ImageVector,
    title: String,
    message: String,
    accentColor: Color,
    bgColor: Color,
    actionText: String?,
    onAction: (() -> Unit)?,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .padding(12.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFE2EBF4)
        )
        if (actionText != null && onAction != null) {
            OutlinedButton(
                onClick = onAction,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                modifier = Modifier.height(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.TrendingUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.FormatUtils
import com.example.ui.theme.MonoTypography
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * Расчётная модель графика зависимости падения напряжения ΔU(L) от длины кабеля.
 */
data class VoltageDropChartData(
    val sectionMm2: Double,
    val currentLengthMeters: Double,
    val currentDropPercent: Double,
    val currentDropVolts: Double,
    val maxAllowedDropPercent: Double,
    val dropPercentPerMeter: Double,
    val dropVoltsPerMeter: Double,
    val maxAllowableLengthMeters: Double,
    val lengthMarginMeters: Double,
    val lengthMarginPercent: Double,
    val chartMaxLengthMeters: Double,
    val chartMaxDropPercent: Double
) {
    fun dropPercentAt(lengthMeters: Double): Double =
        (lengthMeters.coerceAtLeast(0.0)) * dropPercentPerMeter

    fun dropVoltsAt(lengthMeters: Double): Double =
        (lengthMeters.coerceAtLeast(0.0)) * dropVoltsPerMeter
}

object VoltageDropChartMath {

    fun buildChartData(result: CalculationOutcome.Success): VoltageDropChartData {
        val safeLength = result.lineLengthMeters.coerceAtLeast(0.001)
        val dropPercentPerMeter = result.actualVoltageDropPercent / safeLength
        val dropVoltsPerMeter = result.actualVoltageDropVolts / safeLength

        val maxAllowableLength = if (dropPercentPerMeter > 1e-9) {
            result.maxAllowedVoltageDropPercent / dropPercentPerMeter
        } else {
            safeLength * 2.0
        }

        val marginMeters = maxAllowableLength - safeLength
        val marginPercent = (marginMeters / safeLength) * 100.0

        // Масштабируем ось X так, чтобы были видны и текущая длина L, и предел L_макс
        val rawMaxLength = max(safeLength * 1.25, maxAllowableLength * 1.15)
            .coerceAtMost(max(safeLength * 12.0, maxAllowableLength * 1.15).coerceAtMost(50_000.0))
        val chartMaxLength = niceAxisCeiling(rawMaxLength.coerceAtLeast(1.0))

        val dropAtChartMax = chartMaxLength * dropPercentPerMeter
        val rawMaxDrop = max(
            result.maxAllowedVoltageDropPercent * 1.25,
            max(result.actualVoltageDropPercent * 1.15, dropAtChartMax.coerceAtMost(result.maxAllowedVoltageDropPercent * 1.6))
        )
        val chartMaxDrop = niceAxisCeiling(rawMaxDrop.coerceAtLeast(1.0))

        return VoltageDropChartData(
            sectionMm2 = result.recommendedSectionMm2,
            currentLengthMeters = safeLength,
            currentDropPercent = result.actualVoltageDropPercent,
            currentDropVolts = result.actualVoltageDropVolts,
            maxAllowedDropPercent = result.maxAllowedVoltageDropPercent,
            dropPercentPerMeter = dropPercentPerMeter,
            dropVoltsPerMeter = dropVoltsPerMeter,
            maxAllowableLengthMeters = maxAllowableLength,
            lengthMarginMeters = marginMeters,
            lengthMarginPercent = marginPercent,
            chartMaxLengthMeters = chartMaxLength,
            chartMaxDropPercent = chartMaxDrop
        )
    }

    internal fun niceAxisCeiling(value: Double): Double {
        if (value <= 0.0) return 1.0
        val exponent = floor(log10(value))
        val magnitude = 10.0.pow(exponent)
        val fraction = value / magnitude
        val niceFraction = when {
            fraction <= 1.0 -> 1.0
            fraction <= 1.2 -> 1.2
            fraction <= 1.5 -> 1.5
            fraction <= 2.0 -> 2.0
            fraction <= 2.5 -> 2.5
            fraction <= 3.0 -> 3.0
            fraction <= 4.0 -> 4.0
            fraction <= 5.0 -> 5.0
            fraction <= 6.0 -> 6.0
            fraction <= 8.0 -> 8.0
            else -> 10.0
        }
        return niceFraction * magnitude
    }
}

/**
 * Интерактивный инженерный график зависимости падения напряжения ΔU (%) от длины кабеля L (м)
 * для выбранного сечения. Показывает рабочую точку, линию допуска ΔUдоп, предел Lмакс и запас по длине.
 */
@Composable
fun VoltageDropLengthChart(
    result: CalculationOutcome.Success,
    material: ConductorMaterial,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val chartData = remember(
        result.recommendedSectionMm2,
        result.lineLengthMeters,
        result.actualVoltageDropPercent,
        result.actualVoltageDropVolts,
        result.maxAllowedVoltageDropPercent
    ) {
        VoltageDropChartMath.buildChartData(result)
    }

    // Длина, инспектируемая пользователем касанием/перетаскиванием (null = показываем расчётную точку)
    var scrubbedLengthMeters by remember(chartData) { mutableStateOf<Double?>(null) }

    val safeGreen = Color(0xFF4ADE80)
    val limitRed = Color(0xFFF87171)
    val curveBlue = Color(0xFF38BDF8)
    val gridColor = Color(0xFF2B3B4E)
    val axisLabelColor = Color(0xFF93A8BE)
    val textMeasurer = rememberTextMeasurer()

    val hasPositiveMargin = chartData.lengthMarginMeters >= -1e-6
    val marginColor = if (hasPositiveMargin) safeGreen else limitRed
    val marginBadgeText = if (hasPositiveMargin) {
        "+${formatLengthCompact(chartData.lengthMarginMeters)} м (+${ceil(chartData.lengthMarginPercent).toInt()}%)"
    } else {
        "${formatLengthCompact(chartData.lengthMarginMeters)} м"
    }

    val chartContentDesc = stringResource(R.string.cd_voltage_drop_chart)
    val limitLabelText = stringResource(
        R.string.chart_limit_label,
        FormatUtils.formatSection(chartData.maxAllowedDropPercent)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF192430))
            .padding(12.dp)
            .testTag("voltage_drop_chart_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Заголовок графика + бейдж запаса по длине
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.ShowChart,
                    contentDescription = null,
                    tint = curveBlue,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${stringResource(R.string.chart_title_du_vs_length)} (${FormatUtils.formatSection(chartData.sectionMm2)} мм² ${material.symbol})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFE5EDF5)
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (hasPositiveMargin) Color(0xFF163426) else Color(0xFF3A1B1E),
                border = BorderStroke(1.dp, marginColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = marginBadgeText,
                    style = MonoTypography.badge,
                    color = marginColor,
                    modifier = Modifier
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("chart_margin_badge")
                )
            }
        }

        // Интерактивная строка осмотра точки (при касании/перетаскивании по графику)
        val activeInspectLength = scrubbedLengthMeters
        if (activeInspectLength != null) {
            val inspectedDropPct = chartData.dropPercentAt(activeInspectLength)
            val inspectedDropVolts = chartData.dropVoltsAt(activeInspectLength)
            val within = inspectedDropPct <= chartData.maxAllowedDropPercent + 1e-6
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF223142))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "L = ${formatLengthCompact(activeInspectLength)} м → ΔU = ${FormatUtils.formatTwoDecimals(inspectedDropPct)}% (${FormatUtils.formatTwoDecimals(inspectedDropVolts)} В)",
                    style = MonoTypography.badge,
                    color = Color(0xFFF0F4F8)
                )
                Text(
                    text = if (within) stringResource(R.string.chart_status_within) else stringResource(R.string.chart_status_exceeded),
                    style = MonoTypography.badge,
                    color = if (within) safeGreen else limitRed
                )
            }
        } else {
            Text(
                text = stringResource(R.string.chart_hint_scrub),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF7D93A8)
            )
        }

        // Интерактивный Canvas-график ΔU(L)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(192.dp)
                .semantics { contentDescription = chartContentDesc }
                .testTag("voltage_drop_length_chart")
                .pointerInput(chartData) {
                    val leftPadPx = 42.dp.toPx()
                    val rightPadPx = 12.dp.toPx()
                    fun xToLength(touchX: Float): Double {
                        val plotW = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                        val fraction = ((touchX - leftPadPx) / plotW).coerceIn(0f, 1f)
                        return fraction.toDouble() * chartData.chartMaxLengthMeters
                    }
                    detectTapGestures(
                        onTap = { offset ->
                            scrubbedLengthMeters = xToLength(offset.x)
                        }
                    )
                }
                .pointerInput(chartData) {
                    val leftPadPx = 42.dp.toPx()
                    val rightPadPx = 12.dp.toPx()
                    fun xToLength(touchX: Float): Double {
                        val plotW = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                        val fraction = ((touchX - leftPadPx) / plotW).coerceIn(0f, 1f)
                        return fraction.toDouble() * chartData.chartMaxLengthMeters
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            scrubbedLengthMeters = xToLength(offset.x)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubbedLengthMeters = xToLength(change.position.x)
                        }
                    )
                }
        ) {
            val leftPad = 42.dp.toPx()
            val rightPad = 12.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomPad = 26.dp.toPx()

            val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            fun lengthToX(lengthM: Double): Float {
                val frac = (lengthM / chartData.chartMaxLengthMeters).coerceIn(0.0, 1.0)
                return leftPad + (frac * plotWidth).toFloat()
            }

            fun dropToY(dropPct: Double): Float {
                val frac = (dropPct / chartData.chartMaxDropPercent).coerceIn(0.0, 1.0)
                return topPad + plotHeight - (frac * plotHeight).toFloat()
            }

            val axisTextStyle = TextStyle(
                fontFamily = MonoTypography.badge.fontFamily,
                fontSize = 10.sp,
                color = axisLabelColor
            )

            // 1. Горизонтальная сетка и подписи оси Y (ΔU, %)
            val yTicks = 4
            for (i in 0..yTicks) {
                val dropVal = chartData.chartMaxDropPercent * i / yTicks
                val y = dropToY(dropVal)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + plotWidth, y),
                    strokeWidth = if (i == 0) 1.5f else 1f
                )
                val label = "${formatAxisValue(dropVal)}%"
                val measured = textMeasurer.measure(label, style = axisTextStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        y = y - measured.size.height / 2f
                    )
                )
            }

            // 2. Вертикальная сетка и подписи оси X (L, м)
            val xTicks = 4
            for (i in 0..xTicks) {
                val lenVal = chartData.chartMaxLengthMeters * i / xTicks
                val x = lengthToX(lenVal)
                drawLine(
                    color = gridColor,
                    start = Offset(x, topPad),
                    end = Offset(x, topPad + plotHeight),
                    strokeWidth = if (i == 0) 1.5f else 1f
                )
                val label = "${formatAxisValue(lenVal)} м"
                val measured = textMeasurer.measure(label, style = axisTextStyle)
                val rawLabelX = x - measured.size.width / 2f
                val clampedX = rawLabelX.coerceIn(leftPad - 4.dp.toPx(), size.width - measured.size.width)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(x = clampedX, y = topPad + plotHeight + 6.dp.toPx())
                )
            }

            // 3. Зона под кривой: безопасная часть (0..L_макс) и зона превышения (L_макс..max)
            val baselineY = topPad + plotHeight
            val safeEndLength = chartData.maxAllowableLengthMeters.coerceIn(0.0, chartData.chartMaxLengthMeters)
            val safeEndX = lengthToX(safeEndLength)
            val safeEndY = dropToY(chartData.dropPercentAt(safeEndLength))

            val safeAreaPath = Path().apply {
                moveTo(leftPad, baselineY)
                lineTo(safeEndX, safeEndY)
                lineTo(safeEndX, baselineY)
                close()
            }
            drawPath(
                path = safeAreaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x3838BDF8), Color(0x0538BDF8)),
                    startY = topPad,
                    endY = baselineY
                )
            )

            // Конечная точка кривой в пределах области построения
            val maxPlotLength = if (chartData.dropPercentPerMeter > 1e-9) {
                (chartData.chartMaxDropPercent / chartData.dropPercentPerMeter)
                    .coerceAtMost(chartData.chartMaxLengthMeters)
            } else {
                chartData.chartMaxLengthMeters
            }
            val curveEndX = lengthToX(maxPlotLength)
            val curveEndY = dropToY(chartData.dropPercentAt(maxPlotLength))

            if (maxPlotLength > safeEndLength + 1e-6) {
                val exceedAreaPath = Path().apply {
                    moveTo(safeEndX, baselineY)
                    lineTo(safeEndX, safeEndY)
                    lineTo(curveEndX, curveEndY)
                    lineTo(curveEndX, baselineY)
                    close()
                }
                drawPath(
                    path = exceedAreaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x38F87171), Color(0x05F87171)),
                        startY = topPad,
                        endY = baselineY
                    )
                )
            }

            // 4. Горизонтальная пунктирная линия лимита ΔU_доп
            val limitY = dropToY(chartData.maxAllowedDropPercent)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawLine(
                color = limitRed.copy(alpha = 0.9f),
                start = Offset(leftPad, limitY),
                end = Offset(leftPad + plotWidth, limitY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = dashEffect
            )
            val limitTextStyle = TextStyle(
                fontFamily = MonoTypography.badge.fontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = limitRed
            )
            val measuredLimit = textMeasurer.measure(limitLabelText, style = limitTextStyle)
            drawText(
                textLayoutResult = measuredLimit,
                topLeft = Offset(
                    x = leftPad + 6.dp.toPx(),
                    y = (limitY - measuredLimit.size.height - 3.dp.toPx()).coerceAtLeast(topPad)
                )
            )

            // 5. Основная линия кривой ΔU(L)
            drawLine(
                color = curveBlue,
                start = Offset(leftPad, baselineY),
                end = Offset(safeEndX, safeEndY),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (maxPlotLength > safeEndLength + 1e-6) {
                drawLine(
                    color = limitRed,
                    start = Offset(safeEndX, safeEndY),
                    end = Offset(curveEndX, curveEndY),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 6. Маркер предельной длины L_макс (пересечение с ΔU_доп)
            if (chartData.maxAllowableLengthMeters <= chartData.chartMaxLengthMeters + 1e-6) {
                drawLine(
                    color = safeGreen.copy(alpha = 0.65f),
                    start = Offset(safeEndX, safeEndY),
                    end = Offset(safeEndX, baselineY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
                drawCircle(
                    color = Color(0xFF192430),
                    radius = 5.5.dp.toPx(),
                    center = Offset(safeEndX, safeEndY)
                )
                drawCircle(
                    color = safeGreen,
                    radius = 4.dp.toPx(),
                    center = Offset(safeEndX, safeEndY),
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }

            // 7. Маркер текущей расчётной точки (L_расч, ΔU_факт)
            val curX = lengthToX(chartData.currentLengthMeters)
            val curY = dropToY(chartData.currentDropPercent)
            drawLine(
                color = accentColor.copy(alpha = 0.7f),
                start = Offset(curX, curY),
                end = Offset(curX, baselineY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = 9.dp.toPx(),
                center = Offset(curX, curY)
            )
            drawCircle(
                color = accentColor,
                radius = 4.5.dp.toPx(),
                center = Offset(curX, curY)
            )
            drawCircle(
                color = Color(0xFF192430),
                radius = 1.8.dp.toPx(),
                center = Offset(curX, curY)
            )

            // 8. Интерактивный курсор инспекции при касании/перетаскивании
            activeInspectLength?.let { inspectLen ->
                val insX = lengthToX(inspectLen)
                val insDrop = chartData.dropPercentAt(inspectLen)
                val insY = dropToY(insDrop)
                val insColor = if (insDrop <= chartData.maxAllowedDropPercent + 1e-6) Color(0xFFF8FAFC) else limitRed
                drawLine(
                    color = insColor.copy(alpha = 0.55f),
                    start = Offset(insX, topPad),
                    end = Offset(insX, baselineY),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawCircle(
                    color = insColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(insX, insY)
                )
            }
        }

        // Легенда и ключевые показатели запаса по длине
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF141E29))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ChartLegendMetric(
                dotColor = accentColor,
                label = stringResource(R.string.chart_legend_current),
                value = "${formatLengthCompact(chartData.currentLengthMeters)} м (${FormatUtils.formatTwoDecimals(chartData.currentDropPercent)}%)"
            )
            ChartLegendMetric(
                dotColor = safeGreen,
                label = stringResource(R.string.chart_legend_max_length),
                value = "${formatLengthCompact(chartData.maxAllowableLengthMeters)} м"
            )
            ChartLegendMetric(
                dotColor = marginColor,
                label = stringResource(R.string.chart_legend_margin),
                value = if (hasPositiveMargin) {
                    "+${formatLengthCompact(chartData.lengthMarginMeters)} м"
                } else {
                    "${formatLengthCompact(chartData.lengthMarginMeters)} м"
                }
            )
        }
    }
}

@Composable
private fun ChartLegendMetric(
    dotColor: Color,
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Spacer(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8FA4B8)
            )
        }
        Text(
            text = value,
            style = MonoTypography.badge,
            color = Color(0xFFE5EDF5)
        )
    }
}

private fun formatLengthCompact(meters: Double): String {
    return if (meters >= 100.0 || kotlin.math.abs(meters - kotlin.math.round(meters)) < 0.05) {
        kotlin.math.round(meters).toLong().toString()
    } else {
        FormatUtils.formatOneDecimal(meters)
    }
}

private fun formatAxisValue(value: Double): String {
    return if (kotlin.math.abs(value - kotlin.math.round(value)) < 0.05) {
        kotlin.math.round(value).toLong().toString()
    } else {
        FormatUtils.formatOneDecimal(value)
    }
}

package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.domain.ConductorMaterial
import com.example.ui.theme.AluminumMetalCore
import com.example.ui.theme.AluminumMetalHighlight
import com.example.ui.theme.CopperMetalCore
import com.example.ui.theme.CopperMetalHighlight
import com.example.ui.theme.JacketBorder
import com.example.ui.theme.JacketDark
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sin

/**
 * Векторная инженерная схема поперечного сечения кабеля на Compose Canvas.
 * Динамически масштабирует диаметр жилы, цвет металла (Cu/Al) и количество нагруженных жил (2/3).
 */
@Composable
fun CableCrossSectionDiagram(
    sectionMm2: Double?,
    material: ConductorMaterial,
    loadedCores: Int,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    // Логарифмическая нормализация сечения 0.5..240 мм² в диапазон 0.35..1.0
    val normalizedTarget = if (sectionMm2 != null && sectionMm2 > 0.0) {
        val logMin = ln(0.5)
        val logMax = ln(240.0)
        val clamped = sectionMm2.coerceIn(0.5, 240.0)
        val ratio = ((ln(clamped) - logMin) / (logMax - logMin)).toFloat()
        0.42f + ratio * 0.52f
    } else {
        0.55f
    }

    val animatedScale by animateFloatAsState(
        targetValue = normalizedTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "cable_section_scale"
    )

    val coreBaseColor = when (material) {
        ConductorMaterial.COPPER -> CopperMetalCore
        ConductorMaterial.ALUMINUM -> AluminumMetalCore
    }
    val coreHighlightColor = when (material) {
        ConductorMaterial.COPPER -> CopperMetalHighlight
        ConductorMaterial.ALUMINUM -> AluminumMetalHighlight
    }

    val insulationColors = if (loadedCores >= 3) {
        listOf(Color(0xFF9E5A3C), Color(0xFF3E4856), Color(0xFF56687A))
    } else {
        listOf(Color(0xFF9E5A3C), Color(0xFF2E6DA4))
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val minDim = min(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = (minDim * 0.42f) * animatedScale

        // Инженерная круговая размерная сетка и риски штангенциркуля
        val caliperRadius = minDim * 0.47f
        drawCircle(
            color = Color(0x3382B8E8),
            radius = caliperRadius,
            center = center,
            style = Stroke(
                width = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        )

        // Перекрестие осей
        val axisColor = Color(0x289FB0C2)
        drawLine(
            color = axisColor,
            start = Offset(center.x - caliperRadius, center.y),
            end = Offset(center.x + caliperRadius, center.y),
            strokeWidth = 1f
        )
        drawLine(
            color = axisColor,
            start = Offset(center.x, center.y - caliperRadius),
            end = Offset(center.x, center.y + caliperRadius),
            strokeWidth = 1f
        )

        // Внешняя защитная оболочка кабеля
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2D3846), JacketDark),
                center = Offset(center.x - outerRadius * 0.25f, center.y - outerRadius * 0.25f),
                radius = outerRadius * 1.4f
            ),
            radius = outerRadius,
            center = center
        )
        drawCircle(
            color = JacketBorder,
            radius = outerRadius,
            center = center,
            style = Stroke(width = 2.5f)
        )

        // Внутренний наполнитель
        drawCircle(
            color = Color(0xFF131A22),
            radius = outerRadius * 0.84f,
            center = center
        )

        // Расстановка жил (2 или 3)
        val coreCount = if (loadedCores >= 3) 3 else 2
        val coreInsulationRadius = if (coreCount == 3) outerRadius * 0.36f else outerRadius * 0.38f
        val coreOrbitRadius = if (coreCount == 3) outerRadius * 0.42f else outerRadius * 0.41f
        val conductorRadius = coreInsulationRadius * 0.72f

        for (i in 0 until coreCount) {
            val angleRad = if (coreCount == 3) {
                (-PI / 2.0) + i * (2.0 * PI / 3.0)
            } else {
                i * PI
            }
            val coreCenter = Offset(
                x = center.x + (coreOrbitRadius * cos(angleRad)).toFloat(),
                y = center.y + (coreOrbitRadius * sin(angleRad)).toFloat()
            )

            // Изоляция жилы
            drawCircle(
                color = insulationColors[i % insulationColors.size],
                radius = coreInsulationRadius,
                center = coreCenter
            )

            // Металлическая токопроводящая жила с металлическим бликом
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreHighlightColor, coreBaseColor),
                    center = Offset(
                        coreCenter.x - conductorRadius * 0.3f,
                        coreCenter.y - conductorRadius * 0.3f
                    ),
                    radius = conductorRadius * 1.35f
                ),
                radius = conductorRadius,
                center = coreCenter
            )

            // Тонкая кромка жилы
            drawCircle(
                color = Color(0x44FFFFFF),
                radius = conductorRadius,
                center = coreCenter,
                style = Stroke(width = 1.2f)
            )
        }
    }
}

package dev.orbit.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.orbit.app.domain.model.OrbitClassification
import dev.orbit.app.domain.model.OrbitalElements
import dev.orbit.app.domain.model.TelemetrySample
import dev.orbit.app.ui.theme.OrbitColors
import dev.orbit.app.ui.theme.OrbitTextStyles
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Live astrodynamics telemetry panel featuring osculating Keplerian elements,
 * symplectic mechanical energy conservation plot, and v(r) phase portrait.
 */
@Composable
fun TelemetryLabPanel(
    elements: OrbitalElements?,
    history: List<TelemetrySample>,
    simTime: Double,
    deltaVUsed: Double,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Astrodynamics Telemetry",
            style = MaterialTheme.typography.titleMedium,
            color = OrbitColors.TextPrimary,
        )

        if (elements != null) {
            val classColor = when (elements.classification) {
                OrbitClassification.CIRCULAR -> OrbitColors.EmeraldSafe
                OrbitClassification.ELLIPTICAL -> OrbitColors.SkyAccent
                OrbitClassification.PARABOLIC,
                OrbitClassification.HYPERBOLIC,
                -> OrbitColors.CoralAlert
                OrbitClassification.STATIONARY -> OrbitColors.StarGold
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                    .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = elements.focusBodyName,
                        style = MaterialTheme.typography.titleSmall,
                        color = OrbitColors.TextPrimary,
                    )
                    Text(
                        text = "Ref: ${elements.referenceBodyName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OrbitColors.TextSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .background(classColor.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                        .border(1.dp, classColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = elements.classification.label.uppercase(),
                        style = OrbitTextStyles.badge,
                        color = classColor,
                    )
                }
            }

            // 2-column numerical telemetry grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "RADIUS (r)",
                        value = "${fmt(elements.distance, 1)} u",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "SPEED (v)",
                        value = "${fmt(elements.speed, 1)} u/s",
                        accent = OrbitColors.CyanSignal,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "CIRCULAR v",
                        value = "${fmt(elements.circularSpeed, 1)} u/s",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "ESCAPE v",
                        value = "${fmt(elements.escapeSpeed, 1)} u/s",
                        accent = OrbitColors.StarGold,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "ECCENTRICITY (e)",
                        value = fmt(elements.eccentricity, 3),
                        accent = classColor,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "PERIOD (T)",
                        value = if (elements.orbitalPeriod.isFinite()) "${fmt(elements.orbitalPeriod, 1)} s" else "∞",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "PERIAPSIS / APOAPSIS",
                        value = "${fmt(elements.periapsis, 0)} / ${if (elements.apoapsis.isFinite()) fmt(elements.apoapsis, 0) else "∞"}",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Δv BURN USED",
                        value = "${fmt(deltaVUsed, 1)} u/s",
                        accent = OrbitColors.VioletAi,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Symplectic Conservation Energy Chart
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SYMPLECTIC ENERGY CONSERVATION",
                    style = OrbitTextStyles.telemetryLabel,
                )
                Text(
                    text = "T+${fmt(simTime, 1)}s",
                    style = OrbitTextStyles.badge,
                    color = OrbitColors.TextSecondary,
                )
            }

            EnergyConservationChart(
                samples = history,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot("Kinetic (Ek)", OrbitColors.CyanSignal)
                LegendDot("Potential (Ep)", OrbitColors.VioletAi)
                LegendDot("Total (E)", OrbitColors.StarGold)
            }
        }

        // Phase Portrait: Speed vs Radius
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "ORBITAL PHASE PORTRAIT (SPEED vs RADIUS)",
                style = OrbitTextStyles.telemetryLabel,
            )
            PhasePortraitChart(
                samples = history,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(95.dp),
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = OrbitColors.TextPrimary,
) {
    Column(
        modifier = modifier
            .background(OrbitColors.SurfaceCard, RoundedCornerShape(10.dp))
            .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = OrbitTextStyles.telemetryLabel)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = OrbitTextStyles.telemetryValue, color = accent)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .background(color, RoundedCornerShape(50))
                .padding(3.5.dp),
        )
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
    }
}

@Composable
private fun EnergyConservationChart(
    samples: List<TelemetrySample>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val minVal = samples.minOf { min(it.potentialEnergy, min(it.kineticEnergy, it.totalEnergy)) }
        val maxVal = samples.maxOf { max(it.potentialEnergy, max(it.kineticEnergy, it.totalEnergy)) }
        val range = max(abs(maxVal - minVal), 1.0)

        fun mapY(v: Double): Float {
            val norm = ((v - minVal) / range).toFloat().coerceIn(0f, 1f)
            return size.height - norm * (size.height - 8f) - 4f
        }

        // Zero reference line
        if (0.0 in minVal..maxVal) {
            val zy = mapY(0.0)
            drawLine(
                color = OrbitColors.BorderSubtle,
                start = Offset(0f, zy),
                end = Offset(size.width, zy),
                strokeWidth = 1f,
            )
        }

        fun drawSeries(selector: (TelemetrySample) -> Double, color: Color, strokeWidth: Float) {
            val path = Path()
            samples.forEachIndexed { idx, sample ->
                val x = (idx.toFloat() / (samples.size - 1).coerceAtLeast(1)) * size.width
                val y = mapY(selector(sample))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }

        drawSeries({ it.potentialEnergy }, OrbitColors.VioletAi.copy(alpha = 0.8f), 2f)
        drawSeries({ it.kineticEnergy }, OrbitColors.CyanSignal.copy(alpha = 0.85f), 2f)
        drawSeries({ it.totalEnergy }, OrbitColors.StarGold, 2.6f)
    }
}

@Composable
private fun PhasePortraitChart(
    samples: List<TelemetrySample>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val minR = samples.minOf { it.focusRadius }
        val maxR = samples.maxOf { it.focusRadius }
        val minV = samples.minOf { it.focusSpeed }
        val maxV = samples.maxOf { it.focusSpeed }
        val spanR = max(maxR - minR, 5.0)
        val spanV = max(maxV - minV, 5.0)

        val path = Path()
        samples.forEachIndexed { idx, s ->
            val x = (((s.focusRadius - minR) / spanR).toFloat().coerceIn(0f, 1f)) * (size.width - 12f) + 6f
            val y = size.height - (((s.focusSpeed - minV) / spanV).toFloat().coerceIn(0f, 1f)) * (size.height - 12f) - 6f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = OrbitColors.CyanSignal,
            style = Stroke(width = 2.2f, cap = StrokeCap.Round),
        )
        val last = samples.last()
        val lx = (((last.focusRadius - minR) / spanR).toFloat().coerceIn(0f, 1f)) * (size.width - 12f) + 6f
        val ly = size.height - (((last.focusSpeed - minV) / spanV).toFloat().coerceIn(0f, 1f)) * (size.height - 12f) - 6f
        drawCircle(color = OrbitColors.StarGold, radius = 4.5f, center = Offset(lx, ly))
    }
}

private fun fmt(value: Double, decimals: Int): String {
    if (!value.isFinite()) return "∞"
    val mult = when (decimals) {
        0 -> 1.0
        1 -> 10.0
        2 -> 100.0
        else -> 1000.0
    }
    val rounded = kotlin.math.round(value * mult).toLong()
    if (decimals == 0) return rounded.toString()
    val whole = rounded / mult.toLong()
    val frac = abs(rounded % mult.toLong()).toString().padStart(decimals, '0')
    return "$whole.$frac"
}

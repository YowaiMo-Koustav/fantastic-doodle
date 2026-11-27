package dev.orbit.app.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.Vector2D
import dev.orbit.app.domain.physics.VerletIntegrator
import dev.orbit.app.presentation.CanvasInteractionMode
import dev.orbit.app.ui.theme.OrbitColors
import dev.orbit.app.ui.theme.OrbitTextStyles
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private data class StarBackdropDot(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val alpha: Float,
)

private val StarfieldBackdrop: List<StarBackdropDot> = List(110) { idx ->
    val h1 = ((idx * 1103515245 + 12345) ushr 16) and 0x7FFF
    val h2 = ((idx * 214013 + 2531011) ushr 16) and 0x7FFF
    val h3 = ((idx * 16807 + 7) % 100)
    StarBackdropDot(
        xFraction = h1 / 32767f,
        yFraction = h2 / 32767f,
        radius = if (h3 < 15) 1.7f else if (h3 < 50) 1.15f else 0.8f,
        alpha = 0.16f + (h3 / 100f) * 0.5f,
    )
}

/**
 * Interactive 60fps Skia Orbital Canvas supporting slingshot probe launching with live 180-step
 * forward Verlet trajectory prediction, camera pan/zoom, habitable rings, gravity isolines,
 * orbital trails, and velocity/gravity vectors.
 */
@Composable
fun OrbitalCanvas(
    system: OrbitalSystem,
    focusBodyId: String?,
    cameraCenter: Vector2D,
    cameraZoom: Float,
    interactionMode: CanvasInteractionMode,
    showVectors: Boolean,
    showGravityGrid: Boolean,
    showOrbits: Boolean,
    tiltVector: Vector2D,
    tiltEnabled: Boolean,
    onSelectBody: (String?) -> Unit,
    onPanCamera: (Vector2D) -> Unit,
    onZoomBy: (Float) -> Unit,
    onLaunchSlingshot: (spawnPos: Vector2D, velocity: Vector2D) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var dragStartScreen by remember { mutableStateOf<Offset?>(null) }
    var dragCurrentScreen by remember { mutableStateOf<Offset?>(null) }
    var isSlingshotDragging by remember { mutableStateOf(false) }

    val screenToWorld: (Offset) -> Vector2D = { offset ->
        val cx = canvasSize.width / 2f
        val cy = canvasSize.height / 2f
        Vector2D(
            x = cameraCenter.x + (offset.x - cx) / cameraZoom,
            y = cameraCenter.y + (offset.y - cy) / cameraZoom,
        )
    }

    val worldToScreen: (Vector2D) -> Offset = { world ->
        val cx = canvasSize.width / 2f
        val cy = canvasSize.height / 2f
        Offset(
            x = cx + ((world.x - cameraCenter.x) * cameraZoom).toFloat(),
            y = cy + ((world.y - cameraCenter.y) * cameraZoom).toFloat(),
        )
    }

    val previewVelocity: Vector2D? = remember(dragStartScreen, dragCurrentScreen, isSlingshotDragging, cameraZoom) {
        val start = dragStartScreen
        val end = dragCurrentScreen
        if (isSlingshotDragging && start != null && end != null) {
            val pullback = Offset(start.x - end.x, start.y - end.y)
            val worldPullback = Vector2D(pullback.x / cameraZoom.toDouble(), pullback.y / cameraZoom.toDouble())
            if (worldPullback.magnitude() > 6.0) worldPullback * 0.92 else null
        } else {
            null
        }
    }

    val predictedPath: List<Vector2D> = remember(
        system,
        dragStartScreen,
        previewVelocity,
        isSlingshotDragging,
    ) {
        val start = dragStartScreen
        val vel = previewVelocity
        if (isSlingshotDragging && start != null && vel != null) {
            VerletIntegrator.predictTrajectory(
                system = system,
                probePosition = screenToWorld(start),
                probeVelocity = vel,
                steps = 170,
                stepDt = 0.036,
            )
        } else {
            emptyList()
        }
    }

    Box(modifier = modifier.background(OrbitColors.Void)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                // Mouse wheel zoom support for Web browsers / Desktop pointers
                .pointerInput(cameraZoom) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (scrollY != 0f) {
                                    onZoomBy(if (scrollY < 0f) 1.12f else 0.89f)
                                }
                            }
                        }
                    }
                }
                .pointerInput(system.bodies, cameraCenter, cameraZoom) {
                    detectTapGestures { tapOffset ->
                        val tapWorld = screenToWorld(tapOffset)
                        val hitRadiusScale = max(18.0, 24.0 / cameraZoom)
                        val tapped = system.bodies.minByOrNull {
                            (it.position - tapWorld).magnitude()
                        }?.takeIf {
                            (it.position - tapWorld).magnitude() <= max(it.radius * 1.8, hitRadiusScale)
                        }
                        onSelectBody(tapped?.id)
                    }
                }
                .pointerInput(interactionMode, cameraZoom, cameraCenter) {
                    detectDragGestures(
                        onDragStart = { start ->
                            dragStartScreen = start
                            dragCurrentScreen = start
                            isSlingshotDragging = interactionMode == CanvasInteractionMode.SLINGSHOT_LAUNCH
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isSlingshotDragging) {
                                dragCurrentScreen = change.position
                            } else {
                                onPanCamera(
                                    Vector2D(
                                        dragAmount.x / cameraZoom.toDouble(),
                                        dragAmount.y / cameraZoom.toDouble(),
                                    ),
                                )
                            }
                        },
                        onDragEnd = {
                            val start = dragStartScreen
                            val vel = previewVelocity
                            if (isSlingshotDragging && start != null && vel != null) {
                                onLaunchSlingshot(screenToWorld(start), vel)
                            }
                            dragStartScreen = null
                            dragCurrentScreen = null
                            isSlingshotDragging = false
                        },
                        onDragCancel = {
                            dragStartScreen = null
                            dragCurrentScreen = null
                            isSlingshotDragging = false
                        },
                    )
                },
        ) {
            canvasSize = IntSize(size.width.toInt(), size.height.toInt())

            drawDeepSpaceBackground(size)

            val primaryStar = system.bodies.firstOrNull { it.type == BodyType.STAR }
                ?: system.bodies.maxByOrNull { it.mass }

            if (showGravityGrid) {
                drawAstrolabeGrid(
                    system = system,
                    primaryStar = primaryStar,
                    worldToScreen = worldToScreen,
                    zoom = cameraZoom,
                )
            }

            // Goldilocks Habitable Zone ring
            val hz = system.habitableZone
            if (hz != null && primaryStar != null) {
                drawHabitableZone(
                    center = worldToScreen(primaryStar.position),
                    innerPx = (hz.innerRadius * cameraZoom).toFloat(),
                    outerPx = (hz.outerRadius * cameraZoom).toFloat(),
                )
            }

            // Orbital trails
            if (showOrbits) {
                system.bodies.forEach { body ->
                    drawBodyTrail(
                        body = body,
                        isFocused = body.id == focusBodyId,
                        worldToScreen = worldToScreen,
                    )
                }
            }

            // Predicted trajectory arc while slingshot dragging
            if (predictedPath.size > 1 && dragStartScreen != null && previewVelocity != null) {
                drawPredictedTrajectory(
                    path = predictedPath,
                    startWorld = screenToWorld(dragStartScreen!!),
                    velocity = previewVelocity,
                    worldToScreen = worldToScreen,
                )
            }

            // Celestial bodies & Spacecraft
            system.bodies.forEach { body ->
                val screenPos = worldToScreen(body.position)
                val isFocused = body.id == focusBodyId
                drawCelestialBody(
                    body = body,
                    center = screenPos,
                    zoom = cameraZoom,
                    isFocused = isFocused,
                    textMeasurer = textMeasurer,
                )

                if (showVectors && (!body.isPinned) && (isFocused || body.type == BodyType.SPACECRAFT)) {
                    drawVelocityAndForceVectors(
                        body = body,
                        allBodies = system.bodies,
                        gravityConstant = system.gravityConstant,
                        center = screenPos,
                        zoom = cameraZoom,
                    )
                }
            }

            // Solar-sail tilt force indicator on Android when enabled
            if (tiltEnabled && tiltVector.magnitude() > 0.4) {
                val origin = Offset(size.width - 76f, size.height - 96f)
                drawCircle(
                    color = OrbitColors.GlassElevated,
                    radius = 28f,
                    center = origin,
                )
                drawCircle(
                    color = OrbitColors.BorderSubtle,
                    radius = 28f,
                    center = origin,
                    style = Stroke(width = 1.5f),
                )
                val tip = origin + Offset(
                    (tiltVector.x * 1.6).toFloat(),
                    (tiltVector.y * 1.6).toFloat(),
                )
                drawLine(
                    color = OrbitColors.StarGold,
                    start = origin,
                    end = tip,
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = OrbitColors.StarGold, radius = 4f, center = tip)
            }
        }

        // Live slingshot HUD pill while aiming
        if (isSlingshotDragging && previewVelocity != null) {
            val speed = previewVelocity.magnitude().roundToInt()
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 84.dp)
                    .background(OrbitColors.GlassElevated, RoundedCornerShape(20.dp))
                    .border(1.dp, OrbitColors.CyanSignal.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "SLINGSHOT READY · v = $speed u/s · Release to launch",
                    style = OrbitTextStyles.badge,
                    color = OrbitColors.CyanSignal,
                )
            }
        }
    }
}

private fun DrawScope.drawDeepSpaceBackground(size: Size) {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF0E1730),
                Color(0xFF080D1B),
                OrbitColors.Void,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.48f),
            radius = max(size.width, size.height) * 0.78f,
        ),
    )

    for (dot in StarfieldBackdrop) {
        drawCircle(
            color = Color.White.copy(alpha = dot.alpha),
            radius = dot.radius,
            center = Offset(dot.xFraction * size.width, dot.yFraction * size.height),
        )
    }
}

private fun DrawScope.drawAstrolabeGrid(
    system: OrbitalSystem,
    primaryStar: CelestialBody?,
    worldToScreen: (Vector2D) -> Offset,
    zoom: Float,
) {
    val origin = primaryStar?.let { worldToScreen(it.position) } ?: worldToScreen(Vector2D.ZERO)
    val ringRadii = listOf(100.0, 200.0, 300.0, 420.0)
    for (r in ringRadii) {
        val px = (r * zoom).toFloat()
        if (px in 18f..max(size.width, size.height) * 1.4f) {
            drawCircle(
                color = OrbitColors.BorderSubtle.copy(alpha = 0.34f),
                radius = px,
                center = origin,
                style = Stroke(
                    width = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 10f)),
                ),
            )
        }
    }

    // Crosshairs
    drawLine(
        color = OrbitColors.BorderSubtle.copy(alpha = 0.25f),
        start = Offset(origin.x, 0f),
        end = Offset(origin.x, size.height),
        strokeWidth = 1f,
    )
    drawLine(
        color = OrbitColors.BorderSubtle.copy(alpha = 0.25f),
        start = Offset(0f, origin.y),
        end = Offset(size.width, origin.y),
        strokeWidth = 1f,
    )

    // Subtle gravity well equipotential rings around massive gas giants
    for (body in system.bodies) {
        if (body.type == BodyType.GAS_GIANT && !body.isPinned) {
            val pos = worldToScreen(body.position)
            val hillPx = (body.radius * 2.8 * zoom).toFloat()
            drawCircle(
                color = Color(body.colorHex).copy(alpha = 0.14f),
                radius = hillPx,
                center = pos,
                style = Stroke(width = 1f),
            )
        }
    }
}

private fun DrawScope.drawHabitableZone(
    center: Offset,
    innerPx: Float,
    outerPx: Float,
) {
    if (outerPx <= innerPx) return
    val midRadius = (innerPx + outerPx) * 0.5f
    val ringWidth = outerPx - innerPx
    drawCircle(
        color = OrbitColors.EmeraldSafe.copy(alpha = 0.065f),
        radius = midRadius,
        center = center,
        style = Stroke(width = ringWidth),
    )
    drawCircle(
        color = OrbitColors.EmeraldSafe.copy(alpha = 0.25f),
        radius = innerPx,
        center = center,
        style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
    )
    drawCircle(
        color = OrbitColors.EmeraldSafe.copy(alpha = 0.25f),
        radius = outerPx,
        center = center,
        style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
    )
}

private fun DrawScope.drawBodyTrail(
    body: CelestialBody,
    isFocused: Boolean,
    worldToScreen: (Vector2D) -> Offset,
) {
    val pts = body.trail
    if (pts.size < 2) return
    val baseColor = Color(body.colorHex)
    val maxStroke = if (isFocused) 2.8f else 1.7f
    val count = pts.size
    for (i in 1 until count) {
        val p1 = worldToScreen(pts[i - 1])
        val p2 = worldToScreen(pts[i])
        val progress = i.toFloat() / count.toFloat()
        drawLine(
            color = baseColor.copy(alpha = progress * if (isFocused) 0.72f else 0.42f),
            start = p1,
            end = p2,
            strokeWidth = maxStroke * (0.35f + 0.65f * progress),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawPredictedTrajectory(
    path: List<Vector2D>,
    startWorld: Vector2D,
    velocity: Vector2D,
    worldToScreen: (Vector2D) -> Offset,
) {
    val pathShape = Path()
    val first = worldToScreen(path.first())
    pathShape.moveTo(first.x, first.y)
    for (i in 1 until path.size) {
        val pt = worldToScreen(path[i])
        pathShape.lineTo(pt.x, pt.y)
    }
    drawPath(
        path = pathShape,
        brush = Brush.linearGradient(
            colors = listOf(OrbitColors.CyanSignal, OrbitColors.VioletAi),
        ),
        style = Stroke(
            width = 2.4f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        ),
    )

    // Launch vector arrow
    val launchEnd = worldToScreen(startWorld + velocity * 0.75)
    drawLine(
        color = OrbitColors.StarGold,
        start = first,
        end = launchEnd,
        strokeWidth = 2.5f,
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = OrbitColors.CyanSignal,
        radius = 7f,
        center = first,
    )
}

private fun DrawScope.drawCelestialBody(
    body: CelestialBody,
    center: Offset,
    zoom: Float,
    isFocused: Boolean,
    textMeasurer: TextMeasurer,
) {
    val pxRadius = (body.radius * zoom).toFloat().coerceIn(4.5f, 52f)
    val mainColor = Color(body.colorHex)
    val accentColor = Color(body.accentHex)

    // Atmospheric / Stellar corona glow
    if (body.hasAtmosphere || body.type == BodyType.STAR) {
        val glowScale = if (body.type == BodyType.STAR) 3.4f else 2.0f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    mainColor.copy(alpha = if (body.type == BodyType.STAR) 0.55f else 0.28f),
                    mainColor.copy(alpha = 0f),
                ),
                center = center,
                radius = pxRadius * glowScale,
            ),
            radius = pxRadius * glowScale,
            center = center,
        )
    }

    // Saturn-like tilted ring for gas giants
    if (body.hasRings) {
        rotate(degrees = -22f, pivot = center) {
            drawOval(
                color = accentColor.copy(alpha = 0.45f),
                topLeft = Offset(center.x - pxRadius * 1.95f, center.y - pxRadius * 0.52f),
                size = Size(pxRadius * 3.9f, pxRadius * 1.04f),
                style = Stroke(width = max(2f, pxRadius * 0.22f)),
            )
        }
    }

    if (body.type == BodyType.SPACECRAFT) {
        val angleDeg = (atan2(body.velocity.y, body.velocity.x) * (180.0 / PI)).toFloat()
        rotate(degrees = angleDeg, pivot = center) {
            val craftPath = Path().apply {
                moveTo(center.x + pxRadius * 1.4f, center.y)
                lineTo(center.x - pxRadius * 1.0f, center.y - pxRadius * 0.85f)
                lineTo(center.x - pxRadius * 0.45f, center.y)
                lineTo(center.x - pxRadius * 1.0f, center.y + pxRadius * 0.85f)
                close()
            }
            drawPath(path = craftPath, color = mainColor)
            drawPath(
                path = craftPath,
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 1.4f),
            )
        }
    } else {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.85f),
                    mainColor,
                    accentColor,
                ),
                center = center - Offset(pxRadius * 0.28f, pxRadius * 0.28f),
                radius = pxRadius * 1.4f,
            ),
            radius = pxRadius,
            center = center,
        )
    }

    // Focus selection reticle
    if (isFocused) {
        val ringR = pxRadius + 8f
        drawCircle(
            color = OrbitColors.CyanSignal.copy(alpha = 0.85f),
            radius = ringR,
            center = center,
            style = Stroke(
                width = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
            ),
        )
    }

    // Body Label (culled when outside viewport)
    if (center.x in -80f..(size.width + 80f) && center.y in -80f..(size.height + 80f)) {
        val labelResult = textMeasurer.measure(
            text = body.name,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                color = if (isFocused) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
            ),
        )
        val labelPos = Offset(
            x = center.x - labelResult.size.width / 2f,
            y = center.y + pxRadius + 8f,
        )
        drawText(
            textLayoutResult = labelResult,
            topLeft = labelPos,
        )
    }
}

private fun DrawScope.drawVelocityAndForceVectors(
    body: CelestialBody,
    allBodies: List<CelestialBody>,
    gravityConstant: Double,
    center: Offset,
    zoom: Float,
) {
    // Prograde Velocity Tangent Arrow (Cyan)
    val velEnd = center + Offset(
        x = (body.velocity.x * 0.42 * zoom).toFloat(),
        y = (body.velocity.y * 0.42 * zoom).toFloat(),
    )
    if ((velEnd - center).getDistance() > 6f) {
        drawArrow(
            start = center,
            end = velEnd,
            color = OrbitColors.CyanSignal.copy(alpha = 0.85f),
        )
    }

    // Instantaneous Net Gravity Force Arrow (Amber)
    var fx = 0.0
    var fy = 0.0
    for (other in allBodies) {
        if (other.id == body.id) continue
        val dx = other.position.x - body.position.x
        val dy = other.position.y - body.position.y
        val dSq = dx * dx + dy * dy + 36.0
        val d = kotlin.math.sqrt(dSq)
        val a = (gravityConstant * other.mass) / (dSq * d)
        fx += dx * a
        fy += dy * a
    }
    val fVec = Vector2D(fx, fy)
    val fMag = fVec.magnitude()
    if (fMag > 1e-3) {
        val scaledLen = (kotlin.math.ln(1.0 + fMag) * 14.0 * zoom).coerceIn(12.0, 56.0)
        val fNorm = fVec.normalized()
        val fEnd = center + Offset((fNorm.x * scaledLen).toFloat(), (fNorm.y * scaledLen).toFloat())
        drawArrow(
            start = center,
            end = fEnd,
            color = OrbitColors.StarGold.copy(alpha = 0.8f),
        )
    }
}

private fun DrawScope.drawArrow(
    start: Offset,
    end: Offset,
    color: Color,
) {
    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = 2f,
        cap = StrokeCap.Round,
    )
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = 7.5
    val a1 = angle + 2.55
    val a2 = angle - 2.55
    drawLine(
        color = color,
        start = end,
        end = end + Offset((headLen * cos(a1)).toFloat(), (headLen * sin(a1)).toFloat()),
        strokeWidth = 2f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = end,
        end = end + Offset((headLen * cos(a2)).toFloat(), (headLen * sin(a2)).toFloat()),
        strokeWidth = 2f,
        cap = StrokeCap.Round,
    )
}

package dev.orbit.app.domain.ai

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.serialization.typeToken
import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.HabitableZone
import dev.orbit.app.domain.model.ManeuverRecommendation
import dev.orbit.app.domain.model.ManeuverType
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.Vector2D
import dev.orbit.app.domain.physics.AstrodynamicsSolver
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Mutable collector shared across Koog tool invocations so UI cards capture concrete
 * maneuvers and synthesized worlds produced during an agent run.
 */
class AgentActionCollector(
    var currentSystem: OrbitalSystem,
    val defaultFocusId: String?,
) {
    val maneuvers: MutableList<ManeuverRecommendation> = mutableListOf()
    var generatedSystem: OrbitalSystem? = null
}

@Serializable
data class InspectOrbitArgs(
    val bodyId: String = "",
)

@Serializable
data class ComputeHohmannArgs(
    val craftId: String = "",
    val targetBodyId: String = "",
)

@Serializable
data class PredictHazardArgs(
    val steps: Int = 200,
)

@Serializable
data class CircularizeBodyArgs(
    val bodyId: String = "",
)

@Serializable
data class GenerateWorldArgs(
    val title: String,
    val starCount: Int = 1,
    val planetCount: Int = 3,
    val includeSpacecraft: Boolean = true,
    val eccentricComet: Boolean = false,
    val resonantMoons: Boolean = false,
)

/**
 * Inspects instantaneous Keplerian elements for a spacecraft or planet in the live system.
 */
class InspectOrbitTool(
    private val collector: AgentActionCollector,
) : SimpleTool<InspectOrbitArgs>(
    argsType = typeToken<InspectOrbitArgs>(),
    name = "inspect_orbital_telemetry",
    description = "Inspect orbital distance, speed, eccentricity, apoapsis, periapsis, and escape status for a body.",
) {
    override suspend fun execute(args: InspectOrbitArgs): String {
        val system = collector.currentSystem
        val body = system.bodies.firstOrNull {
            it.id.equals(args.bodyId, ignoreCase = true) ||
                it.name.equals(args.bodyId, ignoreCase = true)
        }
            ?: system.bodies.firstOrNull { it.id == collector.defaultFocusId }
            ?: system.bodies.firstOrNull { it.type == BodyType.SPACECRAFT }
            ?: system.bodies.lastOrNull()
            ?: return "No bodies in current simulation."

        val el = AstrodynamicsSolver.computeOrbitalElements(system, body)
        return buildString {
            append("Body=${body.name} (id=${body.id}, type=${body.type}), ")
            append("ref=${el.referenceBodyName}, ")
            append("r=${fmt(el.distance)}u, speed=${fmt(el.speed)}u/s, ")
            append("vCirc=${fmt(el.circularSpeed)}u/s, vEsc=${fmt(el.escapeSpeed)}u/s, ")
            append("e=${fmt(el.eccentricity, 3)}, class=${el.classification.label}, ")
            append("inHabitableZone=${el.inHabitableZone}")
        }
    }
}

/**
 * Solves exact vis-viva Hohmann transfer delta-v between a craft and a target body.
 */
class ComputeHohmannTool(
    private val collector: AgentActionCollector,
) : SimpleTool<ComputeHohmannArgs>(
    argsType = typeToken<ComputeHohmannArgs>(),
    name = "compute_hohmann_transfer",
    description = "Compute exact vis-viva two-impulse Hohmann transfer delta-v1, delta-v2, and transfer time, and queue a Burn card.",
) {
    override suspend fun execute(args: ComputeHohmannArgs): String {
        val system = collector.currentSystem
        val craft = system.bodies.firstOrNull {
            it.id.equals(args.craftId, ignoreCase = true) ||
                it.name.equals(args.craftId, ignoreCase = true)
        } ?: system.bodies.firstOrNull { it.type == BodyType.SPACECRAFT }
            ?: system.bodies.firstOrNull { it.type != BodyType.STAR }
            ?: return "No maneuverable craft found."

        val target = system.bodies.firstOrNull {
            it.id != craft.id && (
                it.id.equals(args.targetBodyId, ignoreCase = true) ||
                    it.name.equals(args.targetBodyId, ignoreCase = true)
                )
        } ?: system.bodies.lastOrNull { it.id != craft.id && it.type != BodyType.STAR }
            ?: return "No suitable target body found."

        val plan = AstrodynamicsSolver.computeHohmannTransfer(system, craft, target)
            ?: return "Cannot compute Hohmann transfer for ${craft.name} -> ${target.name}."

        val burn = plan.firstBurnVector
        val mag = burn.magnitude()
        collector.maneuvers += ManeuverRecommendation(
            id = "hohmann-${craft.id}-${target.id}-${collector.maneuvers.size}",
            title = "Hohmann Burn Δv₁ → ${target.name}",
            rationale = "Transfers ${craft.name} from ${fmt(plan.currentRadius)}u to ${fmt(plan.targetRadius)}u in ${fmt(plan.transferTimeSeconds)}s (total Δv ${fmt(plan.totalDeltaV)}u/s).",
            targetBodyId = craft.id,
            deltaV = burn,
            deltaVMagnitude = mag,
            type = ManeuverType.HOHMANN_TRANSFER,
        )

        return "Hohmann plan ${craft.name} -> ${target.name}: r1=${fmt(plan.currentRadius)}u, r2=${fmt(plan.targetRadius)}u, " +
            "dv1=${fmt(plan.deltaV1Magnitude)}, dv2=${fmt(plan.deltaV2Magnitude)}, transferTime=${fmt(plan.transferTimeSeconds)}s. Burn card queued."
    }
}

/**
 * Runs forward Velocity-Verlet lookahead to detect upcoming collisions or hyperbolic ejections.
 */
class PredictHazardTool(
    private val collector: AgentActionCollector,
) : SimpleTool<PredictHazardArgs>(
    argsType = typeToken<PredictHazardArgs>(),
    name = "predict_collision_horizon",
    description = "Simulate forward N steps using Velocity-Verlet to detect collisions or hyperbolic escape trajectories.",
) {
    override suspend fun execute(args: PredictHazardArgs): String {
        val clampedSteps = args.steps.coerceIn(60, 400)
        return AstrodynamicsSolver.predictHazardHorizon(collector.currentSystem, steps = clampedSteps)
    }
}

/**
 * Computes an exact circularization delta-v vector at the body's current orbital radius.
 */
class CircularizeBodyTool(
    private val collector: AgentActionCollector,
) : SimpleTool<CircularizeBodyArgs>(
    argsType = typeToken<CircularizeBodyArgs>(),
    name = "synthesize_circularize_burn",
    description = "Compute an instantaneous tangential burn to circularize a body's orbit at its current radius and queue an Execute Burn card.",
) {
    override suspend fun execute(args: CircularizeBodyArgs): String {
        val system = collector.currentSystem
        val body = system.bodies.firstOrNull {
            it.id.equals(args.bodyId, ignoreCase = true) ||
                it.name.equals(args.bodyId, ignoreCase = true)
        } ?: system.bodies.firstOrNull { it.id == collector.defaultFocusId }
            ?: system.bodies.firstOrNull { it.type == BodyType.SPACECRAFT }
            ?: system.bodies.lastOrNull()
            ?: return "No target body available."

        val deltaV = AstrodynamicsSolver.computeCircularizationBurn(system, body)
        val mag = deltaV.magnitude()
        collector.maneuvers += ManeuverRecommendation(
            id = "circ-${body.id}-${collector.maneuvers.size}",
            title = "Circularize ${body.name}",
            rationale = "Applies ${fmt(mag)} u/s tangential correction to match circular speed at current radius.",
            targetBodyId = body.id,
            deltaV = deltaV,
            deltaVMagnitude = mag,
            type = ManeuverType.CIRCULARIZE,
        )
        return "Circularization burn ready for ${body.name}: Δv=${fmt(mag)} u/s."
    }
}

/**
 * Procedurally constructs a balanced multi-body Keplerian star system blueprint.
 */
class GenerateWorldTool(
    private val collector: AgentActionCollector,
) : SimpleTool<GenerateWorldArgs>(
    argsType = typeToken<GenerateWorldArgs>(),
    name = "generate_orbital_world",
    description = "Generate a new balanced N-body star system blueprint with stars, planets, optional comet or resonant moons, and a probe.",
) {
    override suspend fun execute(args: GenerateWorldArgs): String {
        val system = buildProceduralSystem(
            title = args.title,
            starCount = args.starCount.coerceIn(1, 2),
            planetCount = args.planetCount.coerceIn(2, 6),
            includeSpacecraft = args.includeSpacecraft,
            eccentricComet = args.eccentricComet,
            resonantMoons = args.resonantMoons,
        )
        collector.generatedSystem = system
        return "Generated system '${system.name}' with ${system.bodies.size} gravitational bodies. World card ready to launch."
    }

    companion object {
        fun buildProceduralSystem(
            title: String,
            starCount: Int,
            planetCount: Int,
            includeSpacecraft: Boolean,
            eccentricComet: Boolean,
            resonantMoons: Boolean,
        ): OrbitalSystem {
            val g = 1250.0
            val bodies = mutableListOf<CelestialBody>()
            val palette = listOf(
                0xFF38BDF8L to 0xFF0EA5E9L,
                0xFF34D399L to 0xFF10B981L,
                0xFFA78BFAL to 0xFF6366F1L,
                0xFFFB7185L to 0xFFF43F5EL,
                0xFFF59E0BL to 0xFFFDE047L,
                0xFF22D3EEL to 0xFF818CF8L,
            )

            val effectiveStarMass: Double
            if (starCount >= 2) {
                val mStar = 720.0
                effectiveStarMass = mStar * 2.0
                val separation = 48.0
                val vBin = kotlin.math.sqrt((g * mStar) / (4.0 * separation))
                bodies += CelestialBody(
                    id = "gen-star-a",
                    name = "Cygnus A",
                    type = BodyType.STAR,
                    mass = mStar,
                    radius = 20.0,
                    position = Vector2D(-separation, 0.0),
                    velocity = Vector2D(0.0, -vBin),
                    colorHex = 0xFFFBBF24L,
                    accentHex = 0xFFF97316L,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                )
                bodies += CelestialBody(
                    id = "gen-star-b",
                    name = "Cygnus B",
                    type = BodyType.STAR,
                    mass = mStar,
                    radius = 16.0,
                    position = Vector2D(separation, 0.0),
                    velocity = Vector2D(0.0, vBin),
                    colorHex = 0xFF38BDF8L,
                    accentHex = 0xFF93C5FDL,
                    hasAtmosphere = true,
                    harmonicDegree = 2,
                )
            } else {
                effectiveStarMass = 1280.0
                bodies += CelestialBody(
                    id = "gen-star-main",
                    name = "Aurelia Prime",
                    type = BodyType.STAR,
                    mass = effectiveStarMass,
                    radius = 27.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFFDE047L,
                    accentHex = 0xFFF59E0BL,
                    isPinned = true,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                )
            }

            val baseRadius = if (starCount >= 2) 165.0 else 120.0
            val spacing = if (resonantMoons) 1.52 else 1.38
            var currentRadius = baseRadius

            for (i in 0 until planetCount) {
                val angle = (i * 2.39996) % (2.0 * PI) // Golden-angle distribution
                val pos = Vector2D(currentRadius * cos(angle), currentRadius * sin(angle))
                val vCirc = AstrodynamicsSolver.circularVelocityAt(g, effectiveStarMass, currentRadius)
                val tangent = Vector2D(-sin(angle), cos(angle))
                val isGiant = i == planetCount - 1 || (i == 2 && planetCount >= 4)
                val (c1, c2) = palette[i % palette.size]

                bodies += CelestialBody(
                    id = "gen-planet-$i",
                    name = when (i) {
                        0 -> "Pyros"
                        1 -> "Vistula-II"
                        2 -> "Helicon"
                        3 -> "Borealis"
                        4 -> "Nereid"
                        else -> "Outer-${i + 1}"
                    },
                    type = if (isGiant) BodyType.GAS_GIANT else BodyType.TERRESTRIAL,
                    mass = if (isGiant) 28.0 else 3.8 + i * 0.9,
                    radius = if (isGiant) 19.0 else 10.5 + (i % 2) * 2.0,
                    position = pos,
                    velocity = tangent * vCirc,
                    colorHex = c1,
                    accentHex = c2,
                    hasAtmosphere = true,
                    hasRings = isGiant,
                    harmonicDegree = (i + 1) % 8,
                )
                currentRadius *= spacing
            }

            if (eccentricComet) {
                val cometR = baseRadius * 2.55
                val vComet = AstrodynamicsSolver.circularVelocityAt(g, effectiveStarMass, cometR) * 0.62
                bodies += CelestialBody(
                    id = "gen-comet",
                    name = "Halley-X Comet",
                    type = BodyType.ASTEROID,
                    mass = 0.02,
                    radius = 5.5,
                    position = Vector2D(-cometR, 40.0),
                    velocity = Vector2D(12.0, -vComet),
                    colorHex = 0xFFE0F2FEL,
                    accentHex = 0xFF38BDF8L,
                    harmonicDegree = 7,
                )
            }

            if (includeSpacecraft) {
                val probeR = baseRadius * 1.45
                val vProbe = AstrodynamicsSolver.circularVelocityAt(g, effectiveStarMass, probeR) * 0.94
                bodies += CelestialBody(
                    id = "gen-probe",
                    name = "Orbit Explorer",
                    type = BodyType.SPACECRAFT,
                    mass = 0.002,
                    radius = 6.0,
                    position = Vector2D(0.0, -probeR),
                    velocity = Vector2D(vProbe, 0.0),
                    colorHex = 0xFF22D3EEL,
                    accentHex = 0xFFFFFFFFL,
                    harmonicDegree = 5,
                )
            }

            val cleanTitle = title.ifBlank { "Custom AI Exoplanet System" }.take(38)
            return OrbitalSystem(
                id = "ai-${cleanTitle.lowercase().replace(' ', '-')}",
                name = cleanTitle,
                subtitle = if (starCount >= 2) "AI Synthesized Binary Star System" else "AI Synthesized Keplerian System",
                gravityConstant = g,
                softening = 6.0,
                bodies = bodies,
                habitableZone = HabitableZone(innerRadius = baseRadius * 1.25, outerRadius = baseRadius * 1.95),
                recommendedZoom = if (planetCount >= 4) 0.78f else 0.92f,
            )
        }
    }
}

fun buildOrbitToolRegistry(collector: AgentActionCollector): ToolRegistry =
    ToolRegistry.builder()
        .tool(InspectOrbitTool(collector))
        .tool(ComputeHohmannTool(collector))
        .tool(PredictHazardTool(collector))
        .tool(CircularizeBodyTool(collector))
        .tool(GenerateWorldTool(collector))
        .build()

private fun fmt(value: Double, decimals: Int = 1): String {
    if (!value.isFinite()) return "∞"
    val factor = if (decimals == 3) 1000.0 else if (decimals == 2) 100.0 else 10.0
    val scaled = kotlin.math.round(value * factor).toLong()
    val intPart = scaled / factor.toLong()
    val fracPart = abs(scaled % factor.toLong())
    val padded = fracPart.toString().padStart(decimals, '0')
    return "$intPart.$padded"
}

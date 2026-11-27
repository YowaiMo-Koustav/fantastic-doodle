package dev.orbit.app.domain.ai

import dev.orbit.app.domain.model.AgentMessage
import dev.orbit.app.domain.model.AgentTraceStep
import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.ManeuverRecommendation
import dev.orbit.app.domain.model.ManeuverType
import dev.orbit.app.domain.model.OrbitClassification
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.TraceKind
import dev.orbit.app.domain.model.Vector2D
import dev.orbit.app.domain.physics.AstrodynamicsSolver

/**
 * Deterministic zero-API-key Astrophysics Agent that executes real physics tools,
 * constructs observable tool traces, generates custom star systems from natural language,
 * and computes executable orbital maneuvers.
 */
object OfflineAstrophysicsAgent {

    suspend fun respond(
        prompt: String,
        system: OrbitalSystem,
        focusBodyId: String?,
        messageId: String,
    ): AgentMessage {
        val lower = prompt.lowercase()
        val collector = AgentActionCollector(system, focusBodyId)
        val steps = mutableListOf<AgentTraceStep>()

        val inspectTool = InspectOrbitTool(collector)
        val hohmannTool = ComputeHohmannTool(collector)
        val hazardTool = PredictHazardTool(collector)
        val circularizeTool = CircularizeBodyTool(collector)
        val generateTool = GenerateWorldTool(collector)

        val focusBody = system.bodies.firstOrNull { it.id == focusBodyId }
            ?: system.bodies.firstOrNull { it.type == BodyType.SPACECRAFT }
            ?: system.bodies.firstOrNull { it.type != BodyType.STAR }
            ?: system.bodies.firstOrNull()

        // Intent 1: Generate / design / create a custom star system from natural language
        if (containsAny(lower, "create", "build", "design", "generate", "spawn world", "new system", "binary", "comet", "exoplanet")) {
            val isBinary = containsAny(lower, "binary", "twin star", "two star", "dual star")
            val hasComet = containsAny(lower, "comet", "eccentric", "rogue", "asteroid")
            val resonant = containsAny(lower, "resonant", "resonance", "harmonic", "trappist", "chord")
            val count = when {
                containsAny(lower, "6", "six", "dense", "crowded") -> 5
                containsAny(lower, "5", "five", "trappist") -> 5
                containsAny(lower, "4", "four") -> 4
                containsAny(lower, "2", "two", "minimal") -> 2
                else -> 3
            }
            val worldTitle = extractWorldTitle(prompt, isBinary, hasComet, resonant)

            steps += AgentTraceStep(
                id = "$messageId-r1",
                kind = TraceKind.REASONING,
                title = "Parsing astrophysics world specification",
                detail = "stars=${if (isBinary) 2 else 1}, planets=$count, comet=$hasComet, resonant=$resonant",
            )
            steps += AgentTraceStep(
                id = "$messageId-tc1",
                kind = TraceKind.TOOL_CALL,
                title = "generate_orbital_world",
                detail = "title=\"$worldTitle\", starCount=${if (isBinary) 2 else 1}, planetCount=$count",
            )
            val result = generateTool.execute(
                GenerateWorldArgs(
                    title = worldTitle,
                    starCount = if (isBinary) 2 else 1,
                    planetCount = count,
                    includeSpacecraft = true,
                    eccentricComet = hasComet,
                    resonantMoons = resonant,
                ),
            )
            steps += AgentTraceStep(
                id = "$messageId-tr1",
                kind = TraceKind.TOOL_RESULT,
                title = "Keplerian initial state balanced",
                detail = result,
            )

            val genSys = collector.generatedSystem
            if (genSys != null) {
                val hazardSummary = AstrodynamicsSolver.predictHazardHorizon(genSys, steps = 160)
                steps += AgentTraceStep(
                    id = "$messageId-ready",
                    kind = TraceKind.ACTION_READY,
                    title = "Blueprint compiled",
                    detail = hazardSummary,
                )
                return AgentMessage(
                    id = messageId,
                    isUser = false,
                    text = "Synthesized **$worldTitle** with ${genSys.bodies.size} bodies balanced via circular Keplerian velocities (v = √(GM/r)). $hazardSummary\n\nTap **Load Generated System** below to launch it in real time.",
                    traceSteps = steps,
                    generatedSystem = genSys,
                    usedLiveLlm = false,
                )
            }
        }

        // Intent 2: Hohmann transfer computation
        if (containsAny(lower, "hohmann", "transfer", "rendezvous", "reach", "crimson", "outer", "target")) {
            val craft = system.bodies.firstOrNull { it.type == BodyType.SPACECRAFT } ?: focusBody
            val target = findNamedTarget(lower, system, excludeId = craft?.id)
                ?: system.bodies.lastOrNull { it.id != craft?.id && it.type != BodyType.STAR }

            if (craft != null && target != null) {
                steps += AgentTraceStep(
                    id = "$messageId-tc-insp",
                    kind = TraceKind.TOOL_CALL,
                    title = "inspect_orbital_telemetry",
                    detail = "bodyId=${craft.id}",
                )
                val inspRes = inspectTool.execute(InspectOrbitArgs(craft.id))
                steps += AgentTraceStep(
                    id = "$messageId-tr-insp",
                    kind = TraceKind.TOOL_RESULT,
                    title = "Telemetry acquired",
                    detail = inspRes,
                )
                steps += AgentTraceStep(
                    id = "$messageId-tc-hoh",
                    kind = TraceKind.TOOL_CALL,
                    title = "compute_hohmann_transfer",
                    detail = "craftId=${craft.id}, targetBodyId=${target.id}",
                )
                val hohRes = hohmannTool.execute(ComputeHohmannArgs(craft.id, target.id))
                steps += AgentTraceStep(
                    id = "$messageId-tr-hoh",
                    kind = TraceKind.TOOL_RESULT,
                    title = "Vis-viva solution converged",
                    detail = hohRes,
                )
                return AgentMessage(
                    id = messageId,
                    isUser = false,
                    text = "Computed a two-impulse Hohmann transfer from **${craft.name}** to **${target.name}**.\n\n$hohRes\n\nTap the maneuver card below to fire Δv₁ immediately, then circularize once you reach the target radius.",
                    traceSteps = steps,
                    maneuvers = collector.maneuvers.toList(),
                    usedLiveLlm = false,
                )
            }
        }

        // Intent 3: Circularize / stabilize / fix orbit / diagnose
        steps += AgentTraceStep(
            id = "$messageId-tc-1",
            kind = TraceKind.TOOL_CALL,
            title = "inspect_orbital_telemetry",
            detail = "bodyId=${focusBody?.id ?: "auto"}",
        )
        val inspection = inspectTool.execute(InspectOrbitArgs(focusBody?.id ?: ""))
        steps += AgentTraceStep(
            id = "$messageId-tr-1",
            kind = TraceKind.TOOL_RESULT,
            title = "Orbital elements computed",
            detail = inspection,
        )

        steps += AgentTraceStep(
            id = "$messageId-tc-2",
            kind = TraceKind.TOOL_CALL,
            title = "predict_collision_horizon",
            detail = "steps=220",
        )
        val hazard = hazardTool.execute(PredictHazardArgs(steps = 220))
        steps += AgentTraceStep(
            id = "$messageId-tr-2",
            kind = TraceKind.TOOL_RESULT,
            title = "Forward Verlet lookahead complete",
            detail = hazard,
        )

        if (focusBody != null && !focusBody.isPinned) {
            steps += AgentTraceStep(
                id = "$messageId-tc-3",
                kind = TraceKind.TOOL_CALL,
                title = "synthesize_circularize_burn",
                detail = "bodyId=${focusBody.id}",
            )
            circularizeTool.execute(CircularizeBodyArgs(focusBody.id))
            val el = AstrodynamicsSolver.computeOrbitalElements(system, focusBody)

            // Also offer a prograde slingshot boost option
            val tangent = focusBody.velocity.normalized()
            val progradeDv = if (tangent == Vector2D.ZERO) Vector2D(15.0, 0.0) else tangent * (el.circularSpeed * 0.14)
            collector.maneuvers += ManeuverRecommendation(
                id = "boost-${focusBody.id}",
                title = "Prograde +14% Boost (${focusBody.name})",
                rationale = "Raises apoapsis and injects orbital energy for outer reach or gravity assist.",
                targetBodyId = focusBody.id,
                deltaV = progradeDv,
                deltaVMagnitude = progradeDv.magnitude(),
                type = ManeuverType.PROGRADE_BURN,
            )

            // Also offer spawning a probe if none exists
            if (system.bodies.none { it.type == BodyType.SPACECRAFT }) {
                val star = system.bodies.firstOrNull { it.type == BodyType.STAR } ?: system.bodies.first()
                val rSpawn = 175.0
                val vSpawn = AstrodynamicsSolver.circularVelocityAt(system.gravityConstant, star.mass, rSpawn)
                collector.maneuvers += ManeuverRecommendation(
                    id = "spawn-probe",
                    title = "Deploy Telemetry Probe",
                    rationale = "Spawns an instrument probe at 175u in circular orbit for transfer testing.",
                    targetBodyId = "new-probe",
                    deltaV = Vector2D.ZERO,
                    deltaVMagnitude = 0.0,
                    type = ManeuverType.SPAWN_BODY,
                    spawnBody = CelestialBody(
                        id = "craft-ai-${messageId.takeLast(4)}",
                        name = "Koog Probe",
                        type = BodyType.SPACECRAFT,
                        mass = 0.002,
                        radius = 6.0,
                        position = star.position + Vector2D(0.0, -rSpawn),
                        velocity = Vector2D(vSpawn, 0.0),
                        colorHex = 0xFF22D3EEL,
                        accentHex = 0xFFFFFFFFL,
                        harmonicDegree = 5,
                    ),
                )
            }

            val diagnosis = when (el.classification) {
                OrbitClassification.HYPERBOLIC ->
                    "**${focusBody.name}** is currently on a hyperbolic escape trajectory (e=${formatDouble(el.eccentricity)}). Execute **Circularize** immediately to capture it back into a bound orbit."
                OrbitClassification.ELLIPTICAL ->
                    "**${focusBody.name}** is in an elliptical orbit (e=${formatDouble(el.eccentricity)}) around **${el.referenceBodyName}**. Current speed is ${formatDouble(el.speed)} u/s (circular target ${formatDouble(el.circularSpeed)} u/s)."
                OrbitClassification.CIRCULAR ->
                    "**${focusBody.name}** is holding a clean near-circular orbit (e=${formatDouble(el.eccentricity)}). $hazard"
                else ->
                    "Analyzed **${focusBody.name}** relative to **${el.referenceBodyName}**. $hazard"
            }

            return AgentMessage(
                id = messageId,
                isUser = false,
                text = "$diagnosis\n\nLookahead check: $hazard",
                traceSteps = steps,
                maneuvers = collector.maneuvers.toList(),
                usedLiveLlm = false,
            )
        }

        return AgentMessage(
            id = messageId,
            isUser = false,
            text = "Telemetry summary: $inspection\n\nLookahead check: $hazard",
            traceSteps = steps,
            usedLiveLlm = false,
        )
    }

    private fun findNamedTarget(
        lowerPrompt: String,
        system: OrbitalSystem,
        excludeId: String?,
    ): CelestialBody? = system.bodies.firstOrNull { body ->
        body.id != excludeId && (
            lowerPrompt.contains(body.name.lowercase()) ||
                lowerPrompt.contains(body.id.lowercase())
            )
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }

    private fun extractWorldTitle(
        prompt: String,
        isBinary: Boolean,
        hasComet: Boolean,
        resonant: Boolean,
    ): String = when {
        prompt.contains("krakow", ignoreCase = true) || prompt.contains("kraków", ignoreCase = true) ->
            "Kraków Starlight Nexus"
        isBinary && hasComet -> "Binary Comet Crucible"
        isBinary -> "Cygnus Binary Sanctuary"
        resonant -> "Harmonic Resonant Chain"
        hasComet -> "Eccentric Comet Corridor"
        else -> "Keplerian Frontier"
    }

    private fun formatDouble(value: Double): String {
        val hundredths = kotlin.math.round(value * 100.0).toLong()
        return "${hundredths / 100}.${kotlin.math.abs(hundredths % 100).toString().padStart(2, '0')}"
    }
}

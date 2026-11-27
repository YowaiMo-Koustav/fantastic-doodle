package dev.orbit.app.domain.physics

import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.TelemetrySample
import dev.orbit.app.domain.model.Vector2D
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Events generated during a physics integration step (periapsis audio cues, collisions).
 */
data class StepEvents(
    val periapsisCrossings: List<CelestialBody>,
    val collisionPairs: List<Pair<String, String>>,
)

/**
 * Result of advancing an [OrbitalSystem] by one simulation tick.
 */
data class IntegrationResult(
    val system: OrbitalSystem,
    val events: StepEvents,
    val sample: TelemetrySample,
)

/**
 * Symplectic Velocity-Verlet N-body integrator with sub-stepping for energy conservation.
 */
object VerletIntegrator {
    private const val SUB_STEPS = 8
    private const val MAX_TRAIL_POINTS = 140

    /**
     * Advances [system] by [deltaTimeSeconds] using symplectic Velocity-Verlet integration.
     * [externalPerturbation] represents an optional micro-gravity vector (e.g. Android tilt solar-sail).
     */
    fun step(
        system: OrbitalSystem,
        deltaTimeSeconds: Double,
        simTimeAfterStep: Double,
        focusBodyId: String?,
        externalPerturbation: Vector2D = Vector2D.ZERO,
        recordTrail: Boolean = true,
    ): IntegrationResult {
        val bodies = system.bodies
        if (bodies.isEmpty() || deltaTimeSeconds <= 0.0) {
            return IntegrationResult(
                system = system,
                events = StepEvents(emptyList(), emptyList()),
                sample = computeTelemetry(system, simTimeAfterStep, focusBodyId),
            )
        }

        val count = bodies.size
        val positions = Array(count) { bodies[it].position }
        val velocities = Array(count) { bodies[it].velocity }
        val masses = DoubleArray(count) { bodies[it].mass }
        val pinned = BooleanArray(count) { bodies[it].isPinned }
        val isCraft = BooleanArray(count) { bodies[it].type == BodyType.SPACECRAFT }

        val prevRadii = DoubleArray(count)
        val prevPrevRadii = DoubleArray(count)
        val starPos = findPrimaryStarPosition(bodies)
        for (i in 0 until count) {
            val r = (positions[i] - starPos).magnitude()
            prevRadii[i] = r
            prevPrevRadii[i] = r
        }

        val subDt = deltaTimeSeconds / SUB_STEPS
        val periapsisBodies = mutableListOf<CelestialBody>()
        val periapsisTriggered = BooleanArray(count)
        val collisions = mutableListOf<Pair<String, String>>()

        var accels = computeAccelerations(
            positions = positions,
            masses = masses,
            pinned = pinned,
            isCraft = isCraft,
            g = system.gravityConstant,
            softeningSq = system.softening * system.softening,
            perturbation = externalPerturbation,
        )

        repeat(SUB_STEPS) { stepIdx ->
            for (i in 0 until count) {
                if (!pinned[i]) {
                    positions[i] = positions[i] + velocities[i] * subDt + accels[i] * (0.5 * subDt * subDt)
                }
            }

            val nextAccels = computeAccelerations(
                positions = positions,
                masses = masses,
                pinned = pinned,
                isCraft = isCraft,
                g = system.gravityConstant,
                softeningSq = system.softening * system.softening,
                perturbation = externalPerturbation,
            )

            for (i in 0 until count) {
                if (!pinned[i]) {
                    velocities[i] = velocities[i] + (accels[i] + nextAccels[i]) * (0.5 * subDt)
                }
            }
            accels = nextAccels

            val currentStarPos = findPrimaryStarPositionFromArrays(bodies, positions)
            for (i in 0 until count) {
                if (bodies[i].type == BodyType.STAR || pinned[i]) continue
                val r = (positions[i] - currentStarPos).magnitude()
                if (stepIdx >= 1 && !periapsisTriggered[i]) {
                    // Detect local minimum in radial distance (periapsis passage)
                    if (prevPrevRadii[i] > prevRadii[i] && r > prevRadii[i]) {
                        periapsisTriggered[i] = true
                        periapsisBodies += bodies[i].copy(position = positions[i], velocity = velocities[i])
                    }
                }
                prevPrevRadii[i] = prevRadii[i]
                prevRadii[i] = r
            }
        }

        // Check pairwise physical overlaps for collision telemetry
        for (i in 0 until count) {
            for (j in i + 1 until count) {
                val distSq = (positions[i] - positions[j]).magnitudeSquared()
                val minDist = (bodies[i].radius + bodies[j].radius) * 0.72
                if (distSq <= minDist * minDist) {
                    collisions += bodies[i].id to bodies[j].id
                }
            }
        }

        val updatedBodies = bodies.mapIndexed { idx, body ->
            val newTrail = if (recordTrail && !body.isPinned) {
                val last = body.trail.lastOrNull()
                val movedEnough = last == null || (positions[idx] - last).magnitudeSquared() >= 12.0
                if (movedEnough) {
                    (body.trail + positions[idx]).takeLast(MAX_TRAIL_POINTS)
                } else {
                    body.trail
                }
            } else {
                body.trail
            }
            body.copy(
                position = positions[idx],
                velocity = velocities[idx],
                trail = newTrail,
            )
        }

        val nextSystem = system.copy(bodies = updatedBodies)
        val telemetry = computeTelemetry(nextSystem, simTimeAfterStep, focusBodyId)
        return IntegrationResult(
            system = nextSystem,
            events = StepEvents(
                periapsisCrossings = periapsisBodies,
                collisionPairs = collisions,
            ),
            sample = telemetry,
        )
    }

    /**
     * Predicts the forward trajectory of a hypothetical or existing probe over [steps] steps
     * while stepping the full gravitational field so moving attractors (slingshots!) are accurate.
     */
    fun predictTrajectory(
        system: OrbitalSystem,
        probePosition: Vector2D,
        probeVelocity: Vector2D,
        probeMass: Double = 0.002,
        probeId: String? = null,
        steps: Int = 260,
        stepDt: Double = 0.035,
    ): List<Vector2D> {
        val baseBodies = system.bodies.filterNot { it.id == probeId }
        val count = baseBodies.size + 1
        val positions = Array(count) { idx ->
            if (idx < baseBodies.size) baseBodies[idx].position else probePosition
        }
        val velocities = Array(count) { idx ->
            if (idx < baseBodies.size) baseBodies[idx].velocity else probeVelocity
        }
        val masses = DoubleArray(count) { idx ->
            if (idx < baseBodies.size) baseBodies[idx].mass else probeMass
        }
        val pinned = BooleanArray(count) { idx ->
            if (idx < baseBodies.size) baseBodies[idx].isPinned else false
        }
        val isCraft = BooleanArray(count) { idx -> idx == count - 1 }
        val softeningSq = system.softening * system.softening

        val path = ArrayList<Vector2D>(steps)
        path += probePosition

        var accels = computeAccelerations(
            positions = positions,
            masses = masses,
            pinned = pinned,
            isCraft = isCraft,
            g = system.gravityConstant,
            softeningSq = softeningSq,
            perturbation = Vector2D.ZERO,
        )

        repeat(steps) {
            for (i in 0 until count) {
                if (!pinned[i]) {
                    positions[i] = positions[i] + velocities[i] * stepDt + accels[i] * (0.5 * stepDt * stepDt)
                }
            }
            val nextAccels = computeAccelerations(
                positions = positions,
                masses = masses,
                pinned = pinned,
                isCraft = isCraft,
                g = system.gravityConstant,
                softeningSq = softeningSq,
                perturbation = Vector2D.ZERO,
            )
            for (i in 0 until count) {
                if (!pinned[i]) {
                    velocities[i] = velocities[i] + (accels[i] + nextAccels[i]) * (0.5 * stepDt)
                }
            }
            accels = nextAccels
            path += positions[count - 1]
        }

        return path
    }

    /**
     * Computes net gravitational acceleration on each body at its position.
     */
    fun computeAccelerations(
        positions: Array<Vector2D>,
        masses: DoubleArray,
        pinned: BooleanArray,
        isCraft: BooleanArray,
        g: Double,
        softeningSq: Double,
        perturbation: Vector2D,
    ): Array<Vector2D> {
        val n = positions.size
        val accels = Array(n) { Vector2D.ZERO }
        for (i in 0 until n) {
            if (pinned[i]) continue
            var ax = 0.0
            var ay = 0.0
            val pi = positions[i]
            for (j in 0 until n) {
                if (i == j) continue
                val dx = positions[j].x - pi.x
                val dy = positions[j].y - pi.y
                val distSq = dx * dx + dy * dy + softeningSq
                val dist = sqrt(distSq)
                val forceOverMass = (g * masses[j]) / (distSq * dist)
                ax += dx * forceOverMass
                ay += dy * forceOverMass
            }
            if (isCraft[i]) {
                ax += perturbation.x
                ay += perturbation.y
            }
            accels[i] = Vector2D(ax, ay)
        }
        return accels
    }

    /**
     * Evaluates instantaneous total kinetic, gravitational potential, and mechanical energy.
     */
    fun computeTelemetry(
        system: OrbitalSystem,
        simTime: Double,
        focusBodyId: String?,
    ): TelemetrySample {
        val bodies = system.bodies
        var ke = 0.0
        var pe = 0.0
        val softSq = system.softening * system.softening

        for (i in bodies.indices) {
            val b = bodies[i]
            ke += 0.5 * b.mass * b.velocity.magnitudeSquared()
            for (j in i + 1 until bodies.size) {
                val other = bodies[j]
                val dist = sqrt((b.position - other.position).magnitudeSquared() + softSq)
                pe -= (system.gravityConstant * b.mass * other.mass) / max(dist, 1e-3)
            }
        }

        val star = bodies.maxByOrNull { if (it.type == BodyType.STAR) it.mass * 100.0 else it.mass }
        val focus = bodies.firstOrNull { it.id == focusBodyId }
            ?: bodies.firstOrNull { it.type == BodyType.SPACECRAFT }
            ?: bodies.firstOrNull { it.type != BodyType.STAR }
            ?: star

        val focusSpeed = focus?.velocity?.magnitude() ?: 0.0
        val focusRadius = if (focus != null && star != null && focus.id != star.id) {
            (focus.position - star.position).magnitude()
        } else {
            0.0
        }

        return TelemetrySample(
            simTime = simTime,
            kineticEnergy = ke,
            potentialEnergy = pe,
            totalEnergy = ke + pe,
            focusSpeed = focusSpeed,
            focusRadius = focusRadius,
        )
    }

    private fun findPrimaryStarPosition(bodies: List<CelestialBody>): Vector2D =
        bodies.maxByOrNull { if (it.type == BodyType.STAR) it.mass * 100.0 else it.mass }?.position
            ?: Vector2D.ZERO

    private fun findPrimaryStarPositionFromArrays(
        bodies: List<CelestialBody>,
        positions: Array<Vector2D>,
    ): Vector2D {
        var bestIdx = 0
        var bestScore = -1.0
        for (i in bodies.indices) {
            val score = if (bodies[i].type == BodyType.STAR) bodies[i].mass * 100.0 else bodies[i].mass
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return if (positions.isNotEmpty()) positions[bestIdx] else Vector2D.ZERO
    }
}

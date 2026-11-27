package dev.orbit.app.domain.physics

import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.OrbitClassification
import dev.orbit.app.domain.model.OrbitalElements
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.Vector2D
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Exact vis-viva and Keplerian solution for a two-impulse Hohmann orbital transfer.
 */
data class HohmannTransferPlan(
    val craftName: String,
    val targetName: String,
    val currentRadius: Double,
    val targetRadius: Double,
    val deltaV1Magnitude: Double,
    val deltaV2Magnitude: Double,
    val totalDeltaV: Double,
    val transferTimeSeconds: Double,
    val firstBurnVector: Vector2D,
    val isOutwardTransfer: Boolean,
)

/**
 * Analytical astrodynamics solver computing Keplerian orbital elements,
 * Hohmann transfer maneuvers, and Hill sphere stability bounds.
 */
object AstrodynamicsSolver {

    /**
     * Computes instantaneous osculating orbital elements of [focus] relative to the most massive attractor.
     */
    fun computeOrbitalElements(
        system: OrbitalSystem,
        focus: CelestialBody,
    ): OrbitalElements {
        val reference = system.bodies
            .filter { it.id != focus.id }
            .maxByOrNull { body ->
                val distSq = max((body.position - focus.position).magnitudeSquared(), 25.0)
                body.mass / distSq
            } ?: focus

        if (reference.id == focus.id || focus.isPinned) {
            return OrbitalElements(
                focusBodyName = focus.name,
                referenceBodyName = "Barycenter",
                distance = 0.0,
                speed = focus.velocity.magnitude(),
                circularSpeed = 0.0,
                escapeSpeed = 0.0,
                semiMajorAxis = 0.0,
                eccentricity = 0.0,
                periapsis = 0.0,
                apoapsis = 0.0,
                orbitalPeriod = 0.0,
                classification = OrbitClassification.STATIONARY,
                hillSphereRadius = 0.0,
                inHabitableZone = false,
            )
        }

        val mu = system.gravityConstant * (reference.mass + focus.mass)
        val rVec = focus.position - reference.position
        val vVec = focus.velocity - reference.velocity
        val r = max(rVec.magnitude(), 1e-3)
        val v = vVec.magnitude()
        val vSq = v * v

        val circularSpeed = sqrt(mu / r)
        val escapeSpeed = sqrt(2.0 * mu / r)

        // Specific mechanical energy: epsilon = v^2 / 2 - mu / r
        val specificEnergy = 0.5 * vSq - mu / r
        // Specific angular momentum scalar in 2D: h = r x v
        val angularMomentum = rVec.cross(vVec)

        // Eccentricity vector in 2D: e = (v x h)/mu - r_hat
        // Since h is along +z, v x h = (vy*h, -vx*h)
        val eVec = Vector2D(
            x = (vVec.y * angularMomentum) / mu - rVec.x / r,
            y = (-vVec.x * angularMomentum) / mu - rVec.y / r,
        )
        val eccentricity = eVec.magnitude()

        val semiMajorAxis = if (abs(specificEnergy) > 1e-6) {
            -mu / (2.0 * specificEnergy)
        } else {
            Double.POSITIVE_INFINITY
        }

        val classification = when {
            eccentricity < 0.05 -> OrbitClassification.CIRCULAR
            specificEnergy < -1e-4 && eccentricity < 0.995 -> OrbitClassification.ELLIPTICAL
            abs(eccentricity - 1.0) <= 0.02 -> OrbitClassification.PARABOLIC
            else -> OrbitClassification.HYPERBOLIC
        }

        val periapsis = if (semiMajorAxis.isFinite() && semiMajorAxis > 0.0) {
            semiMajorAxis * (1.0 - eccentricity)
        } else {
            (angularMomentum * angularMomentum) / (mu * (1.0 + eccentricity))
        }

        val apoapsis = if (semiMajorAxis.isFinite() && semiMajorAxis > 0.0 && eccentricity < 1.0) {
            semiMajorAxis * (1.0 + eccentricity)
        } else {
            Double.POSITIVE_INFINITY
        }

        val period = if (semiMajorAxis.isFinite() && semiMajorAxis > 0.0 && eccentricity < 1.0) {
            2.0 * PI * sqrt(semiMajorAxis.pow(3.0) / mu)
        } else {
            Double.POSITIVE_INFINITY
        }

        val star = system.bodies.firstOrNull { it.type == BodyType.STAR }
        val hillSphere = if (star != null && reference.id == star.id && star.mass > 0.0) {
            r * cbrt(focus.mass / (3.0 * star.mass))
        } else {
            0.0
        }

        val starDist = if (star != null) (focus.position - star.position).magnitude() else r
        val hz = system.habitableZone
        val inHz = hz != null && starDist in hz.innerRadius..hz.outerRadius

        return OrbitalElements(
            focusBodyName = focus.name,
            referenceBodyName = reference.name,
            distance = r,
            speed = v,
            circularSpeed = circularSpeed,
            escapeSpeed = escapeSpeed,
            semiMajorAxis = semiMajorAxis,
            eccentricity = eccentricity,
            periapsis = periapsis,
            apoapsis = apoapsis,
            orbitalPeriod = period,
            classification = classification,
            hillSphereRadius = hillSphere,
            inHabitableZone = inHz,
        )
    }

    /**
     * Computes a two-burn Hohmann transfer between the craft's current radius around the primary star
     * and the target body's orbital radius.
     */
    fun computeHohmannTransfer(
        system: OrbitalSystem,
        craft: CelestialBody,
        target: CelestialBody,
    ): HohmannTransferPlan? {
        val star = system.bodies.firstOrNull { it.type == BodyType.STAR }
            ?: system.bodies.maxByOrNull { it.mass }
            ?: return null
        if (craft.id == star.id || target.id == star.id) return null

        val mu = system.gravityConstant * star.mass
        val rVec = craft.position - star.position
        val r1 = max(rVec.magnitude(), 10.0)
        val r2 = max((target.position - star.position).magnitude(), 10.0)

        val vCircular1 = sqrt(mu / r1)
        val vCircular2 = sqrt(mu / r2)
        val aTransfer = 0.5 * (r1 + r2)

        val vTransfer1 = sqrt(mu * (2.0 / r1 - 1.0 / aTransfer))
        val vTransfer2 = sqrt(mu * (2.0 / r2 - 1.0 / aTransfer))

        val dv1Signed = vTransfer1 - vCircular1
        val dv2Signed = vCircular2 - vTransfer2
        val transferTime = PI * sqrt(aTransfer.pow(3.0) / mu)

        // Align burn along the prograde tangential direction relative to the star
        val radialHat = rVec.normalized()
        val ccwTangent = radialHat.perpendicular()
        val progradeDir = if (craft.velocity.dot(ccwTangent) >= 0.0) ccwTangent else -ccwTangent
        val desiredVelocity = progradeDir * vTransfer1
        val deltaVVector = desiredVelocity - craft.velocity

        return HohmannTransferPlan(
            craftName = craft.name,
            targetName = target.name,
            currentRadius = r1,
            targetRadius = r2,
            deltaV1Magnitude = abs(dv1Signed),
            deltaV2Magnitude = abs(dv2Signed),
            totalDeltaV = abs(dv1Signed) + abs(dv2Signed),
            transferTimeSeconds = transferTime,
            firstBurnVector = deltaVVector,
            isOutwardTransfer = r2 >= r1,
        )
    }

    /**
     * Computes the exact delta-V vector needed to circularize [craft] at its current orbital radius.
     */
    fun computeCircularizationBurn(
        system: OrbitalSystem,
        craft: CelestialBody,
    ): Vector2D {
        val primary = system.bodies
            .filter { it.id != craft.id }
            .maxByOrNull { it.mass / max((it.position - craft.position).magnitudeSquared(), 25.0) }
            ?: return Vector2D.ZERO

        val mu = system.gravityConstant * (primary.mass + craft.mass)
        val relPos = craft.position - primary.position
        val r = max(relPos.magnitude(), 5.0)
        val vCirc = sqrt(mu / r)

        val tangent = relPos.normalized().perpendicular()
        val relVel = craft.velocity - primary.velocity
        val directedTangent = if (relVel.dot(tangent) >= 0.0) tangent else -tangent
        val targetVelocity = primary.velocity + directedTangent * vCirc
        return targetVelocity - craft.velocity
    }

    /**
     * Checks how many seconds (or steps) remain before any body escapes or collides.
     */
    fun predictHazardHorizon(
        system: OrbitalSystem,
        steps: Int = 220,
        stepDt: Double = 0.04,
    ): String {
        var current = system
        for (stepIdx in 1..steps) {
            val result = VerletIntegrator.step(
                system = current,
                deltaTimeSeconds = stepDt,
                simTimeAfterStep = stepIdx * stepDt,
                focusBodyId = null,
                recordTrail = false,
            )
            current = result.system
            if (result.events.collisionPairs.isNotEmpty()) {
                val (a, b) = result.events.collisionPairs.first()
                val nameA = current.bodies.firstOrNull { it.id == a }?.name ?: a
                val nameB = current.bodies.firstOrNull { it.id == b }?.name ?: b
                val t = stepIdx * stepDt
                return "Predicted close impact between $nameA and $nameB in ${formatOneDecimal(t)}s."
            }
        }

        val escaping = current.bodies.filter { body ->
            body.type != BodyType.STAR && !body.isPinned &&
                computeOrbitalElements(current, body).classification == OrbitClassification.HYPERBOLIC
        }
        return if (escaping.isNotEmpty()) {
            val names = escaping.joinToString(", ") { it.name }
            "Hyperbolic escape trajectory detected for: $names."
        } else {
            "All bodies remain gravitationally bound over the next ${(steps * stepDt).toInt()}s lookahead."
        }
    }

    fun circularVelocityAt(
        gravityConstant: Double,
        centralMass: Double,
        radius: Double,
    ): Double = sqrt((gravityConstant * centralMass) / max(radius, 1.0))

    private fun formatOneDecimal(value: Double): String {
        val tenths = (value * 10.0).toInt()
        return "${tenths / 10}.${abs(tenths % 10)}"
    }
}

package dev.orbit.app

import dev.orbit.app.domain.ai.OfflineAstrophysicsAgent
import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.OrbitClassification
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.SimulationBlueprint
import dev.orbit.app.domain.model.Vector2D
import dev.orbit.app.domain.physics.AstrodynamicsSolver
import dev.orbit.app.domain.physics.MissionPresets
import dev.orbit.app.domain.physics.VerletIntegrator
import dev.orbit.app.presentation.BlueprintCodec
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class OrbitPhysicsAndAiTest {

    @Test
    fun circularTwoBodyVerletConservesMechanicalEnergy() {
        val g = 1200.0
        val starMass = 1200.0
        val radius = 200.0
        val vCirc = AstrodynamicsSolver.circularVelocityAt(g, starMass, radius)

        var system = OrbitalSystem(
            id = "test-2body",
            name = "Two Body Circular",
            subtitle = "Test",
            gravityConstant = g,
            softening = 0.0,
            bodies = listOf(
                CelestialBody(
                    id = "star",
                    name = "Star",
                    type = BodyType.STAR,
                    mass = starMass,
                    radius = 20.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFFBBF24,
                    isPinned = true,
                ),
                CelestialBody(
                    id = "planet",
                    name = "Planet",
                    type = BodyType.TERRESTRIAL,
                    mass = 1.0,
                    radius = 8.0,
                    position = Vector2D(radius, 0.0),
                    velocity = Vector2D(0.0, vCirc),
                    colorHex = 0xFF38BDF8,
                ),
            ),
        )

        val initialEnergy = VerletIntegrator.computeTelemetry(system, 0.0, "planet").totalEnergy
        repeat(250) { idx ->
            val res = VerletIntegrator.step(
                system = system,
                deltaTimeSeconds = 0.02,
                simTimeAfterStep = (idx + 1) * 0.02,
                focusBodyId = "planet",
            )
            system = res.system
        }
        val finalEnergy = VerletIntegrator.computeTelemetry(system, 5.0, "planet").totalEnergy
        val relativeDrift = abs(finalEnergy - initialEnergy) / abs(initialEnergy)

        assertTrue(
            relativeDrift < 0.005,
            "Expected symplectic relative energy drift < 0.5%, got $relativeDrift",
        )
    }

    @Test
    fun astrodynamicsElementsMatchEscapeAndCircularRatios() {
        val mission = MissionPresets.allMissions().first()
        val planet = mission.system.bodies.first { it.id == "planet-krakow" }
        val elements = AstrodynamicsSolver.computeOrbitalElements(mission.system, planet)

        assertEquals(OrbitClassification.CIRCULAR, elements.classification)
        assertTrue(elements.eccentricity < 0.05)
        val ratio = elements.escapeSpeed / elements.circularSpeed
        assertTrue(abs(ratio - sqrt(2.0)) < 0.02, "Expected vEsc / vCirc == sqrt(2), got $ratio")
        assertTrue(elements.inHabitableZone)
    }

    @Test
    fun hohmannTransferComputesPositiveOutwardDeltaV() {
        val hohmannMission = MissionPresets.allMissions().first { it.id == "hohmann-express" }
        val craft = hohmannMission.system.bodies.first { it.id == "craft-hohmann" }
        val target = hohmannMission.system.bodies.first { it.id == "planet-crimson" }

        val plan = AstrodynamicsSolver.computeHohmannTransfer(hohmannMission.system, craft, target)
        assertNotNull(plan)
        assertTrue(plan.isOutwardTransfer)
        assertTrue(plan.deltaV1Magnitude > 0.0)
        assertTrue(plan.deltaV2Magnitude > 0.0)
        assertTrue(plan.transferTimeSeconds > 1.0)
    }

    @Test
    fun blueprintCodecRoundTripsOrbitShareCodeAndJson() {
        val mission = MissionPresets.defaultMission()
        val original = SimulationBlueprint(system = mission.system, objective = mission.objective)

        val shareCode = BlueprintCodec.encodeShareCode(original)
        assertTrue(shareCode.startsWith("ORBIT1:"))
        val decodedFromCode = BlueprintCodec.decodeAny(shareCode).getOrThrow()
        assertEquals(original.system.id, decodedFromCode.system.id)
        assertEquals(original.system.bodies.size, decodedFromCode.system.bodies.size)

        val prettyJson = BlueprintCodec.encodePrettyJson(original)
        val decodedFromJson = BlueprintCodec.decodeAny(prettyJson).getOrThrow()
        assertEquals(original.system.name, decodedFromJson.system.name)
    }

    @Test
    fun offlineAgentGeneratesBalancedBinaryWorldFromPrompt() = runTest {
        val mission = MissionPresets.defaultMission()
        val response = OfflineAstrophysicsAgent.respond(
            prompt = "Create a binary star system with an eccentric comet",
            system = mission.system,
            focusBodyId = "craft-orbit-1",
            messageId = "test-msg-1",
        )

        val generated = response.generatedSystem
        assertNotNull(generated, "Expected generated orbital system")
        assertEquals(2, generated.bodies.count { it.type == BodyType.STAR })
        assertTrue(generated.bodies.any { it.type == BodyType.ASTEROID })
        assertTrue(response.traceSteps.isNotEmpty())
    }

    @Test
    fun offlineAgentComputesHohmannManeuverCard() = runTest {
        val mission = MissionPresets.allMissions().first { it.id == "hohmann-express" }
        val response = OfflineAstrophysicsAgent.respond(
            prompt = "Compute Hohmann transfer to Crimson Station",
            system = mission.system,
            focusBodyId = "craft-hohmann",
            messageId = "test-msg-2",
        )

        assertTrue(response.maneuvers.isNotEmpty(), "Expected executable maneuver recommendation")
        assertTrue(response.maneuvers.first().deltaVMagnitude > 0.0)
    }
}

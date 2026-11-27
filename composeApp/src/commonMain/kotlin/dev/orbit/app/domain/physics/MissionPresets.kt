package dev.orbit.app.domain.physics

import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.HabitableZone
import dev.orbit.app.domain.model.MissionDifficulty
import dev.orbit.app.domain.model.MissionObjective
import dev.orbit.app.domain.model.MissionSpec
import dev.orbit.app.domain.model.ObjectiveType
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.Vector2D
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Curated astrophysics missions and N-body choreographies crafted for Orbit.
 */
object MissionPresets {

    fun allMissions(): List<MissionSpec> = listOf(
        krakowStarlightSanctuary(),
        hohmannExpress(),
        voyagerGravitySlingshot(),
        laplaceResonance(),
        lagrangeTrojanSanctuary(),
        figureEightChoreography(),
    )

    fun defaultMission(): MissionSpec = krakowStarlightSanctuary()

    private fun krakowStarlightSanctuary(): MissionSpec {
        val g = 1200.0
        val starMass = 1200.0
        val rInner = 135.0
        val rKrakow = 225.0
        val rOuter = 340.0
        val vInner = AstrodynamicsSolver.circularVelocityAt(g, starMass, rInner)
        val vKrakow = AstrodynamicsSolver.circularVelocityAt(g, starMass, rKrakow)
        val vOuter = AstrodynamicsSolver.circularVelocityAt(g, starMass, rOuter)

        val system = OrbitalSystem(
            id = "krakow-sanctuary",
            name = "Kraków Starlight Halo",
            subtitle = "Cadet Sandbox · Goldilocks Zone Insertion",
            gravityConstant = g,
            softening = 6.0,
            habitableZone = HabitableZone(innerRadius = 185.0, outerRadius = 270.0),
            recommendedZoom = 1.0f,
            missionId = "krakow-sanctuary",
            bodies = listOf(
                CelestialBody(
                    id = "star-vistula",
                    name = "Vistula Prime",
                    type = BodyType.STAR,
                    mass = starMass,
                    radius = 28.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFFBBF24,
                    accentHex = 0xFFFB923C,
                    isPinned = true,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                ),
                CelestialBody(
                    id = "planet-ember",
                    name = "Ember-1",
                    type = BodyType.TERRESTRIAL,
                    mass = 1.4,
                    radius = 9.0,
                    position = Vector2D(rInner, 0.0),
                    velocity = Vector2D(0.0, vInner),
                    colorHex = 0xFFF97316,
                    accentHex = 0xFFFDBA74,
                    hasAtmosphere = false,
                    harmonicDegree = 2,
                ),
                CelestialBody(
                    id = "planet-krakow",
                    name = "Wawel Haven",
                    type = BodyType.TERRESTRIAL,
                    mass = 4.5,
                    radius = 13.0,
                    position = Vector2D(-rKrakow, 0.0),
                    velocity = Vector2D(0.0, -vKrakow),
                    colorHex = 0xFF38BDF8,
                    accentHex = 0xFF34D399,
                    hasAtmosphere = true,
                    harmonicDegree = 4,
                ),
                CelestialBody(
                    id = "planet-borea",
                    name = "Borea Giant",
                    type = BodyType.GAS_GIANT,
                    mass = 24.0,
                    radius = 20.0,
                    position = Vector2D(0.0, rOuter),
                    velocity = Vector2D(-vOuter, 0.0),
                    colorHex = 0xFFA78BFA,
                    accentHex = 0xFF60A5FA,
                    hasAtmosphere = true,
                    hasRings = true,
                    harmonicDegree = 6,
                ),
                CelestialBody(
                    id = "craft-orbit-1",
                    name = "Kopernik Probe",
                    type = BodyType.SPACECRAFT,
                    mass = 0.002,
                    radius = 6.0,
                    position = Vector2D(0.0, -210.0),
                    velocity = Vector2D(AstrodynamicsSolver.circularVelocityAt(g, starMass, 210.0) * 0.86, 0.0),
                    colorHex = 0xFF22D3EE,
                    accentHex = 0xFFFFFFFF,
                    harmonicDegree = 5,
                ),
            ),
        )

        return MissionSpec(
            id = "krakow-sanctuary",
            title = "Kraków Starlight Halo",
            tagline = "Stabilize Kopernik Probe inside the Goldilocks belt",
            difficulty = MissionDifficulty.CADET,
            briefing = "Kopernik Probe entered an eccentric inner drift. Use a prograde burn or ask the AI Director to circularize its orbit inside the emerald Habitable Zone (185–270 u).",
            hint = "Select Kopernik Probe and tap Circularize, or ask AI: \"Circularize Kopernik Probe\".",
            deltaVBudget = 80.0,
            system = system,
            objective = MissionObjective(
                type = ObjectiveType.STABLE_ORBIT_IN_ZONE,
                description = "Hold eccentricity < 0.12 inside radius 185–270 u for 3.5s",
                focusBodyId = "craft-orbit-1",
                minRadius = 185.0,
                maxRadius = 270.0,
                maxEccentricity = 0.12,
                requiredHoldSeconds = 3.5,
            ),
        )
    }

    private fun hohmannExpress(): MissionSpec {
        val g = 1200.0
        val starMass = 1200.0
        val rInner = 140.0
        val rTarget = 290.0
        val vInner = AstrodynamicsSolver.circularVelocityAt(g, starMass, rInner)
        val vTarget = AstrodynamicsSolver.circularVelocityAt(g, starMass, rTarget)

        val system = OrbitalSystem(
            id = "hohmann-express",
            name = "Hohmann Express",
            subtitle = "Orbital Transfer · Vis-Viva Rendezvous",
            gravityConstant = g,
            softening = 6.0,
            habitableZone = HabitableZone(innerRadius = 260.0, outerRadius = 320.0),
            recommendedZoom = 0.9f,
            missionId = "hohmann-express",
            bodies = listOf(
                CelestialBody(
                    id = "star-solis",
                    name = "Solis Core",
                    type = BodyType.STAR,
                    mass = starMass,
                    radius = 26.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFFDE047,
                    accentHex = 0xFFF59E0B,
                    isPinned = true,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                ),
                CelestialBody(
                    id = "planet-azure",
                    name = "Azure Base",
                    type = BodyType.TERRESTRIAL,
                    mass = 3.2,
                    radius = 12.0,
                    position = Vector2D(rInner, 0.0),
                    velocity = Vector2D(0.0, vInner),
                    colorHex = 0xFF38BDF8,
                    accentHex = 0xFF0EA5E9,
                    hasAtmosphere = true,
                    harmonicDegree = 2,
                ),
                CelestialBody(
                    id = "planet-crimson",
                    name = "Crimson Station",
                    type = BodyType.TERRESTRIAL,
                    mass = 5.5,
                    radius = 14.5,
                    position = Vector2D(0.0, rTarget),
                    velocity = Vector2D(-vTarget, 0.0),
                    colorHex = 0xFFFB7185,
                    accentHex = 0xFFF43F5E,
                    hasAtmosphere = true,
                    harmonicDegree = 5,
                ),
                CelestialBody(
                    id = "craft-hohmann",
                    name = "Transfer Craft",
                    type = BodyType.SPACECRAFT,
                    mass = 0.002,
                    radius = 6.0,
                    position = Vector2D(-rInner, 0.0),
                    velocity = Vector2D(0.0, -vInner),
                    colorHex = 0xFF22D3EE,
                    accentHex = 0xFFFFFFFF,
                    harmonicDegree = 7,
                ),
            ),
        )

        return MissionSpec(
            id = "hohmann-express",
            title = "Hohmann Express",
            tagline = "Transfer from 140 u inner orbit to 290 u outer ring",
            difficulty = MissionDifficulty.NAVIGATOR,
            briefing = "Transfer Craft orbits at 140 u. Compute a two-impulse Hohmann transfer to Crimson Station's 290 u ring, execute Burn 1, wait until apoapsis, then circularize.",
            hint = "Open AI Director and tap 'Compute Hohmann to Crimson Station' to execute exact Δv₁.",
            deltaVBudget = 90.0,
            system = system,
            objective = MissionObjective(
                type = ObjectiveType.HOHMANN_RENDEZVOUS,
                description = "Reach outer orbit (260–320 u) with eccentricity < 0.14",
                focusBodyId = "craft-hohmann",
                targetBodyId = "planet-crimson",
                minRadius = 260.0,
                maxRadius = 320.0,
                maxEccentricity = 0.14,
                requiredHoldSeconds = 3.0,
            ),
        )
    }

    private fun voyagerGravitySlingshot(): MissionSpec {
        val g = 1200.0
        val starMass = 1250.0
        val rGiant = 250.0
        val vGiant = AstrodynamicsSolver.circularVelocityAt(g, starMass, rGiant)

        val system = OrbitalSystem(
            id = "voyager-slingshot",
            name = "Voyager Gravity Slingshot",
            subtitle = "Oberth & Moving Gravity Well Assist",
            gravityConstant = g,
            softening = 7.0,
            recommendedZoom = 0.85f,
            missionId = "voyager-slingshot",
            bodies = listOf(
                CelestialBody(
                    id = "star-helios",
                    name = "Helios",
                    type = BodyType.STAR,
                    mass = starMass,
                    radius = 27.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFFBBF24,
                    accentHex = 0xFFF97316,
                    isPinned = true,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                ),
                CelestialBody(
                    id = "planet-jove",
                    name = "Jove Titan",
                    type = BodyType.GAS_GIANT,
                    mass = 95.0,
                    radius = 24.0,
                    position = Vector2D(rGiant * 0.72, -rGiant * 0.69),
                    velocity = Vector2D(vGiant * 0.69, vGiant * 0.72),
                    colorHex = 0xFFF59E0B,
                    accentHex = 0xFFFDE68A,
                    hasAtmosphere = true,
                    hasRings = true,
                    harmonicDegree = 3,
                ),
                CelestialBody(
                    id = "craft-voyager",
                    name = "Voyager-K",
                    type = BodyType.SPACECRAFT,
                    mass = 0.002,
                    radius = 6.5,
                    position = Vector2D(-175.0, -90.0),
                    velocity = Vector2D(76.0, -34.0),
                    colorHex = 0xFF22D3EE,
                    accentHex = 0xFFFFFFFF,
                    harmonicDegree = 6,
                ),
            ),
        )

        return MissionSpec(
            id = "voyager-slingshot",
            title = "Voyager Slingshot",
            tagline = "Steal momentum from Jove Titan to achieve escape velocity",
            difficulty = MissionDifficulty.ASTROPHYSICIST,
            briefing = "Voyager-K lacks enough fuel to escape Helios directly. Graze behind Jove Titan's moving gravity well (or drag-sling a new trajectory) to accelerate past escape speed!",
            hint = "Drag on the canvas to sling a fresh probe behind Jove Titan's wake, watching the 260-step predictive arc.",
            deltaVBudget = 45.0,
            system = system,
            objective = MissionObjective(
                type = ObjectiveType.GRAVITY_SLINGSHOT_ESCAPE,
                description = "Reach hyperbolic escape beyond 340 u radius",
                focusBodyId = "craft-voyager",
                targetBodyId = "planet-jove",
                minRadius = 340.0,
                requiredHoldSeconds = 2.0,
            ),
        )
    }

    private fun laplaceResonance(): MissionSpec {
        val g = 1400.0
        val jupiterMass = 1100.0
        // 4:2:1 orbital period ratios => r ~ T^(2/3) => ratios 1 : 2^(2/3)=1.5874 : 4^(2/3)=2.5198
        val rIo = 110.0
        val rEuropa = rIo * 1.5874
        val rGanymede = rIo * 2.5198

        val system = OrbitalSystem(
            id = "laplace-resonance",
            name = "Laplace 4:2:1 Resonance",
            subtitle = "Acoustic Orbital Music · Galilean Lock",
            gravityConstant = g,
            softening = 5.0,
            recommendedZoom = 1.0f,
            missionId = "laplace-resonance",
            bodies = listOf(
                CelestialBody(
                    id = "giant-jupiter",
                    name = "Jovian Heart",
                    type = BodyType.GAS_GIANT,
                    mass = jupiterMass,
                    radius = 28.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFEAB308,
                    accentHex = 0xFFD97706,
                    isPinned = true,
                    hasAtmosphere = true,
                    hasRings = true,
                    harmonicDegree = 0,
                ),
                CelestialBody(
                    id = "moon-io",
                    name = "Io (4x)",
                    type = BodyType.MOON,
                    mass = 0.8,
                    radius = 8.0,
                    position = Vector2D(rIo, 0.0),
                    velocity = Vector2D(0.0, AstrodynamicsSolver.circularVelocityAt(g, jupiterMass, rIo)),
                    colorHex = 0xFFFACC15,
                    accentHex = 0xFFEF4444,
                    harmonicDegree = 1,
                ),
                CelestialBody(
                    id = "moon-europa",
                    name = "Europa (2x)",
                    type = BodyType.MOON,
                    mass = 1.1,
                    radius = 9.5,
                    position = Vector2D(-rEuropa, 0.0),
                    velocity = Vector2D(0.0, -AstrodynamicsSolver.circularVelocityAt(g, jupiterMass, rEuropa)),
                    colorHex = 0xFF7DD3FC,
                    accentHex = 0xFFE0F2FE,
                    hasAtmosphere = true,
                    harmonicDegree = 4,
                ),
                CelestialBody(
                    id = "moon-ganymede",
                    name = "Ganymede (1x)",
                    type = BodyType.MOON,
                    mass = 1.8,
                    radius = 12.0,
                    position = Vector2D(0.0, rGanymede),
                    velocity = Vector2D(-AstrodynamicsSolver.circularVelocityAt(g, jupiterMass, rGanymede), 0.0),
                    colorHex = 0xFFC084FC,
                    accentHex = 0xFF93C5FD,
                    harmonicDegree = 6,
                ),
            ),
        )

        return MissionSpec(
            id = "laplace-resonance",
            title = "Laplace 4:2:1 Resonance",
            tagline = "Hear Jupiter's moons lock into polyphonic Keplerian chords",
            difficulty = MissionDifficulty.CADET,
            briefing = "Unmute audio to hear real 4:2:1 orbital resonance! Each periapsis crossing plays a harmonic interval. Perturb Europa or launch a 4th Trojan moon to compose new polyrhythms.",
            hint = "Enable sound in the top bar and experiment with Lydian vs Pentatonic scales.",
            deltaVBudget = 120.0,
            system = system,
            objective = MissionObjective(
                type = ObjectiveType.LAPLACE_RESONANCE,
                description = "Keep all 3 moons bound in low-eccentricity resonance for 5s",
                focusBodyId = "moon-europa",
                maxEccentricity = 0.20,
                requiredHoldSeconds = 5.0,
            ),
        )
    }

    private fun lagrangeTrojanSanctuary(): MissionSpec {
        val g = 1200.0
        val starMass = 1250.0
        val planetMass = 18.0
        val rPlanet = 230.0
        val vPlanet = AstrodynamicsSolver.circularVelocityAt(g, starMass, rPlanet)

        // L4 sits +60 degrees ahead of the planet along the same orbital circle
        val angleRad = kotlin.math.PI / 3.0
        val l4Pos = Vector2D(rPlanet * cos(angleRad), rPlanet * sin(angleRad))
        val l4Vel = Vector2D(-vPlanet * sin(angleRad), vPlanet * cos(angleRad))

        val system = OrbitalSystem(
            id = "lagrange-l4",
            name = "Lagrange L4 Sanctuary",
            subtitle = "Restricted 3-Body Trojan Equilibrium",
            gravityConstant = g,
            softening = 5.0,
            recommendedZoom = 0.95f,
            missionId = "lagrange-l4",
            bodies = listOf(
                CelestialBody(
                    id = "star-lagrange",
                    name = "Astra",
                    type = BodyType.STAR,
                    mass = starMass,
                    radius = 27.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D.ZERO,
                    colorHex = 0xFFFBBF24,
                    accentHex = 0xFFF59E0B,
                    isPinned = true,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                ),
                CelestialBody(
                    id = "planet-gaia",
                    name = "Gaia",
                    type = BodyType.GAS_GIANT,
                    mass = planetMass,
                    radius = 16.0,
                    position = Vector2D(rPlanet, 0.0),
                    velocity = Vector2D(0.0, vPlanet),
                    colorHex = 0xFF34D399,
                    accentHex = 0xFF059669,
                    hasAtmosphere = true,
                    harmonicDegree = 3,
                ),
                CelestialBody(
                    id = "craft-trojan",
                    name = "Webb-L4 Observatory",
                    type = BodyType.SPACECRAFT,
                    mass = 0.001,
                    radius = 6.5,
                    position = l4Pos,
                    velocity = l4Vel,
                    colorHex = 0xFF22D3EE,
                    accentHex = 0xFFFFFFFF,
                    harmonicDegree = 5,
                ),
            ),
        )

        return MissionSpec(
            id = "lagrange-l4",
            title = "Lagrange L4 Sanctuary",
            tagline = "Hold equilateral 60° Trojan equilibrium ahead of Gaia",
            difficulty = MissionDifficulty.NAVIGATOR,
            briefing = "Webb-L4 occupies the equilateral L4 Trojan point 60° ahead of Gaia. Nudge its velocity or tilt your phone to observe tadpole/horseshoe libration orbits around L4!",
            hint = "Apply gentle micro-burns and toggle Gravity Vectors to watch the 3-body balance.",
            deltaVBudget = 60.0,
            system = system,
            objective = MissionObjective(
                type = ObjectiveType.LAGRANGE_TROJAN_HOLD,
                description = "Maintain L4 orbit (195–265 u) with low eccentricity for 5s",
                focusBodyId = "craft-trojan",
                targetBodyId = "planet-gaia",
                minRadius = 195.0,
                maxRadius = 265.0,
                maxEccentricity = 0.16,
                requiredHoldSeconds = 5.0,
            ),
        )
    }

    private fun figureEightChoreography(): MissionSpec {
        // Chenciner-Montgomery 2000 equal-mass three-body figure-8 initial conditions scaled to unit system
        val scalePos = 155.0
        val g = 1400.0
        val mass = 42.0
        val vScale = sqrt((g * mass) / scalePos)

        val x1 = 0.97000436 * scalePos
        val y1 = -0.24308753 * scalePos
        val vx3 = -0.93240737 * vScale
        val vy3 = -0.86473146 * vScale

        val system = OrbitalSystem(
            id = "figure-eight",
            name = "Figure-8 Choreography",
            subtitle = "Chenciner-Montgomery Exact 3-Body Solution",
            gravityConstant = g,
            softening = 4.0,
            recommendedZoom = 0.95f,
            missionId = "figure-eight",
            bodies = listOf(
                CelestialBody(
                    id = "star-alpha",
                    name = "Triad Alpha",
                    type = BodyType.STAR,
                    mass = mass,
                    radius = 14.0,
                    position = Vector2D(x1, y1),
                    velocity = Vector2D(-vx3 * 0.5, -vy3 * 0.5),
                    colorHex = 0xFF38BDF8,
                    accentHex = 0xFF818CF8,
                    hasAtmosphere = true,
                    harmonicDegree = 0,
                ),
                CelestialBody(
                    id = "star-beta",
                    name = "Triad Beta",
                    type = BodyType.STAR,
                    mass = mass,
                    radius = 14.0,
                    position = Vector2D(-x1, -y1),
                    velocity = Vector2D(-vx3 * 0.5, -vy3 * 0.5),
                    colorHex = 0xFFFBBF24,
                    accentHex = 0xFFF97316,
                    hasAtmosphere = true,
                    harmonicDegree = 2,
                ),
                CelestialBody(
                    id = "star-gamma",
                    name = "Triad Gamma",
                    type = BodyType.STAR,
                    mass = mass,
                    radius = 14.0,
                    position = Vector2D.ZERO,
                    velocity = Vector2D(vx3, vy3),
                    colorHex = 0xFFA78BFA,
                    accentHex = 0xFFF472B6,
                    hasAtmosphere = true,
                    harmonicDegree = 4,
                ),
            ),
        )

        return MissionSpec(
            id = "figure-eight",
            title = "Figure-8 Choreography",
            tagline = "Three equal-mass stars weaving an eternal topological braid",
            difficulty = MissionDifficulty.ASTROPHYSICIST,
            briefing = "A mathematical marvel: three equal-mass stars chasing each other along a single figure-8 curve. Launch a lightweight probe inside the braid and try to survive!",
            hint = "Even a tiny perturbation breaks chaos loose—inspect Total Energy conservation in Telemetry!",
            deltaVBudget = 100.0,
            system = system,
            objective = MissionObjective(
                type = ObjectiveType.SANDBOX_FREEPLAY,
                description = "Free Exploration: perturb the braid or launch a test spacecraft",
                focusBodyId = "star-gamma",
                requiredHoldSeconds = 4.0,
            ),
        )
    }
}

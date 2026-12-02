package dev.orbit.app.domain.model

import kotlinx.serialization.Serializable

/**
 * Classification of simulated celestial objects and player-controlled probes.
 */
@Serializable
enum class BodyType {
    STAR,
    GAS_GIANT,
    TERRESTRIAL,
    MOON,
    SPACECRAFT,
    ASTEROID,
}

/**
 * Immutable representation of an orbiting star, planet, moon, or spacecraft.
 */
@Serializable
data class CelestialBody(
    val id: String,
    val name: String,
    val type: BodyType,
    val mass: Double,
    val radius: Double,
    val position: Vector2D,
    val velocity: Vector2D,
    val colorHex: Long,
    val accentHex: Long = colorHex,
    val isPinned: Boolean = false,
    val hasAtmosphere: Boolean = false,
    val hasRings: Boolean = false,
    val harmonicDegree: Int = 0,
    val trail: List<Vector2D> = emptyList(),
)

/**
 * Radial goldilocks band around the dominant star where liquid water can persist.
 */
@Serializable
data class HabitableZone(
    val innerRadius: Double,
    val outerRadius: Double,
)

/**
 * Complete snapshot of a gravitational N-body system.
 */
@Serializable
data class OrbitalSystem(
    val id: String,
    val name: String,
    val subtitle: String,
    val gravityConstant: Double = 1200.0,
    val softening: Double = 6.0,
    val bodies: List<CelestialBody>,
    val habitableZone: HabitableZone? = null,
    val recommendedZoom: Float = 1.0f,
    val missionId: String? = null,
)

/**
 * Musical scale presets used to sonify periapsis passages and orbital resonances.
 */
@Serializable
enum class ScalePreset(
    val label: String,
    val frequenciesHz: List<Double>,
) {
    LYDIAN_COSMOS(
        label = "Lydian Cosmos",
        frequenciesHz = listOf(220.0, 246.94, 277.18, 311.13, 329.63, 369.99, 415.30, 440.0),
    ),
    PENTATONIC_ZEN(
        label = "Pentatonic Zen",
        frequenciesHz = listOf(196.0, 220.0, 261.63, 293.66, 329.63, 392.0, 440.0, 523.25),
    ),
    DORIAN_SYNTH(
        label = "Dorian Synth",
        frequenciesHz = listOf(220.0, 246.94, 261.63, 293.66, 329.63, 369.99, 392.0, 440.0),
    ),
}

/**
 * Point-in-time mechanical conservation telemetry sample for plotting.
 */
@Serializable
data class TelemetrySample(
    val simTime: Double,
    val kineticEnergy: Double,
    val potentialEnergy: Double,
    val totalEnergy: Double,
    val focusSpeed: Double,
    val focusRadius: Double,
)

/**
 * Orbital shape classification derived from specific mechanical energy and eccentricity.
 */
enum class OrbitClassification(val label: String) {
    CIRCULAR("Circular"),
    ELLIPTICAL("Elliptical"),
    PARABOLIC("Parabolic"),
    HYPERBOLIC("Hyperbolic Escape"),
    STATIONARY("Anchored"),
}

/**
 * Instantaneous osculating Keplerian elements computed relative to the dominant gravitational attractor.
 */
data class OrbitalElements(
    val focusBodyName: String,
    val referenceBodyName: String,
    val distance: Double,
    val speed: Double,
    val circularSpeed: Double,
    val escapeSpeed: Double,
    val semiMajorAxis: Double,
    val eccentricity: Double,
    val periapsis: Double,
    val apoapsis: Double,
    val orbitalPeriod: Double,
    val classification: OrbitClassification,
    val hillSphereRadius: Double,
    val inHabitableZone: Boolean,
)

/**
 * Supported interactive mission victory conditions.
 */
@Serializable
enum class ObjectiveType {
    STABLE_ORBIT_IN_ZONE,
    HOHMANN_RENDEZVOUS,
    GRAVITY_SLINGSHOT_ESCAPE,
    LAPLACE_RESONANCE,
    LAGRANGE_TROJAN_HOLD,
    SANDBOX_FREEPLAY,
}

/**
 * Difficulty tiers for curated astrodynamics missions.
 */
@Serializable
enum class MissionDifficulty(val label: String) {
    CADET("Cadet"),
    NAVIGATOR("Navigator"),
    ASTROPHYSICIST("Astrophysicist"),
}

/**
 * Quantitative criteria evaluated continuously by the shared physics engine.
 */
@Serializable
data class MissionObjective(
    val type: ObjectiveType,
    val description: String,
    val focusBodyId: String,
    val targetBodyId: String? = null,
    val minRadius: Double = 0.0,
    val maxRadius: Double = 1000.0,
    val maxEccentricity: Double = 0.25,
    val minSpeed: Double = 0.0,
    val requiredHoldSeconds: Double = 4.0,
)

/**
 * Complete playable challenge or sandbox blueprint.
 */
@Serializable
data class MissionSpec(
    val id: String,
    val title: String,
    val tagline: String,
    val difficulty: MissionDifficulty,
    val briefing: String,
    val hint: String,
    val deltaVBudget: Double,
    val system: OrbitalSystem,
    val objective: MissionObjective,
)

/**
 * Live evaluation status of the active mission.
 */
enum class MissionStatus {
    READY,
    ACTIVE,
    COMPLETED,
}

data class MissionProgress(
    val status: MissionStatus = MissionStatus.READY,
    val progressFraction: Float = 0f,
    val holdSeconds: Double = 0.0,
    val deltaVUsed: Double = 0.0,
    val peakSpeed: Double = 0.0,
    val statusSummary: String = "Ready for launch",
)

/**
 * Types of executable interventions recommended by the AI Mission Director.
 */
@Serializable
enum class ManeuverType {
    PROGRADE_BURN,
    RETROGRADE_BURN,
    CIRCULARIZE,
    HOHMANN_TRANSFER,
    SPAWN_BODY,
}

/**
 * Executable physics intervention surfaced as a one-tap card in the AI Mission Director.
 */
@Serializable
data class ManeuverRecommendation(
    val id: String,
    val title: String,
    val rationale: String,
    val targetBodyId: String,
    val deltaV: Vector2D,
    val deltaVMagnitude: Double,
    val type: ManeuverType,
    val spawnBody: CelestialBody? = null,
)

/**
 * Observable step kind emitted by Koog or the deterministic offline agent.
 */
enum class TraceKind {
    REASONING,
    TOOL_CALL,
    TOOL_RESULT,
    ACTION_READY,
    ERROR,
}

data class AgentTraceStep(
    val id: String,
    val kind: TraceKind,
    val title: String,
    val detail: String,
)

data class AgentMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val traceSteps: List<AgentTraceStep> = emptyList(),
    val maneuvers: List<ManeuverRecommendation> = emptyList(),
    val generatedSystem: OrbitalSystem? = null,
    val usedLiveLlm: Boolean = false,
)

/**
 * Supported LLM providers for live Koog agentic reasoning (optional BYOK).
 */
@Serializable
enum class AiProviderKind(
    val label: String,
    val defaultModel: String,
    val defaultBaseUrl: String,
) {
    OFFLINE_SOLVER(
        label = "Built-in Astrophysics AI (No Key Required)",
        defaultModel = "orbit-deterministic-v1",
        defaultBaseUrl = "",
    ),
    GEMINI(
        label = "Google Gemini (OpenAI Compat)",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
    ),
    OPENAI(
        label = "OpenAI",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com",
    ),
    ANTHROPIC(
        label = "Anthropic Claude",
        defaultModel = "claude-sonnet-4-5",
        defaultBaseUrl = "https://api.anthropic.com",
    ),
    OLLAMA(
        label = "Local Ollama",
        defaultModel = "qwen3:8b",
        defaultBaseUrl = "http://localhost:11434",
    ),
}

@Serializable
data class AiProviderConfig(
    val provider: AiProviderKind = AiProviderKind.OFFLINE_SOLVER,
    val apiKey: String = "",
    val modelId: String = AiProviderKind.OFFLINE_SOLVER.defaultModel,
    val baseUrl: String = AiProviderKind.OFFLINE_SOLVER.defaultBaseUrl,
)

/**
 * Portable JSON blueprint used for saving, sharing, and cross-device Android <-> Web transfer.
 */
@Serializable
data class SimulationBlueprint(
    val schemaVersion: Int = 1,
    val system: OrbitalSystem,
    val objective: MissionObjective? = null,
    val savedAtLabel: String = "Local Snapshot",
)

package dev.orbit.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.orbit.app.domain.ai.OrbitMissionAgent
import dev.orbit.app.domain.model.AgentMessage
import dev.orbit.app.domain.model.AiProviderConfig
import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.ManeuverRecommendation
import dev.orbit.app.domain.model.ManeuverType
import dev.orbit.app.domain.model.MissionProgress
import dev.orbit.app.domain.model.MissionSpec
import dev.orbit.app.domain.model.MissionStatus
import dev.orbit.app.domain.model.ObjectiveType
import dev.orbit.app.domain.model.OrbitClassification
import dev.orbit.app.domain.model.OrbitalElements
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.ScalePreset
import dev.orbit.app.domain.model.SimulationBlueprint
import dev.orbit.app.domain.model.TelemetrySample
import dev.orbit.app.domain.model.Vector2D
import dev.orbit.app.domain.physics.AstrodynamicsSolver
import dev.orbit.app.domain.physics.MissionPresets
import dev.orbit.app.domain.physics.VerletIntegrator
import dev.orbit.app.platform.HapticKind
import dev.orbit.app.platform.MissionStorage
import dev.orbit.app.platform.OrbitAudioEngine
import dev.orbit.app.platform.PlatformFeedback
import dev.orbit.app.platform.ShareAndExportBridge
import dev.orbit.app.platform.TiltGravitySensor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Inspector / Workspace sub-panels available in the adaptive UI shell.
 */
enum class WorkspacePanel(val title: String) {
    AI_DIRECTOR("AI Director"),
    TELEMETRY("Telemetry"),
    INSPECTOR("Inspector"),
    MISSIONS("Missions"),
    SETTINGS("Settings"),
}

/**
 * Interaction tool mode on the orbital canvas.
 */
enum class CanvasInteractionMode(val label: String) {
    SLINGSHOT_LAUNCH("Sling Probe"),
    PAN_AND_INSPECT("Pan / Select"),
}

/**
 * Single immutable UI state rendered by both Android and WebAssembly Compose targets.
 */
data class OrbitUiState(
    val missions: List<MissionSpec> = MissionPresets.allMissions(),
    val activeMission: MissionSpec = MissionPresets.defaultMission(),
    val system: OrbitalSystem = MissionPresets.defaultMission().system,
    val missionProgress: MissionProgress = MissionProgress(),
    val isPlaying: Boolean = true,
    val timeScale: Float = 1.0f,
    val simTime: Double = 0.0,
    val focusBodyId: String? = MissionPresets.defaultMission().objective.focusBodyId,
    val focusElements: OrbitalElements? = null,
    val telemetryHistory: List<TelemetrySample> = emptyList(),
    val interactionMode: CanvasInteractionMode = CanvasInteractionMode.SLINGSHOT_LAUNCH,
    val showVectors: Boolean = true,
    val showGravityGrid: Boolean = true,
    val showOrbits: Boolean = true,
    val followFocusBody: Boolean = false,
    val cameraCenter: Vector2D = Vector2D.ZERO,
    val cameraZoom: Float = MissionPresets.defaultMission().system.recommendedZoom,
    val audioEnabled: Boolean = true,
    val scalePreset: ScalePreset = ScalePreset.LYDIAN_COSMOS,
    val tiltEnabled: Boolean = false,
    val currentTiltVector: Vector2D = Vector2D.ZERO,
    val activePanel: WorkspacePanel = WorkspacePanel.AI_DIRECTOR,
    val isCompactSheetOpen: Boolean = false,
    val agentMessages: List<AgentMessage> = defaultWelcomeMessages(),
    val isAgentThinking: Boolean = false,
    val aiConfig: AiProviderConfig = AiProviderConfig(),
    val savedBlueprints: List<SimulationBlueprint> = emptyList(),
    val toastMessage: String? = null,
) {
    val focusedBody: CelestialBody?
        get() = system.bodies.firstOrNull { it.id == focusBodyId }
}

private fun defaultWelcomeMessages(): List<AgentMessage> = listOf(
    AgentMessage(
        id = "welcome-1",
        isUser = false,
        text = "ORBIT Mission Director online (powered by JetBrains Koog + deterministic Verlet tools). Ask me to **circularize an orbit**, compute a **Hohmann transfer**, check **collision horizons**, or **generate a custom star system**!",
        usedLiveLlm = false,
    ),
)

/**
 * Shared MVI/MVVM state controller driving 60fps Verlet physics, harmonic sonification,
 * mission tracking, Koog AI tool calling, and cross-platform persistence.
 */
class OrbitViewModel : ViewModel() {

    private val audioEngine = OrbitAudioEngine()
    private val tiltSensor = TiltGravitySensor()
    private val lastChimeTimeByBody = mutableMapOf<String, Double>()
    private var probeCounter = 1
    private var messageCounter = 10

    private val _uiState = MutableStateFlow(OrbitUiState())
    val uiState: StateFlow<OrbitUiState> = _uiState.asStateFlow()

    init {
        restorePersistedState()
        audioEngine.setEnabled(_uiState.value.audioEnabled)
        observeTiltSensor()
        startPhysicsLoop()
    }

    override fun onCleared() {
        audioEngine.release()
        tiltSensor.release()
        super.onCleared()
    }

    private fun restorePersistedState() {
        val loadedConfig = MissionStorage.loadAiConfigJson()?.let { raw ->
            runCatching { BlueprintCodec.json.decodeFromString(AiProviderConfig.serializer(), raw) }
                .getOrNull()
        }
        val loadedBlueprints = MissionStorage.loadBlueprintsJson()?.let { raw ->
            runCatching {
                BlueprintCodec.json.decodeFromString(
                    ListSerializer(SimulationBlueprint.serializer()),
                    raw,
                )
            }.getOrNull()
        }.orEmpty()

        val urlCode = ShareAndExportBridge.readInitialUrlBlueprint()
        val sharedBlueprint = urlCode?.let { BlueprintCodec.decodeAny(it).getOrNull() }

        _uiState.update { state ->
            val targetSystem = sharedBlueprint?.system ?: state.system
            val focusId = targetSystem.bodies.firstOrNull { it.type == BodyType.SPACECRAFT }?.id
                ?: targetSystem.bodies.lastOrNull()?.id
            state.copy(
                system = targetSystem,
                focusBodyId = focusId,
                focusElements = focusId?.let { id ->
                    targetSystem.bodies.firstOrNull { it.id == id }?.let {
                        AstrodynamicsSolver.computeOrbitalElements(targetSystem, it)
                    }
                },
                cameraZoom = targetSystem.recommendedZoom,
                aiConfig = loadedConfig ?: state.aiConfig,
                savedBlueprints = loadedBlueprints,
                toastMessage = if (sharedBlueprint != null) {
                    "Loaded shared Orbit system from URL!"
                } else {
                    null
                },
            )
        }
    }

    private fun observeTiltSensor() {
        viewModelScope.launch {
            tiltSensor.tiltFlow.collect { tilt ->
                _uiState.update { it.copy(currentTiltVector = tilt) }
            }
        }
    }

    private fun startPhysicsLoop() {
        var tickCounter = 0
        viewModelScope.launch {
            while (isActive) {
                delay(16L)
                val snapshot = _uiState.value
                if (!snapshot.isPlaying) continue

                val stepDt = 0.016 * snapshot.timeScale
                val nextTime = snapshot.simTime + stepDt
                val perturbation = if (snapshot.tiltEnabled) snapshot.currentTiltVector else Vector2D.ZERO

                val result = VerletIntegrator.step(
                    system = snapshot.system,
                    deltaTimeSeconds = stepDt,
                    simTimeAfterStep = nextTime,
                    focusBodyId = snapshot.focusBodyId,
                    externalPerturbation = perturbation,
                    recordTrail = true,
                )

                // Sonify periapsis crossings with body's assigned scale harmonic degree
                if (snapshot.audioEnabled && result.events.periapsisCrossings.isNotEmpty()) {
                    val scale = snapshot.scalePreset.frequenciesHz
                    for (body in result.events.periapsisCrossings) {
                        val prevChime = lastChimeTimeByBody[body.id] ?: -10.0
                        if (nextTime - prevChime >= 0.45) {
                            lastChimeTimeByBody[body.id] = nextTime
                            val freq = scale[body.harmonicDegree.mod(scale.size)]
                            audioEngine.playHarmonicChime(freq, intensity = 0.65f)
                            if (body.id == snapshot.focusBodyId) {
                                PlatformFeedback.triggerHaptic(HapticKind.PERIAPSIS)
                            }
                        }
                    }
                }

                if (result.events.collisionPairs.isNotEmpty() && tickCounter % 20 == 0) {
                    PlatformFeedback.triggerHaptic(HapticKind.COLLISION)
                }

                val updatedFocus = result.system.bodies.firstOrNull { it.id == snapshot.focusBodyId }
                val elements = updatedFocus?.let {
                    AstrodynamicsSolver.computeOrbitalElements(result.system, it)
                }

                val updatedHistory = if (tickCounter % 3 == 0) {
                    (snapshot.telemetryHistory + result.sample).takeLast(150)
                } else {
                    snapshot.telemetryHistory
                }

                val nextProgress = evaluateMissionProgress(
                    mission = snapshot.activeMission,
                    system = result.system,
                    previous = snapshot.missionProgress,
                    dt = stepDt,
                )

                if (nextProgress.status == MissionStatus.COMPLETED &&
                    snapshot.missionProgress.status != MissionStatus.COMPLETED
                ) {
                    PlatformFeedback.triggerHaptic(HapticKind.MISSION_COMPLETE)
                    if (snapshot.audioEnabled) {
                        val scale = snapshot.scalePreset.frequenciesHz
                        audioEngine.playHarmonicChime(scale[0], 0.9f)
                        audioEngine.playHarmonicChime(scale[2], 0.8f)
                        audioEngine.playHarmonicChime(scale[4], 0.9f)
                    }
                }

                val nextCameraCenter = if (snapshot.followFocusBody && updatedFocus != null) {
                    updatedFocus.position
                } else {
                    snapshot.cameraCenter
                }

                _uiState.update { state ->
                    state.copy(
                        system = result.system,
                        simTime = nextTime,
                        focusElements = elements,
                        telemetryHistory = updatedHistory,
                        missionProgress = nextProgress,
                        cameraCenter = nextCameraCenter,
                    )
                }
                tickCounter++
            }
        }
    }

    private fun evaluateMissionProgress(
        mission: MissionSpec,
        system: OrbitalSystem,
        previous: MissionProgress,
        dt: Double,
    ): MissionProgress {
        if (previous.status == MissionStatus.COMPLETED) return previous
        val obj = mission.objective
        if (obj.type == ObjectiveType.SANDBOX_FREEPLAY) {
            return previous.copy(
                status = MissionStatus.ACTIVE,
                statusSummary = "Sandbox active · Experiment freely",
            )
        }

        val craft = system.bodies.firstOrNull { it.id == obj.focusBodyId }
            ?: system.bodies.firstOrNull { it.type == BodyType.SPACECRAFT }
            ?: return previous.copy(statusSummary = "Launch a spacecraft to begin")

        val el = AstrodynamicsSolver.computeOrbitalElements(system, craft)
        val peak = max(previous.peakSpeed, el.speed)

        val conditionMet = when (obj.type) {
            ObjectiveType.STABLE_ORBIT_IN_ZONE,
            ObjectiveType.HOHMANN_RENDEZVOUS,
            ObjectiveType.LAGRANGE_TROJAN_HOLD,
            -> {
                el.distance in obj.minRadius..obj.maxRadius &&
                    el.eccentricity <= obj.maxEccentricity &&
                    el.classification != OrbitClassification.HYPERBOLIC
            }
            ObjectiveType.GRAVITY_SLINGSHOT_ESCAPE -> {
                el.distance >= obj.minRadius &&
                    el.classification == OrbitClassification.HYPERBOLIC
            }
            ObjectiveType.LAPLACE_RESONANCE -> {
                val moons = system.bodies.filter { it.type == BodyType.MOON }
                moons.isNotEmpty() && moons.all { moon ->
                    val mEl = AstrodynamicsSolver.computeOrbitalElements(system, moon)
                    mEl.eccentricity <= obj.maxEccentricity &&
                        mEl.classification != OrbitClassification.HYPERBOLIC
                }
            }
            ObjectiveType.SANDBOX_FREEPLAY -> true
        }

        val newHold = if (conditionMet) {
            previous.holdSeconds + dt
        } else {
            max(0.0, previous.holdSeconds - dt * 0.5)
        }
        val fraction = (newHold / obj.requiredHoldSeconds).toFloat().coerceIn(0f, 1f)
        val completed = newHold >= obj.requiredHoldSeconds

        val summary = when {
            completed -> "Mission Accomplished!"
            conditionMet -> "Holding lock (${formatOneDec(newHold)} / ${formatOneDec(obj.requiredHoldSeconds)}s)"
            obj.type == ObjectiveType.GRAVITY_SLINGSHOT_ESCAPE ->
                "r=${el.distance.toInt()}u · ${el.classification.label} (need > ${obj.minRadius.toInt()}u escape)"
            else ->
                "r=${el.distance.toInt()}u · e=${formatTwoDec(el.eccentricity)} (target ${obj.minRadius.toInt()}–${obj.maxRadius.toInt()}u, e<${formatTwoDec(obj.maxEccentricity)})"
        }

        return previous.copy(
            status = if (completed) MissionStatus.COMPLETED else MissionStatus.ACTIVE,
            progressFraction = fraction,
            holdSeconds = newHold,
            peakSpeed = peak,
            statusSummary = summary,
        )
    }

    fun togglePlayPause() {
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun setTimeScale(scale: Float) {
        _uiState.update { it.copy(timeScale = scale.coerceIn(0.25f, 8.0f)) }
    }

    fun toggleVectors() {
        _uiState.update { it.copy(showVectors = !it.showVectors) }
    }

    fun toggleGravityGrid() {
        _uiState.update { it.copy(showGravityGrid = !it.showGravityGrid) }
    }

    fun toggleOrbits() {
        _uiState.update { it.copy(showOrbits = !it.showOrbits) }
    }

    fun toggleFollowFocus() {
        _uiState.update { it.copy(followFocusBody = !it.followFocusBody) }
    }

    fun setInteractionMode(mode: CanvasInteractionMode) {
        _uiState.update { it.copy(interactionMode = mode) }
    }

    fun toggleAudio() {
        val next = !_uiState.value.audioEnabled
        audioEngine.setEnabled(next)
        if (next) {
            audioEngine.playHarmonicChime(_uiState.value.scalePreset.frequenciesHz[2], 0.7f)
        }
        _uiState.update { it.copy(audioEnabled = next) }
    }

    fun setScalePreset(preset: ScalePreset) {
        _uiState.update { it.copy(scalePreset = preset) }
        if (_uiState.value.audioEnabled) {
            audioEngine.playHarmonicChime(preset.frequenciesHz[4], 0.75f)
        }
    }

    fun toggleTiltSensor() {
        if (!PlatformFeedback.supportsTiltSensor) return
        val next = !_uiState.value.tiltEnabled
        tiltSensor.setEnabled(next)
        _uiState.update {
            it.copy(
                tiltEnabled = next,
                toastMessage = if (next) "Solar-sail tilt gravity active!" else "Tilt solar-sail disabled",
            )
        }
    }

    fun openPanel(panel: WorkspacePanel, openSheetOnCompact: Boolean = true) {
        _uiState.update {
            it.copy(
                activePanel = panel,
                isCompactSheetOpen = openSheetOnCompact,
            )
        }
    }

    fun closeCompactSheet() {
        _uiState.update { it.copy(isCompactSheetOpen = false) }
    }

    fun panCamera(deltaWorld: Vector2D) {
        _uiState.update {
            it.copy(
                followFocusBody = false,
                cameraCenter = it.cameraCenter - deltaWorld,
            )
        }
    }

    fun zoomBy(factor: Float) {
        _uiState.update {
            it.copy(cameraZoom = (it.cameraZoom * factor).coerceIn(0.28f, 3.2f))
        }
    }

    fun resetCamera() {
        _uiState.update {
            it.copy(
                followFocusBody = false,
                cameraCenter = Vector2D.ZERO,
                cameraZoom = it.system.recommendedZoom,
            )
        }
    }

    fun selectBody(bodyId: String?) {
        _uiState.update { state ->
            val target = state.system.bodies.firstOrNull { it.id == bodyId }
            state.copy(
                focusBodyId = bodyId,
                focusElements = target?.let { AstrodynamicsSolver.computeOrbitalElements(state.system, it) },
            )
        }
    }

    fun launchSlingshotProbe(
        spawnWorldPos: Vector2D,
        launchVelocity: Vector2D,
    ) {
        val state = _uiState.value
        val replaceTargetId = state.activeMission.objective.focusBodyId
        val existingCraft = state.system.bodies.firstOrNull { it.id == replaceTargetId }
        val newBodyId = if (existingCraft != null && existingCraft.type == BodyType.SPACECRAFT) {
            existingCraft.id
        } else {
            "craft-user-${probeCounter++}"
        }
        val craftName = existingCraft?.name ?: "Probe-$probeCounter"

        val newProbe = CelestialBody(
            id = newBodyId,
            name = craftName,
            type = BodyType.SPACECRAFT,
            mass = 0.002,
            radius = 6.5,
            position = spawnWorldPos,
            velocity = launchVelocity,
            colorHex = 0xFF22D3EEL,
            accentHex = 0xFFFFFFFFL,
            harmonicDegree = (probeCounter + 3) % 8,
            trail = listOf(spawnWorldPos),
        )

        val updatedBodies = state.system.bodies.filterNot { it.id == newBodyId } + newProbe
        val nextSystem = state.system.copy(bodies = updatedBodies)

        PlatformFeedback.triggerHaptic(HapticKind.LAUNCH)
        audioEngine.playThrusterPulse(0.7f)

        _uiState.update {
            it.copy(
                system = nextSystem,
                focusBodyId = newBodyId,
                focusElements = AstrodynamicsSolver.computeOrbitalElements(nextSystem, newProbe),
                toastMessage = "Launched $craftName (${launchVelocity.magnitude().toInt()} u/s)",
            )
        }
    }

    fun applyThrust(prograde: Boolean) {
        val state = _uiState.value
        val target = state.focusedBody ?: return
        if (target.isPinned) return

        val dir = if (target.velocity.magnitudeSquared() > 1e-4) {
            target.velocity.normalized()
        } else {
            Vector2D(1.0, 0.0)
        }
        val sign = if (prograde) 1.0 else -1.0
        val impulseMag = max(4.0, target.velocity.magnitude() * 0.09)
        applyDeltaV(target.id, dir * (sign * impulseMag), label = if (prograde) "Prograde Burn" else "Retrograde Burn")
    }

    fun circularizeFocusedBody() {
        val state = _uiState.value
        val target = state.focusedBody ?: return
        if (target.isPinned) return
        val dv = AstrodynamicsSolver.computeCircularizationBurn(state.system, target)
        applyDeltaV(target.id, dv, label = "Circularized ${target.name}")
    }

    private fun applyDeltaV(
        bodyId: String,
        deltaV: Vector2D,
        label: String,
    ) {
        val state = _uiState.value
        val updatedBodies = state.system.bodies.map { body ->
            if (body.id == bodyId) body.copy(velocity = body.velocity + deltaV) else body
        }
        val nextSystem = state.system.copy(bodies = updatedBodies)
        val dvMag = deltaV.magnitude()
        val updatedFocus = nextSystem.bodies.firstOrNull { it.id == bodyId }

        PlatformFeedback.triggerHaptic(HapticKind.BURN)
        audioEngine.playThrusterPulse(0.8f)

        _uiState.update {
            it.copy(
                system = nextSystem,
                focusElements = updatedFocus?.let { b ->
                    AstrodynamicsSolver.computeOrbitalElements(nextSystem, b)
                },
                missionProgress = it.missionProgress.copy(
                    deltaVUsed = it.missionProgress.deltaVUsed + dvMag,
                ),
                toastMessage = "$label (Δv ${formatOneDec(dvMag)} u/s)",
            )
        }
    }

    fun updateBodyMass(bodyId: String, newMass: Double) {
        _uiState.update { state ->
            val updated = state.system.bodies.map { body ->
                if (body.id == bodyId) body.copy(mass = newMass.coerceIn(0.001, 4000.0)) else body
            }
            val nextSys = state.system.copy(bodies = updated)
            state.copy(
                system = nextSys,
                focusElements = state.focusBodyId?.let { id ->
                    nextSys.bodies.firstOrNull { it.id == id }?.let {
                        AstrodynamicsSolver.computeOrbitalElements(nextSys, it)
                    }
                },
            )
        }
    }

    fun togglePinBody(bodyId: String) {
        _uiState.update { state ->
            val updated = state.system.bodies.map { body ->
                if (body.id == bodyId) body.copy(isPinned = !body.isPinned) else body
            }
            state.copy(system = state.system.copy(bodies = updated))
        }
    }

    fun deleteBody(bodyId: String) {
        _uiState.update { state ->
            if (state.system.bodies.size <= 2) {
                return@update state.copy(toastMessage = "Keep at least 2 bodies in simulation.")
            }
            val remaining = state.system.bodies.filterNot { it.id == bodyId }
            val nextFocus = if (state.focusBodyId == bodyId) remaining.lastOrNull()?.id else state.focusBodyId
            val nextSys = state.system.copy(bodies = remaining)
            state.copy(
                system = nextSys,
                focusBodyId = nextFocus,
                focusElements = nextFocus?.let { id ->
                    remaining.firstOrNull { it.id == id }?.let {
                        AstrodynamicsSolver.computeOrbitalElements(nextSys, it)
                    }
                },
            )
        }
    }

    fun loadMission(mission: MissionSpec) {
        lastChimeTimeByBody.clear()
        val sys = mission.system
        val focusId = mission.objective.focusBodyId
        val focusBody = sys.bodies.firstOrNull { it.id == focusId } ?: sys.bodies.lastOrNull()

        _uiState.update {
            it.copy(
                activeMission = mission,
                system = sys,
                missionProgress = MissionProgress(status = MissionStatus.READY),
                simTime = 0.0,
                isPlaying = true,
                followFocusBody = false,
                cameraCenter = Vector2D.ZERO,
                cameraZoom = sys.recommendedZoom,
                focusBodyId = focusBody?.id,
                focusElements = focusBody?.let { b -> AstrodynamicsSolver.computeOrbitalElements(sys, b) },
                telemetryHistory = listOf(VerletIntegrator.computeTelemetry(sys, 0.0, focusBody?.id)),
                toastMessage = "Loaded ${mission.title}",
            )
        }
    }

    fun resetActiveMission() {
        loadMission(_uiState.value.activeMission)
    }

    fun loadGeneratedSystem(system: OrbitalSystem) {
        val mission = MissionSpec(
            id = system.id,
            title = system.name,
            tagline = system.subtitle,
            difficulty = dev.orbit.app.domain.model.MissionDifficulty.NAVIGATOR,
            briefing = "AI-synthesized orbital architecture. Inspect telemetry, fire Hohmann burns, or perturb trajectories.",
            hint = "Drag on canvas to sling a probe or tap Circularize.",
            deltaVBudget = 120.0,
            system = system,
            objective = dev.orbit.app.domain.model.MissionObjective(
                type = ObjectiveType.SANDBOX_FREEPLAY,
                description = "AI Synthesized Sandbox · Explore freely",
                focusBodyId = system.bodies.lastOrNull()?.id ?: "",
            ),
        )
        loadMission(mission)
    }

    fun executeManeuver(maneuver: ManeuverRecommendation) {
        if (maneuver.type == ManeuverType.SPAWN_BODY && maneuver.spawnBody != null) {
            val state = _uiState.value
            val nextSys = state.system.copy(bodies = state.system.bodies + maneuver.spawnBody)
            PlatformFeedback.triggerHaptic(HapticKind.LAUNCH)
            audioEngine.playThrusterPulse(0.75f)
            _uiState.update {
                it.copy(
                    system = nextSys,
                    focusBodyId = maneuver.spawnBody.id,
                    focusElements = AstrodynamicsSolver.computeOrbitalElements(nextSys, maneuver.spawnBody),
                    toastMessage = "Deployed ${maneuver.spawnBody.name}",
                )
            }
            return
        }
        applyDeltaV(maneuver.targetBodyId, maneuver.deltaV, maneuver.title)
    }

    fun askAiDirector(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _uiState.value.isAgentThinking) return

        val userMsgId = "u-${messageCounter++}"
        val aiMsgId = "a-${messageCounter++}"
        val snapshot = _uiState.value

        _uiState.update {
            it.copy(
                agentMessages = it.agentMessages + AgentMessage(
                    id = userMsgId,
                    isUser = true,
                    text = trimmed,
                ),
                isAgentThinking = true,
            )
        }

        viewModelScope.launch {
            val reply = OrbitMissionAgent.ask(
                prompt = trimmed,
                system = snapshot.system,
                focusBodyId = snapshot.focusBodyId,
                config = snapshot.aiConfig,
                messageId = aiMsgId,
            )
            _uiState.update { state ->
                state.copy(
                    agentMessages = state.agentMessages + reply,
                    isAgentThinking = false,
                )
            }
        }
    }

    fun updateAiConfig(config: AiProviderConfig) {
        _uiState.update { it.copy(aiConfig = config, toastMessage = "AI provider set to ${config.provider.label}") }
        runCatching {
            MissionStorage.saveAiConfigJson(
                BlueprintCodec.json.encodeToString(AiProviderConfig.serializer(), config),
            )
        }
    }

    fun saveCurrentBlueprint() {
        val state = _uiState.value
        val blueprint = SimulationBlueprint(
            system = state.system.copy(
                id = "${state.system.id}-save-${state.savedBlueprints.size + 1}",
                name = "${state.system.name} (Saved)",
            ),
            objective = state.activeMission.objective,
            savedAtLabel = "T+${state.simTime.toInt()}s",
        )
        val updated = (listOf(blueprint) + state.savedBlueprints).take(12)
        _uiState.update {
            it.copy(
                savedBlueprints = updated,
                toastMessage = "Saved '${blueprint.system.name}' locally",
            )
        }
        runCatching {
            MissionStorage.saveBlueprintsJson(
                BlueprintCodec.json.encodeToString(
                    ListSerializer(SimulationBlueprint.serializer()),
                    updated,
                ),
            )
        }
    }

    fun loadBlueprint(blueprint: SimulationBlueprint) {
        loadGeneratedSystem(blueprint.system)
    }

    fun exportActiveBlueprintFile() {
        val state = _uiState.value
        val bp = SimulationBlueprint(system = state.system, objective = state.activeMission.objective)
        val jsonText = BlueprintCodec.encodePrettyJson(bp)
        val safeFile = state.system.id.ifBlank { "orbit-mission" }
        val resultMsg = ShareAndExportBridge.exportBlueprintFile(safeFile, jsonText)
        _uiState.update { it.copy(toastMessage = resultMsg) }
    }

    fun copyShareCode() {
        val state = _uiState.value
        val bp = SimulationBlueprint(system = state.system, objective = state.activeMission.objective)
        val code = BlueprintCodec.encodeShareCode(bp)
        ShareAndExportBridge.copyTextToClipboard("Orbit Share Code", code)
        ShareAndExportBridge.publishUrlBlueprint(code)
        _uiState.update {
            it.copy(toastMessage = "Copied ORBIT1 share code & updated Web URL hash!")
        }
    }

    fun importBlueprintInput(raw: String) {
        val decoded = BlueprintCodec.decodeAny(raw)
        decoded.onSuccess { bp ->
            loadGeneratedSystem(bp.system)
            _uiState.update { it.copy(toastMessage = "Imported '${bp.system.name}'") }
        }.onFailure {
            _uiState.update { it.copy(toastMessage = "Invalid Orbit JSON or ORBIT1 share code") }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun formatOneDec(v: Double): String {
        val t = (v * 10.0).toInt()
        return "${t / 10}.${abs(t % 10)}"
    }

    private fun formatTwoDec(v: Double): String {
        val h = (v * 100.0).toInt()
        return "${h / 100}.${abs(h % 100).toString().padStart(2, '0')}"
    }
}

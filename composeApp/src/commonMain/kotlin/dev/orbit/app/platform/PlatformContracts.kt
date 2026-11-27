package dev.orbit.app.platform

import dev.orbit.app.domain.model.Vector2D
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.StateFlow

enum class HapticKind {
    LAUNCH,
    BURN,
    PERIAPSIS,
    COLLISION,
    MISSION_COMPLETE,
}

/**
 * Creates a platform-configured Ktor HTTP client (`OkHttp` on Android, `Js` on WasmJs).
 */
expect fun createOrbitHttpClient(): HttpClient

/**
 * Cross-platform procedural harmonic synthesizer for orbital resonances and thruster feedback.
 */
expect class OrbitAudioEngine() {
    fun setEnabled(enabled: Boolean)
    fun playHarmonicChime(frequencyHz: Double, intensity: Float = 0.7f)
    fun playThrusterPulse(intensity: Float = 0.6f)
    fun release()
}

/**
 * Hardware haptic feedback and platform capability descriptor.
 */
expect object PlatformFeedback {
    val platformLabel: String
    val supportsTiltSensor: Boolean
    fun triggerHaptic(kind: HapticKind)
}

/**
 * Accelerometer-based solar-sail micro-gravity stream (active on Android hardware, stub on Web).
 */
expect class TiltGravitySensor() {
    val tiltFlow: StateFlow<Vector2D>
    fun setEnabled(enabled: Boolean)
    fun release()
}

/**
 * Persistent local storage for custom blueprints and AI provider configuration.
 */
expect object MissionStorage {
    fun saveBlueprintsJson(json: String)
    fun loadBlueprintsJson(): String?
    fun saveAiConfigJson(json: String)
    fun loadAiConfigJson(): String?
}

/**
 * Cross-device sharing and `.orbit.json` export bridge (Share Sheet on Android, Blob download + URL hash on Web).
 */
expect object ShareAndExportBridge {
    fun exportBlueprintFile(fileName: String, jsonContent: String): String
    fun copyTextToClipboard(label: String, text: String): Boolean
    fun readInitialUrlBlueprint(): String?
    fun publishUrlBlueprint(encodedCode: String?)
}

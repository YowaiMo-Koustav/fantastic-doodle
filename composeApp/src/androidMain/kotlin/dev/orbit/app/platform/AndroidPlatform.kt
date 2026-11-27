package dev.orbit.app.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dev.orbit.app.domain.model.Vector2D
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

internal object OrbitAndroidHolder {
    @Volatile
    var appContext: Context? = null
}

/**
 * Binds the Android application context for Audio, Haptics, Sensors, Persistence, and Share Sheet.
 */
fun initOrbitAndroidPlatform(context: Context) {
    OrbitAndroidHolder.appContext = context.applicationContext
}

actual fun createOrbitHttpClient(): HttpClient = HttpClient(OkHttp) {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            },
        )
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 45_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 45_000
    }
}

private data class Voice(
    val frequencyHz: Double,
    val startSample: Long,
    val durationSamples: Int,
    val amplitude: Double,
    val isThruster: Boolean,
)

actual class OrbitAudioEngine actual constructor() {
    private val sampleRate = 22_050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activeVoices = CopyOnWriteArrayList<Voice>()

    @Volatile
    private var enabled = false

    @Volatile
    private var sampleCursor = 0L

    private var mixerJob: Job? = null

    actual fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        if (enabled) {
            ensureMixerRunning()
        } else {
            activeVoices.clear()
        }
    }

    actual fun playHarmonicChime(frequencyHz: Double, intensity: Float) {
        if (!enabled) return
        ensureMixerRunning()
        if (activeVoices.size > 8) activeVoices.removeAt(0)
        activeVoices += Voice(
            frequencyHz = frequencyHz.coerceIn(110.0, 1760.0),
            startSample = sampleCursor,
            durationSamples = (sampleRate * 0.55).toInt(),
            amplitude = (intensity.coerceIn(0.1f, 1.0f) * 0.22),
            isThruster = false,
        )
    }

    actual fun playThrusterPulse(intensity: Float) {
        if (!enabled) return
        ensureMixerRunning()
        if (activeVoices.size > 8) activeVoices.removeAt(0)
        activeVoices += Voice(
            frequencyHz = 95.0,
            startSample = sampleCursor,
            durationSamples = (sampleRate * 0.12).toInt(),
            amplitude = (intensity.coerceIn(0.1f, 1.0f) * 0.16),
            isThruster = true,
        )
    }

    actual fun release() {
        enabled = false
        mixerJob?.cancel()
        mixerJob = null
        activeVoices.clear()
        scope.cancel()
    }

    private fun ensureMixerRunning() {
        if (mixerJob?.isActive == true) return
        mixerJob = scope.launch {
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val chunkSamples = 512
            val pcmBuffer = ShortArray(chunkSamples)
            runCatching { track.play() }

            try {
                while (isActive) {
                    if (!enabled || activeVoices.isEmpty()) {
                        delay(28)
                        continue
                    }

                    for (i in 0 until chunkSamples) {
                        val currentSample = sampleCursor++
                        var mixed = 0.0
                        val iter = activeVoices.iterator()
                        while (iter.hasNext()) {
                            val v = iter.next()
                            val age = (currentSample - v.startSample).toInt()
                            if (age < 0) continue
                            if (age >= v.durationSamples) {
                                activeVoices.remove(v)
                                continue
                            }
                            val progress = age.toDouble() / v.durationSamples
                            val t = age.toDouble() / sampleRate
                            val envelope = exp(-progress * 5.2) * (1.0 - exp(-age / 60.0))
                            val signal = if (v.isThruster) {
                                sin(2.0 * PI * (v.frequencyHz * (1.0 - progress * 0.45)) * t)
                            } else {
                                0.78 * sin(2.0 * PI * v.frequencyHz * t) +
                                    0.22 * sin(2.0 * PI * (v.frequencyHz * 2.0) * t)
                            }
                            mixed += signal * v.amplitude * envelope
                        }
                        val clamped = mixed.coerceIn(-0.95, 0.95)
                        pcmBuffer[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(pcmBuffer, 0, chunkSamples)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }
}

actual object PlatformFeedback {
    actual val platformLabel: String = "Android Native"
    actual val supportsTiltSensor: Boolean = true

    actual fun triggerHaptic(kind: HapticKind) {
        val ctx = OrbitAndroidHolder.appContext ?: return
        val vibrator = getVibrator(ctx) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = when (kind) {
            HapticKind.LAUNCH -> VibrationEffect.createOneShot(28, 180)
            HapticKind.BURN -> VibrationEffect.createOneShot(18, 140)
            HapticKind.PERIAPSIS -> VibrationEffect.createOneShot(10, 80)
            HapticKind.COLLISION -> VibrationEffect.createOneShot(48, 240)
            HapticKind.MISSION_COMPLETE -> VibrationEffect.createWaveform(
                longArrayOf(0, 26, 55, 42),
                intArrayOf(0, 180, 0, 255),
                -1,
            )
        }
        runCatching { vibrator.vibrate(effect) }
    }

    private fun getVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}

actual class TiltGravitySensor actual constructor() : SensorEventListener {
    private val _tiltFlow = MutableStateFlow(Vector2D.ZERO)
    actual val tiltFlow: StateFlow<Vector2D> = _tiltFlow.asStateFlow()

    private var sensorManager: SensorManager? = null
    private var isRegistered = false

    actual fun setEnabled(enabled: Boolean) {
        val ctx = OrbitAndroidHolder.appContext ?: return
        val mgr = sensorManager ?: (ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)
            ?.also { sensorManager = it } ?: return

        if (enabled && !isRegistered) {
            val sensor = mgr.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                ?: return
            isRegistered = mgr.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        } else if (!enabled && isRegistered) {
            mgr.unregisterListener(this)
            isRegistered = false
            _tiltFlow.value = Vector2D.ZERO
        }
    }

    actual fun release() {
        if (isRegistered) {
            sensorManager?.unregisterListener(this)
            isRegistered = false
        }
        _tiltFlow.value = Vector2D.ZERO
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Map phone tilt to gentle solar-sail perturbation in simulation coordinates
        val rawX = (-event.values[0] / 9.81).coerceIn(-1.0, 1.0)
        val rawY = (event.values[1] / 9.81).coerceIn(-1.0, 1.0)
        val deadzoneX = if (kotlin.math.abs(rawX) < 0.08) 0.0 else rawX
        val deadzoneY = if (kotlin.math.abs(rawY) < 0.08) 0.0 else rawY
        val prev = _tiltFlow.value
        val target = Vector2D(deadzoneX * 14.0, deadzoneY * 14.0)
        _tiltFlow.value = Vector2D(
            x = prev.x * 0.72 + target.x * 0.28,
            y = prev.y * 0.72 + target.y * 0.28,
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

actual object MissionStorage {
    private const val PREFS_NAME = "orbit_kmp_storage"
    private const val KEY_BLUEPRINTS = "saved_blueprints_v1"
    private const val KEY_AI_CONFIG = "ai_config_v1"

    actual fun saveBlueprintsJson(json: String) {
        prefs()?.edit()?.putString(KEY_BLUEPRINTS, json)?.apply()
    }

    actual fun loadBlueprintsJson(): String? = prefs()?.getString(KEY_BLUEPRINTS, null)

    actual fun saveAiConfigJson(json: String) {
        prefs()?.edit()?.putString(KEY_AI_CONFIG, json)?.apply()
    }

    actual fun loadAiConfigJson(): String? = prefs()?.getString(KEY_AI_CONFIG, null)

    private fun prefs() = OrbitAndroidHolder.appContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )
}

actual object ShareAndExportBridge {
    actual fun exportBlueprintFile(fileName: String, jsonContent: String): String {
        val ctx = OrbitAndroidHolder.appContext ?: return "Android context unavailable."
        copyTextToClipboard(fileName, jsonContent)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "Orbit Blueprint: $fileName")
            putExtra(Intent.EXTRA_TEXT, jsonContent)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Orbit Mission Blueprint").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(chooser) }
        return "Opened Android Share Sheet & copied JSON to clipboard."
    }

    actual fun copyTextToClipboard(label: String, text: String): Boolean {
        val ctx = OrbitAndroidHolder.appContext ?: return false
        val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        return true
    }

    actual fun readInitialUrlBlueprint(): String? = null

    actual fun publishUrlBlueprint(encodedCode: String?) = Unit
}

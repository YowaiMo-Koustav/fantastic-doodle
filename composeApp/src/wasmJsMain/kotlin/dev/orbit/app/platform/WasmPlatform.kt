@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.orbit.app.platform

import dev.orbit.app.domain.model.Vector2D
import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.browser.window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

actual fun createOrbitHttpClient(): HttpClient = HttpClient(Js) {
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
    }
}

private fun webAudioPlayChime(frequencyHz: Double, intensity: Double): Unit = js(
    """
    (() => {
        try {
            const Ctx = window.AudioContext || window.webkitAudioContext;
            if (!Ctx) return;
            if (!window.__orbitAudioCtx) {
                window.__orbitAudioCtx = new Ctx();
            }
            const ctx = window.__orbitAudioCtx;
            if (ctx.state === 'suspended') { ctx.resume(); }
            const now = ctx.currentTime;
            const osc1 = ctx.createOscillator();
            const osc2 = ctx.createOscillator();
            const gain = ctx.createGain();
            osc1.type = 'sine';
            osc2.type = 'triangle';
            osc1.frequency.setValueAtTime(frequencyHz, now);
            osc2.frequency.setValueAtTime(frequencyHz * 2.0, now);
            const peak = Math.max(0.02, Math.min(0.22, intensity * 0.16));
            gain.gain.setValueAtTime(0.0001, now);
            gain.gain.exponentialRampToValueAtTime(peak, now + 0.015);
            gain.gain.exponentialRampToValueAtTime(0.0001, now + 0.58);
            const subGain = ctx.createGain();
            subGain.gain.setValueAtTime(0.18, now);
            osc1.connect(gain);
            osc2.connect(subGain);
            subGain.connect(gain);
            gain.connect(ctx.destination);
            osc1.start(now);
            osc2.start(now);
            osc1.stop(now + 0.6);
            osc2.stop(now + 0.6);
        } catch (e) {}
    })()
    """,
)

private fun webAudioPlayThruster(intensity: Double): Unit = js(
    """
    (() => {
        try {
            const Ctx = window.AudioContext || window.webkitAudioContext;
            if (!Ctx) return;
            if (!window.__orbitAudioCtx) {
                window.__orbitAudioCtx = new Ctx();
            }
            const ctx = window.__orbitAudioCtx;
            if (ctx.state === 'suspended') { ctx.resume(); }
            const now = ctx.currentTime;
            const osc = ctx.createOscillator();
            const gain = ctx.createGain();
            osc.type = 'sawtooth';
            osc.frequency.setValueAtTime(115, now);
            osc.frequency.exponentialRampToValueAtTime(48, now + 0.11);
            const peak = Math.max(0.02, Math.min(0.14, intensity * 0.1));
            gain.gain.setValueAtTime(0.001, now);
            gain.gain.exponentialRampToValueAtTime(peak, now + 0.015);
            gain.gain.exponentialRampToValueAtTime(0.0001, now + 0.12);
            osc.connect(gain);
            gain.connect(ctx.destination);
            osc.start(now);
            osc.stop(now + 0.13);
        } catch (e) {}
    })()
    """,
)

private fun webDownloadTextFile(fileName: String, content: String): Unit = js(
    """
    (() => {
        const blob = new Blob([content], { type: 'application/json;charset=utf-8' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = fileName;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    })()
    """,
)

private fun webCopyToClipboard(text: String): Unit = js(
    """
    (() => {
        try {
            if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(text);
            }
        } catch (e) {}
    })()
    """,
)

private fun webDismissSplash(): Unit = js(
    """
    (() => {
        const el = document.getElementById('orbit-splash');
        if (el) {
            el.style.opacity = '0';
            setTimeout(() => { if (el.parentNode) el.parentNode.removeChild(el); }, 400);
        }
    })()
    """,
)

fun dismissWebSplashOverlay() {
    webDismissSplash()
}

actual class OrbitAudioEngine actual constructor() {
    private var enabled = false

    actual fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    actual fun playHarmonicChime(frequencyHz: Double, intensity: Float) {
        if (!enabled) return
        webAudioPlayChime(
            frequencyHz = frequencyHz.coerceIn(110.0, 1760.0),
            intensity = intensity.toDouble(),
        )
    }

    actual fun playThrusterPulse(intensity: Float) {
        if (!enabled) return
        webAudioPlayThruster(intensity.toDouble())
    }

    actual fun release() {
        enabled = false
    }
}

actual object PlatformFeedback {
    actual val platformLabel: String = "WebAssembly (WasmGC)"
    actual val supportsTiltSensor: Boolean = false

    actual fun triggerHaptic(kind: HapticKind) = Unit
}

actual class TiltGravitySensor actual constructor() {
    private val _tiltFlow = MutableStateFlow(Vector2D.ZERO)
    actual val tiltFlow: StateFlow<Vector2D> = _tiltFlow.asStateFlow()

    actual fun setEnabled(enabled: Boolean) = Unit

    actual fun release() = Unit
}

actual object MissionStorage {
    private const val KEY_BLUEPRINTS = "orbit_saved_blueprints_v1"
    private const val KEY_AI_CONFIG = "orbit_ai_config_v1"

    actual fun saveBlueprintsJson(json: String) {
        runCatching { window.localStorage.setItem(KEY_BLUEPRINTS, json) }
    }

    actual fun loadBlueprintsJson(): String? =
        runCatching { window.localStorage.getItem(KEY_BLUEPRINTS) }.getOrNull()

    actual fun saveAiConfigJson(json: String) {
        runCatching { window.localStorage.setItem(KEY_AI_CONFIG, json) }
    }

    actual fun loadAiConfigJson(): String? =
        runCatching { window.localStorage.getItem(KEY_AI_CONFIG) }.getOrNull()
}

actual object ShareAndExportBridge {
    private const val HASH_PREFIX = "#orbit="

    actual fun exportBlueprintFile(fileName: String, jsonContent: String): String {
        val safeName = if (fileName.endsWith(".json")) fileName else "$fileName.orbit.json"
        webDownloadTextFile(safeName, jsonContent)
        webCopyToClipboard(jsonContent)
        return "Downloaded $safeName & copied JSON to clipboard."
    }

    actual fun copyTextToClipboard(label: String, text: String): Boolean {
        webCopyToClipboard(text)
        return true
    }

    actual fun readInitialUrlBlueprint(): String? {
        val hash = runCatching { window.location.hash }.getOrNull().orEmpty()
        return if (hash.startsWith(HASH_PREFIX)) {
            hash.removePrefix(HASH_PREFIX).takeIf { it.isNotBlank() }
        } else {
            null
        }
    }

    actual fun publishUrlBlueprint(encodedCode: String?) {
        runCatching {
            val nextHash = if (encodedCode.isNullOrBlank()) "" else "$HASH_PREFIX$encodedCode"
            window.history.replaceState(null, "", nextHash.ifEmpty { window.location.pathname })
        }
    }
}

package dev.orbit.app.presentation

import dev.orbit.app.domain.model.SimulationBlueprint
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Encodes and decodes portable [SimulationBlueprint] snapshots for JSON files and `ORBIT1:` share codes.
 */
object BlueprintCodec {
    private const val SHARE_PREFIX = "ORBIT1:"

    val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val compactJson: Json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun encodePrettyJson(blueprint: SimulationBlueprint): String {
        val stripped = blueprint.copy(
            system = blueprint.system.copy(
                bodies = blueprint.system.bodies.map { it.copy(trail = emptyList()) },
            ),
        )
        return json.encodeToString(SimulationBlueprint.serializer(), stripped)
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun encodeShareCode(blueprint: SimulationBlueprint): String {
        val stripped = blueprint.copy(
            system = blueprint.system.copy(
                bodies = blueprint.system.bodies.map { it.copy(trail = emptyList()) },
            ),
        )
        val rawJson = compactJson.encodeToString(SimulationBlueprint.serializer(), stripped)
        val encoded = Base64.UrlSafe.encode(rawJson.encodeToByteArray()).trimEnd('=')
        return "$SHARE_PREFIX$encoded"
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun decodeAny(input: String): Result<SimulationBlueprint> = runCatching {
        val trimmed = input.trim()
        val payloadJson = if (trimmed.startsWith(SHARE_PREFIX)) {
            val token = trimmed.removePrefix(SHARE_PREFIX)
            val padLen = (4 - token.length % 4) % 4
            val padded = token + "=".repeat(padLen)
            Base64.UrlSafe.decode(padded).decodeToString()
        } else {
            trimmed
        }
        compactJson.decodeFromString(SimulationBlueprint.serializer(), payloadJson)
    }
}

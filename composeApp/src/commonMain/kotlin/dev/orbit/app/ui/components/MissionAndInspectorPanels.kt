package dev.orbit.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.orbit.app.domain.model.AiProviderConfig
import dev.orbit.app.domain.model.AiProviderKind
import dev.orbit.app.domain.model.BodyType
import dev.orbit.app.domain.model.CelestialBody
import dev.orbit.app.domain.model.MissionDifficulty
import dev.orbit.app.domain.model.MissionSpec
import dev.orbit.app.domain.model.ScalePreset
import dev.orbit.app.domain.model.SimulationBlueprint
import dev.orbit.app.platform.PlatformFeedback
import dev.orbit.app.ui.theme.OrbitColors
import dev.orbit.app.ui.theme.OrbitIcons
import dev.orbit.app.ui.theme.OrbitTextStyles
import kotlin.math.roundToInt

/**
 * Curated mission selector plus cross-device Android <-> Web blueprint save/export/import.
 */
@Composable
fun MissionHubPanel(
    missions: List<MissionSpec>,
    activeMissionId: String,
    savedBlueprints: List<SimulationBlueprint>,
    onSelectMission: (MissionSpec) -> Unit,
    onSaveSnapshot: () -> Unit,
    onExportJson: () -> Unit,
    onCopyShareCode: () -> Unit,
    onLoadBlueprint: (SimulationBlueprint) -> Unit,
    onImportRaw: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var importText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Astrodynamics Missions",
            style = MaterialTheme.typography.titleMedium,
            color = OrbitColors.TextPrimary,
        )

        missions.forEach { mission ->
            val isActive = mission.id == activeMissionId
            val diffColor = when (mission.difficulty) {
                MissionDifficulty.CADET -> OrbitColors.EmeraldSafe
                MissionDifficulty.NAVIGATOR -> OrbitColors.CyanSignal
                MissionDifficulty.ASTROPHYSICIST -> OrbitColors.StarGold
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) Color(0xFF152442) else OrbitColors.SurfaceCard)
                    .border(
                        width = 1.dp,
                        color = if (isActive) OrbitColors.CyanSignal else OrbitColors.BorderSubtle,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelectMission(mission) }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mission.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isActive) OrbitColors.CyanSignal else OrbitColors.TextPrimary,
                    )
                    Box(
                        modifier = Modifier
                            .background(diffColor.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = mission.difficulty.label.uppercase(),
                            style = OrbitTextStyles.badge,
                            color = diffColor,
                        )
                    }
                }
                Text(
                    text = mission.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = OrbitColors.TextSecondary,
                )
                Text(
                    text = mission.objective.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = OrbitColors.StarGold.copy(alpha = 0.9f),
                )
            }
        }

        // Cross-device Blueprint Sync & Export
        Text(
            text = "Blueprints & Cross-Platform Sync",
            style = MaterialTheme.typography.titleMedium,
            color = OrbitColors.TextPrimary,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSaveSnapshot,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OrbitColors.CyanSignal,
                    contentColor = OrbitColors.Void,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Save Local", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onCopyShareCode,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Share ORBIT1", style = MaterialTheme.typography.labelMedium, color = OrbitColors.CyanSignal)
            }
        }

        OutlinedButton(
            onClick = onExportJson,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(OrbitIcons.Share, contentDescription = null, tint = OrbitColors.TextPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Export .orbit.json Blueprint", style = MaterialTheme.typography.labelMedium, color = OrbitColors.TextPrimary)
        }

        if (savedBlueprints.isNotEmpty()) {
            savedBlueprints.forEach { bp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(OrbitColors.SurfaceCard)
                        .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { onLoadBlueprint(bp) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(bp.system.name, style = MaterialTheme.typography.titleSmall, color = OrbitColors.TextPrimary)
                        Text("${bp.system.bodies.size} bodies · ${bp.savedAtLabel}", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
                    }
                    Text("LOAD", style = OrbitTextStyles.badge, color = OrbitColors.CyanSignal)
                }
            }
        }

        // Import from ORBIT1 code or JSON
        OutlinedTextField(
            value = importText,
            onValueChange = { importText = it },
            placeholder = {
                Text(
                    "Paste ORBIT1:... share code or JSON",
                    style = MaterialTheme.typography.bodySmall,
                    color = OrbitColors.TextMuted,
                )
            },
            maxLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = OrbitColors.CyanSignal,
                unfocusedBorderColor = OrbitColors.BorderSubtle,
                focusedContainerColor = OrbitColors.SurfaceCard,
                unfocusedContainerColor = OrbitColors.SurfaceCard,
                focusedTextColor = OrbitColors.TextPrimary,
                unfocusedTextColor = OrbitColors.TextPrimary,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                onImportRaw(importText)
                importText = ""
            },
            enabled = importText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = OrbitColors.VioletAi,
                contentColor = OrbitColors.Void,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(OrbitIcons.Import, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Import Blueprint", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * Interactive body parameter editor and manual RCS burn deck.
 */
@Composable
fun BodyInspectorPanel(
    bodies: List<CelestialBody>,
    focusedBody: CelestialBody?,
    followFocusBody: Boolean,
    onSelectBody: (String) -> Unit,
    onToggleFollow: () -> Unit,
    onUpdateMass: (String, Double) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteBody: (String) -> Unit,
    onThrust: (Boolean) -> Unit,
    onCircularize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Body & Thruster Inspector",
            style = MaterialTheme.typography.titleMedium,
            color = OrbitColors.TextPrimary,
        )

        // Body selector strip
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            bodies.forEach { body ->
                val selected = body.id == focusedBody?.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Color(0xFF16324B) else OrbitColors.SurfaceCard)
                        .border(
                            1.dp,
                            if (selected) OrbitColors.CyanSignal else OrbitColors.BorderSubtle,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectBody(body.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = body.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
                    )
                }
            }
        }

        if (focusedBody != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                    .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(focusedBody.name, style = MaterialTheme.typography.titleMedium, color = OrbitColors.TextPrimary)
                        Text("Type: ${focusedBody.type.name}", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
                    }
                    if (bodies.size > 2) {
                        IconButton(onClick = { onDeleteBody(focusedBody.id) }) {
                            Icon(OrbitIcons.Delete, contentDescription = "Remove body", tint = OrbitColors.CoralAlert, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Mass slider (hidden for tiny spacecraft unless user scales it)
                if (focusedBody.type != BodyType.SPACECRAFT) {
                    val maxRange = if (focusedBody.type == BodyType.STAR) 2600f else 180f
                    val minRange = if (focusedBody.type == BodyType.STAR) 200f else 0.2f
                    Text(
                        text = "MASS: ${focusedBody.mass.roundToInt()} M₀",
                        style = OrbitTextStyles.telemetryLabel,
                    )
                    Slider(
                        value = focusedBody.mass.toFloat().coerceIn(minRange, maxRange),
                        onValueChange = { onUpdateMass(focusedBody.id, it.toDouble()) },
                        valueRange = minRange..maxRange,
                        colors = SliderDefaults.colors(
                            thumbColor = OrbitColors.CyanSignal,
                            activeTrackColor = OrbitColors.CyanSignal,
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Follow Body Camera", style = MaterialTheme.typography.bodyMedium, color = OrbitColors.TextPrimary)
                    Switch(
                        checked = followFocusBody,
                        onCheckedChange = { onToggleFollow() },
                        colors = SwitchDefaults.colors(checkedTrackColor = OrbitColors.CyanSignal),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pin Position Anchor", style = MaterialTheme.typography.bodyMedium, color = OrbitColors.TextPrimary)
                    Switch(
                        checked = focusedBody.isPinned,
                        onCheckedChange = { onTogglePin(focusedBody.id) },
                        colors = SwitchDefaults.colors(checkedTrackColor = OrbitColors.StarGold),
                    )
                }

                if (!focusedBody.isPinned) {
                    Text("RCS THRUSTER CONTROLS", style = OrbitTextStyles.telemetryLabel)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onThrust(false) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("- Retrograde", style = MaterialTheme.typography.labelMedium, color = OrbitColors.CoralAlert)
                        }
                        Button(
                            onClick = { onThrust(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OrbitColors.CyanSignal,
                                contentColor = OrbitColors.Void,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("+ Prograde", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = onCircularize,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OrbitColors.EmeraldSafe,
                            contentColor = OrbitColors.Void,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Auto-Circularize Orbit", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/**
 * Audio scale, Android tilt solar-sail, Koog live AI provider configuration, and platform info.
 */
@Composable
fun SettingsPanel(
    audioEnabled: Boolean,
    scalePreset: ScalePreset,
    tiltEnabled: Boolean,
    aiConfig: AiProviderConfig,
    onToggleAudio: () -> Unit,
    onSelectScale: (ScalePreset) -> Unit,
    onToggleTilt: () -> Unit,
    onSaveAiConfig: (AiProviderConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draftConfig by remember(aiConfig) { mutableStateOf(aiConfig) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Observatory & Koog AI Setup",
            style = MaterialTheme.typography.titleMedium,
            color = OrbitColors.TextPrimary,
        )

        // Platform Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("ACTIVE RUNTIME TARGET", style = OrbitTextStyles.telemetryLabel)
            Text(PlatformFeedback.platformLabel, style = MaterialTheme.typography.titleSmall, color = OrbitColors.CyanSignal)
            Text(
                text = "Shared KMP Core: Velocity-Verlet Physics + Koog Agents + Compose UI",
                style = MaterialTheme.typography.bodySmall,
                color = OrbitColors.TextSecondary,
            )
        }

        // Sonification & Hardware Sensors
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Harmonic Orbit Audio", style = MaterialTheme.typography.titleSmall, color = OrbitColors.TextPrimary)
                    Text("Synthesizes periapsis resonance chimes", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
                }
                Switch(
                    checked = audioEnabled,
                    onCheckedChange = { onToggleAudio() },
                    colors = SwitchDefaults.colors(checkedTrackColor = OrbitColors.CyanSignal),
                )
            }

            Text("MUSICAL SCALE", style = OrbitTextStyles.telemetryLabel)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScalePreset.entries.forEach { preset ->
                    val selected = preset == scalePreset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) OrbitColors.CyanSignal.copy(alpha = 0.2f) else OrbitColors.Void)
                            .border(
                                1.dp,
                                if (selected) OrbitColors.CyanSignal else OrbitColors.BorderSubtle,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectScale(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
                        )
                    }
                }
            }

            if (PlatformFeedback.supportsTiltSensor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Accelerometer Solar Sail", style = MaterialTheme.typography.titleSmall, color = OrbitColors.TextPrimary)
                        Text("Tilt phone to apply micro-thrust to probes", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
                    }
                    Switch(
                        checked = tiltEnabled,
                        onCheckedChange = { onToggleTilt() },
                        colors = SwitchDefaults.colors(checkedTrackColor = OrbitColors.StarGold),
                    )
                }
            }
        }

        // Koog AI Provider Config
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("KOOG AI PROVIDER (OPTIONAL BYOK)", style = OrbitTextStyles.telemetryLabel)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AiProviderKind.entries.forEach { kind ->
                    val selected = draftConfig.provider == kind
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) OrbitColors.VioletAi.copy(alpha = 0.16f) else OrbitColors.Void)
                            .border(
                                1.dp,
                                if (selected) OrbitColors.VioletAi else OrbitColors.BorderSubtle,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable {
                                draftConfig = draftConfig.copy(
                                    provider = kind,
                                    modelId = kind.defaultModel,
                                    baseUrl = kind.defaultBaseUrl,
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = kind.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) OrbitColors.VioletAi else OrbitColors.TextPrimary,
                        )
                        if (selected) {
                            Icon(OrbitIcons.Check, contentDescription = null, tint = OrbitColors.VioletAi, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (draftConfig.provider != AiProviderKind.OFFLINE_SOLVER) {
                if (draftConfig.provider != AiProviderKind.OLLAMA) {
                    OutlinedTextField(
                        value = draftConfig.apiKey,
                        onValueChange = { draftConfig = draftConfig.copy(apiKey = it) },
                        label = { Text("API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = draftConfig.modelId,
                    onValueChange = { draftConfig = draftConfig.copy(modelId = it) },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draftConfig.baseUrl,
                    onValueChange = { draftConfig = draftConfig.copy(baseUrl = it) },
                    label = { Text("Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(
                onClick = { onSaveAiConfig(draftConfig) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OrbitColors.VioletAi,
                    contentColor = OrbitColors.Void,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Apply AI Configuration", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Keyboard Shortcuts Card (especially nice on Web Browser)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("WEB / KEYBOARD FLIGHT DECK", style = OrbitTextStyles.telemetryLabel)
            Text("Space: Play / Pause · R: Reset Mission", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
            Text("B: +Prograde · N: -Retrograde · C: Circularize", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
            Text("M: Mute/Unmute · V: Vectors · G: Gravity Grid", style = MaterialTheme.typography.bodySmall, color = OrbitColors.TextSecondary)
        }
    }
}
